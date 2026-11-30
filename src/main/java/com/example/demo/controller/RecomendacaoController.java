package com.example.demo.controller;

import com.example.demo.doc.RecomendacaoControllerDoc;
import com.example.demo.dto.request.RecomendacaoRequest;
import com.example.demo.dto.response.CategoriaResponse;
import com.example.demo.dto.response.FilmeRecomendadoResponse;
import com.example.demo.dto.response.FilmeResponse;
import com.example.demo.dto.response.RecomendacaoResponse;
import com.example.demo.entity.Filme;
import com.example.demo.entity.Usuario;
import com.example.demo.service.RecomendacaoService;
import com.example.demo.service.RecomendacaoService.ItemRecomendado;
import com.example.demo.service.RecomendacaoService.ResultadoRecomendacao;
import jakarta.validation.Valid;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Recomendação de filmes por formulário. Protegido por JWT como os demais
 * endpoints: o perfil informado precisa ser da conta autenticada.
 */
@RestController
@RequestMapping("/recomendacoes")
public class RecomendacaoController implements RecomendacaoControllerDoc {

    private final RecomendacaoService recomendacaoService;

    public RecomendacaoController(RecomendacaoService recomendacaoService) {
        this.recomendacaoService = recomendacaoService;
    }

    @PostMapping
    public ResponseEntity<RecomendacaoResponse> recomendar(@AuthenticationPrincipal Usuario usuarioAutenticado,
                                                           @Valid @RequestBody RecomendacaoRequest request) {
        ResultadoRecomendacao resultado = recomendacaoService.recomendar(usuarioAutenticado, request);
        RecomendacaoResponse body = new RecomendacaoResponse(
                resultado.id(),
                resultado.origem(),
                resultado.aviso(),
                resultado.itens().stream()
                        .map(item -> new FilmeRecomendadoResponse(toFilmeResponse(item), item.justificativa()))
                        .toList());
        return ResponseEntity.ok(body);
    }

    private static FilmeResponse toFilmeResponse(ItemRecomendado item) {
        Filme filme = item.filme();
        Set<CategoriaResponse> categorias = filme.getCategorias().stream()
                .map(CategoriaController::toResponse)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return new FilmeResponse(filme.getId(), filme.getTitulo(), filme.getSinopse(), filme.getAnoLancamento(),
                filme.getDuracaoMin(), filme.getClassificacaoIndicativa(), filme.getPosterUrl(), categorias,
                item.mediaAvaliacoes(), item.totalAvaliacoes());
    }
}
