package com.example.demo.ia;

import dev.langchain4j.model.input.PromptTemplate;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Monta o prompt da recomendação a partir dos templates em
 * {@code resources/prompts} e interpreta a resposta JSON do modelo.
 *
 * <p>Os templates são lidos do classpath (e não de {@code src/main/resources}
 * no disco), então funcionam também dentro do {@code .jar} no Render.
 */
@Component
public class RecomendacaoPrompt {

    static final int LIMITE_JUSTIFICATIVA = 300;

    private final JsonMapper jsonMapper;
    private final String instrucoes;
    private final PromptTemplate templatePedido;

    public RecomendacaoPrompt(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
        this.instrucoes = lerDoClasspath("prompts/recomendacao-instrucoes.st");
        this.templatePedido = PromptTemplate.from(lerDoClasspath("prompts/recomendacao-pedido.st"));
    }

    /** Dados de um filme candidato enviados ao modelo. */
    public record Candidato(Long id, String titulo, String sinopse, List<String> categorias,
                            boolean daCategoriaPedida, Integer duracaoMin, Double mediaAvaliacoes) {
    }

    /** Uma escolha devolvida pelo modelo, ainda não validada contra os candidatos. */
    public record Escolha(Long filmeId, String justificativa) {
    }

    public String instrucoes() {
        return instrucoes;
    }

    public String montarPedido(String companhia, String clima, List<String> categoriasPedidas, String descricao,
                               List<Candidato> candidatos) {
        Map<String, Object> variaveis = new LinkedHashMap<>();
        variaveis.put("companhia", companhia);
        variaveis.put("clima", clima);
        variaveis.put("categorias", categoriasPedidas.isEmpty() ? "nenhuma em especial" : String.join(", ", categoriasPedidas));
        variaveis.put("descricao", tratarDescricao(descricao));
        variaveis.put("candidatos", jsonMapper.writeValueAsString(candidatos));
        return templatePedido.apply(variaveis).text();
    }

    /**
     * O texto livre do usuário vai como dado: sem quebras de linha e sem os
     * caracteres que poderiam fechar a tag {@code <descricao_usuario>} ou
     * imitar variáveis do template. O tamanho já chega limitado a 300 pelo DTO.
     */
    static String tratarDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            return "(não informada)";
        }
        return descricao.replaceAll("[<>{}]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    /**
     * Lê o JSON devolvido pelo modelo. Tolera texto ou bloco de código em
     * volta do JSON; entradas sem id numérico ou sem justificativa são
     * ignoradas. Se não houver JSON válido, lança exceção (o serviço então
     * usa o fallback por regras).
     */
    public List<Escolha> lerResposta(String resposta) {
        if (resposta == null) {
            throw new IllegalArgumentException("Resposta vazia do modelo.");
        }
        int inicio = resposta.indexOf('{');
        int fim = resposta.lastIndexOf('}');
        if (inicio < 0 || fim <= inicio) {
            throw new IllegalArgumentException("A resposta do modelo não contém JSON.");
        }

        JsonNode raiz = jsonMapper.readTree(resposta.substring(inicio, fim + 1));
        JsonNode lista = raiz.path("recomendacoes");
        if (!lista.isArray()) {
            throw new IllegalArgumentException("A resposta do modelo não tem a lista 'recomendacoes'.");
        }

        List<Escolha> escolhas = new ArrayList<>();
        for (JsonNode item : lista) {
            Long id = lerId(item.path("filmeId"));
            String justificativa = item.path("justificativa").asString("").trim();
            if (id == null || justificativa.isEmpty()) {
                continue;
            }
            if (justificativa.length() > LIMITE_JUSTIFICATIVA) {
                justificativa = justificativa.substring(0, LIMITE_JUSTIFICATIVA - 1).trim() + "…";
            }
            escolhas.add(new Escolha(id, justificativa));
        }
        return escolhas;
    }

    /** Aceita o id como número inteiro ou como texto numérico ("4"). */
    private static Long lerId(JsonNode id) {
        if (id.isIntegralNumber() && id.canConvertToLong()) {
            return id.asLong();
        }
        if (id.isString() && id.asString().trim().matches("\\d{1,18}")) {
            return Long.parseLong(id.asString().trim());
        }
        return null;
    }

    private static String lerDoClasspath(String caminho) {
        try (InputStream entrada = new ClassPathResource(caminho).getInputStream()) {
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler o template " + caminho, e);
        }
    }
}
