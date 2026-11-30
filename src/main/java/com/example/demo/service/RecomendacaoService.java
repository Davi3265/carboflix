package com.example.demo.service;

import com.example.demo.dto.request.RecomendacaoRequest;
import com.example.demo.entity.Categoria;
import com.example.demo.entity.Filme;
import com.example.demo.entity.Perfil;
import com.example.demo.entity.Recomendacao;
import com.example.demo.entity.Usuario;
import com.example.demo.entity.enums.OrigemRecomendacao;
import com.example.demo.exception.RecursoNaoEncontradoException;
import com.example.demo.ia.LlmClient;
import com.example.demo.ia.RecomendacaoPrompt;
import com.example.demo.repository.AvaliacaoRepository;
import com.example.demo.repository.CategoriaRepository;
import com.example.demo.repository.FilmeRepository;
import com.example.demo.repository.RecomendacaoRepository;
import com.example.demo.repository.ResumoAvaliacoes;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Recomendação de filmes por formulário, com abordagem híbrida:
 *
 * <ol>
 *   <li>Regras filtram o catálogo: classificação indicativa conforme o perfil
 *       e a companhia (veja {@link ClassificacaoIndicativa}) e duração máxima.
 *       A IA nem recebe os filmes que não passam nesse filtro.</li>
 *   <li>Os candidatos são ordenados por regras: primeiro os das categorias
 *       pedidas, depois a maior média de avaliações.</li>
 *   <li>O LLM escolhe 3 entre os candidatos e justifica cada um. Qualquer id
 *       fora da lista de candidatos é descartado; se vierem menos de 3 válidos,
 *       a lista é completada pelo ranking.</li>
 *   <li>Fallback: se a IA estiver desligada, fora do ar, lenta (timeout), sem
 *       cota ou se a conta passou do limite por hora, a resposta sai só do
 *       ranking. O usuário nunca fica sem resposta.</li>
 * </ol>
 *
 * <p>Com menos de 3 candidatos a IA não é chamada: a resposta traz os
 * filmes que existirem e um aviso. Toda recomendação fica registrada na
 * tabela {@code recomendacao}.
 *
 * <p>O método não é {@code @Transactional} de propósito: a chamada à IA pode
 * levar alguns segundos e não deve segurar uma transação aberta no banco.
 */
@Service
public class RecomendacaoService {

    static final int QUANTIDADE = 3;
    static final int MAXIMO_CANDIDATOS_IA = 40;
    private static final int LIMITE_SINOPSE = 500;
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    static final String AVISO_IA_DESATIVADA = "A recomendação por IA não está ativada neste servidor. "
            + "Mostramos os filmes mais bem avaliados para os seus critérios.";
    static final String AVISO_IA_INDISPONIVEL = "A IA não respondeu agora. "
            + "Mostramos os filmes mais bem avaliados para os seus critérios.";
    static final String AVISO_LIMITE = "Você atingiu o limite de recomendações com IA desta hora. "
            + "Mostramos os filmes mais bem avaliados para os seus critérios.";

    private static final Logger log = LoggerFactory.getLogger(RecomendacaoService.class);

    private final PerfilService perfilService;
    private final FilmeRepository filmeRepository;
    private final CategoriaRepository categoriaRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final RecomendacaoRepository recomendacaoRepository;
    private final LlmClient llmClient;
    private final RecomendacaoPrompt prompt;
    private final int limiteIaPorHora;

    public RecomendacaoService(PerfilService perfilService,
                               FilmeRepository filmeRepository,
                               CategoriaRepository categoriaRepository,
                               AvaliacaoRepository avaliacaoRepository,
                               RecomendacaoRepository recomendacaoRepository,
                               LlmClient llmClient,
                               RecomendacaoPrompt prompt,
                               @Value("${app.recomendacao.limite-ia-por-hora:20}") int limiteIaPorHora) {
        this.perfilService = perfilService;
        this.filmeRepository = filmeRepository;
        this.categoriaRepository = categoriaRepository;
        this.avaliacaoRepository = avaliacaoRepository;
        this.recomendacaoRepository = recomendacaoRepository;
        this.llmClient = llmClient;
        this.prompt = prompt;
        this.limiteIaPorHora = limiteIaPorHora;
    }

    /** Um filme recomendado com os números de avaliação usados no {@code FilmeResponse}. */
    public record ItemRecomendado(Filme filme, Double mediaAvaliacoes, long totalAvaliacoes, String justificativa) {
    }

    public record ResultadoRecomendacao(Long id, OrigemRecomendacao origem, String aviso,
                                        List<ItemRecomendado> itens) {
    }

    public ResultadoRecomendacao recomendar(Usuario usuarioAutenticado, RecomendacaoRequest request) {
        // Perfil de outra conta é tratado como inexistente (404), como no PerfilService.
        Perfil perfil = perfilService.buscarPorId(usuarioAutenticado, request.perfilId());

        Set<Long> categoriaIds = request.categoriaIds() == null ? Set.of() : request.categoriaIds();
        List<Categoria> categoriasPedidas = buscarCategorias(categoriaIds);

        Map<Long, ResumoAvaliacoes> resumos = avaliacaoRepository.resumoPorFilme().stream()
                .collect(Collectors.toMap(ResumoAvaliacoes::filmeId, Function.identity()));

        List<Filme> candidatos = filmeRepository.findAllComCategorias().stream()
                .filter(f -> ClassificacaoIndicativa.permitida(f.getClassificacaoIndicativa(), perfil.getTipo(),
                        request.companhia()))
                .filter(f -> request.duracaoMaxMin() == null
                        || (f.getDuracaoMin() != null && f.getDuracaoMin() <= request.duracaoMaxMin()))
                .sorted(ranking(categoriaIds, resumos))
                .toList();

        List<ItemRecomendado> itens;
        OrigemRecomendacao origem = OrigemRecomendacao.REGRAS;
        String aviso = null;

        if (candidatos.size() < QUANTIDADE) {
            itens = porRegras(candidatos, categoriaIds, resumos, List.of());
            aviso = avisoCandidatosInsuficientes(candidatos.size());
        } else if (!llmClient.estaConfigurado()) {
            itens = porRegras(candidatos, categoriaIds, resumos, List.of());
            aviso = AVISO_IA_DESATIVADA;
        } else if (limiteIaAtingido(usuarioAutenticado)) {
            itens = porRegras(candidatos, categoriaIds, resumos, List.of());
            aviso = AVISO_LIMITE;
        } else {
            List<ItemRecomendado> daIa = perguntarIa(request, categoriasPedidas, candidatos, resumos);
            if (daIa.isEmpty()) {
                itens = porRegras(candidatos, categoriaIds, resumos, List.of());
                aviso = AVISO_IA_INDISPONIVEL;
            } else {
                // Se a IA devolveu menos de 3 válidos, completa pelo ranking.
                itens = porRegras(candidatos, categoriaIds, resumos, daIa);
                origem = OrigemRecomendacao.IA;
            }
        }

        // Gênero prioriza, mas não exclui: se poucos filmes dos gêneros pedidos passam
        // nos filtros, a lista é completada com outros e o usuário fica sabendo.
        if (!categoriaIds.isEmpty() && candidatos.size() >= QUANTIDADE) {
            long doGenero = candidatos.stream().filter(f -> categoriasEmComum(f, categoriaIds) > 0).count();
            if (doGenero < QUANTIDADE) {
                aviso = juntar(avisoGeneroInsuficiente(doGenero, categoriasPedidas), aviso);
            }
        }

        Recomendacao registro = registrar(perfil, request, categoriaIds, itens, origem);
        return new ResultadoRecomendacao(registro.getId(), origem, aviso, itens);
    }

    private List<Categoria> buscarCategorias(Set<Long> categoriaIds) {
        if (categoriaIds.isEmpty()) {
            return List.of();
        }
        List<Categoria> encontradas = categoriaRepository.findAllById(categoriaIds);
        if (encontradas.size() != categoriaIds.size()) {
            Set<Long> idsEncontrados = encontradas.stream().map(Categoria::getId).collect(Collectors.toSet());
            Set<Long> idsFaltando = categoriaIds.stream()
                    .filter(id -> !idsEncontrados.contains(id))
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            throw new RecursoNaoEncontradoException("Categoria(s) não encontrada(s): " + idsFaltando);
        }
        return encontradas;
    }

    /** Categorias pedidas primeiro; depois maior média, mais avaliações e título. */
    private static Comparator<Filme> ranking(Set<Long> categoriaIds, Map<Long, ResumoAvaliacoes> resumos) {
        Comparator<Filme> porCategoria = Comparator.comparingLong(f -> -categoriasEmComum(f, categoriaIds));
        Comparator<Filme> porMedia = Comparator.comparing(
                (Filme f) -> resumo(resumos, f).media(),
                Comparator.nullsLast(Comparator.reverseOrder()));
        Comparator<Filme> porTotal = Comparator.comparingLong(f -> -resumo(resumos, f).total());
        Comparator<Filme> porTitulo = Comparator.comparing(Filme::getTitulo, String.CASE_INSENSITIVE_ORDER);
        return porCategoria.thenComparing(porMedia).thenComparing(porTotal).thenComparing(porTitulo);
    }

    private static long categoriasEmComum(Filme filme, Set<Long> categoriaIds) {
        return filme.getCategorias().stream().filter(c -> categoriaIds.contains(c.getId())).count();
    }

    private static ResumoAvaliacoes resumo(Map<Long, ResumoAvaliacoes> resumos, Filme filme) {
        return resumos.getOrDefault(filme.getId(), new ResumoAvaliacoes(filme.getId(), null, 0L));
    }

    private boolean limiteIaAtingido(Usuario usuario) {
        if (limiteIaPorHora <= 0) {
            return false;
        }
        long usadas = recomendacaoRepository.countByPerfilUsuarioIdAndOrigemAndCriadoEmAfter(
                usuario.getId(), OrigemRecomendacao.IA, LocalDateTime.now().minusHours(1));
        return usadas >= limiteIaPorHora;
    }

    /**
     * Pergunta ao LLM e devolve só as escolhas válidas (ids que estão entre os
     * candidatos, sem repetir). Lista vazia quando a IA falha ou não acerta nenhum.
     */
    private List<ItemRecomendado> perguntarIa(RecomendacaoRequest request, List<Categoria> categoriasPedidas,
                                              List<Filme> candidatos, Map<Long, ResumoAvaliacoes> resumos) {
        List<Filme> enviados = candidatos.subList(0, Math.min(MAXIMO_CANDIDATOS_IA, candidatos.size()));
        Map<Long, Filme> porId = new LinkedHashMap<>();
        enviados.forEach(f -> porId.put(f.getId(), f));

        Set<Long> categoriaIds = categoriasPedidas.stream().map(Categoria::getId).collect(Collectors.toSet());
        List<RecomendacaoPrompt.Candidato> dados = enviados.stream()
                .map(f -> new RecomendacaoPrompt.Candidato(
                        f.getId(),
                        f.getTitulo(),
                        resumir(f.getSinopse()),
                        f.getCategorias().stream().map(Categoria::getNome).sorted().toList(),
                        categoriasEmComum(f, categoriaIds) > 0,
                        f.getDuracaoMin(),
                        arredondar(resumo(resumos, f).media())))
                .toList();

        List<RecomendacaoPrompt.Escolha> escolhas;
        try {
            String pedido = prompt.montarPedido(
                    descreverCompanhia(request),
                    request.clima().name().toLowerCase(PT_BR),
                    categoriasPedidas.stream().map(Categoria::getNome).sorted().toList(),
                    request.descricao(),
                    dados);
            String resposta = llmClient.conversar(prompt.instrucoes(), pedido);
            escolhas = prompt.lerResposta(resposta);
        } catch (Exception e) {
            log.warn("Falha ao consultar a IA; usando o fallback por regras. Motivo: {}", e.getMessage());
            return List.of();
        }

        List<ItemRecomendado> validos = new ArrayList<>();
        Set<Long> usados = new LinkedHashSet<>();
        int descartados = 0;
        for (RecomendacaoPrompt.Escolha escolha : escolhas) {
            Filme filme = porId.get(escolha.filmeId());
            if (filme == null || !usados.add(filme.getId())) {
                descartados++;
                continue;
            }
            ResumoAvaliacoes r = resumo(resumos, filme);
            validos.add(new ItemRecomendado(filme, arredondar(r.media()), r.total(), escolha.justificativa()));
            if (validos.size() == QUANTIDADE) {
                break;
            }
        }
        if (descartados > 0) {
            log.info("A IA indicou {} filme(s) fora da lista de candidatos ou repetidos; foram descartados.",
                    descartados);
        }
        return validos;
    }

    /** Completa {@code jaEscolhidos} com os primeiros do ranking até chegar a 3 (ou acabar a lista). */
    private List<ItemRecomendado> porRegras(List<Filme> candidatos, Set<Long> categoriaIds,
                                            Map<Long, ResumoAvaliacoes> resumos,
                                            List<ItemRecomendado> jaEscolhidos) {
        List<ItemRecomendado> itens = new ArrayList<>(jaEscolhidos);
        Set<Long> usados = jaEscolhidos.stream().map(i -> i.filme().getId()).collect(Collectors.toSet());
        for (Filme filme : candidatos) {
            if (itens.size() >= QUANTIDADE) {
                break;
            }
            if (usados.add(filme.getId())) {
                ResumoAvaliacoes r = resumo(resumos, filme);
                itens.add(new ItemRecomendado(filme, arredondar(r.media()), r.total(),
                        justificativaPorRegras(filme, categoriaIds, r)));
            }
        }
        return itens;
    }

    private static String justificativaPorRegras(Filme filme, Set<Long> categoriaIds, ResumoAvaliacoes resumo) {
        List<String> generos = filme.getCategorias().stream()
                .filter(c -> categoriaIds.contains(c.getId()))
                .map(Categoria::getNome)
                .sorted()
                .toList();
        String inicio;
        if (!generos.isEmpty()) {
            inicio = "É de " + String.join(" e ", generos) + ", " + (generos.size() == 1 ? "um gênero" : "gêneros")
                    + " que você escolheu";
        } else if (!categoriaIds.isEmpty()) {
            inicio = "Não é dos gêneros que você escolheu, mas combina com o restante das suas respostas";
        } else {
            inicio = "Combina com os critérios que você escolheu";
        }
        String fim = resumo.media() == null
                ? ", e ainda não tem avaliações."
                : String.format(PT_BR, ", e tem média %.1f nas avaliações.", resumo.media());
        return inicio + fim;
    }

    private static String avisoGeneroInsuficiente(long doGenero, List<Categoria> categoriasPedidas) {
        String generos = categoriasPedidas.stream().map(Categoria::getNome).sorted()
                .collect(Collectors.joining(" ou "));
        if (doGenero == 0) {
            return "Nenhum filme de " + generos + " atende ao tempo e à classificação indicativa escolhidos. "
                    + "Mostramos outros que combinam com o restante das suas respostas.";
        }
        return "Só " + doGenero + (doGenero == 1 ? " filme de " : " filmes de ") + generos
                + (doGenero == 1 ? " atende" : " atendem") + " ao tempo e à classificação indicativa escolhidos. "
                + "Completamos com outros que combinam com o restante das suas respostas.";
    }

    private static String juntar(String primeiro, String segundo) {
        return segundo == null ? primeiro : primeiro + " " + segundo;
    }

    private static String avisoCandidatosInsuficientes(int encontrados) {
        if (encontrados == 0) {
            return "Nenhum filme do catálogo atende a esses critérios de duração e classificação indicativa. "
                    + "Tente aumentar o tempo disponível.";
        }
        return "Só encontramos " + encontrados + (encontrados == 1 ? " filme" : " filmes")
                + " para esses critérios. Tente aumentar o tempo disponível para ver mais opções.";
    }

    private static String descreverCompanhia(RecomendacaoRequest request) {
        return switch (request.companhia()) {
            case SOZINHO -> "sozinho";
            case CASAL -> "casal";
            case FAMILIA -> "família com crianças";
            case AMIGOS -> "amigos";
        };
    }

    private static String resumir(String sinopse) {
        if (sinopse == null) {
            return "";
        }
        String texto = sinopse.replaceAll("\\s+", " ").trim();
        return texto.length() <= LIMITE_SINOPSE ? texto : texto.substring(0, LIMITE_SINOPSE - 1) + "…";
    }

    /** Mesmo arredondamento do {@code FilmeService}: 1 casa decimal. */
    private static Double arredondar(Double media) {
        return media == null ? null : Math.round(media * 10) / 10.0;
    }

    private Recomendacao registrar(Perfil perfil, RecomendacaoRequest request, Set<Long> categoriaIds,
                                   List<ItemRecomendado> itens, OrigemRecomendacao origem) {
        Recomendacao registro = new Recomendacao();
        registro.setPerfil(perfil);
        registro.setCategoriaIds(categoriaIds.isEmpty() ? null
                : categoriaIds.stream().sorted().map(String::valueOf).collect(Collectors.joining(",")));
        registro.setDuracaoMaxMin(request.duracaoMaxMin());
        registro.setCompanhia(request.companhia());
        registro.setClima(request.clima());
        registro.setDescricao(request.descricao() == null || request.descricao().isBlank()
                ? null : request.descricao().trim());
        registro.setFilmeIds(itens.stream().map(i -> String.valueOf(i.filme().getId()))
                .collect(Collectors.joining(",")));
        registro.setOrigem(origem);
        return recomendacaoRepository.save(registro);
    }
}
