package com.example.demo.dto.response;

import com.example.demo.entity.enums.OrigemRecomendacao;
import java.util.List;

/**
 * Resultado da recomendação.
 *
 * <p>Normalmente traz 3 filmes. Se o catálogo não tiver filmes suficientes
 * para os critérios, a resposta continua sendo 200 com os que existirem
 * (0, 1 ou 2) e {@code aviso} explica o motivo: o pedido era válido, só não
 * há filmes bastantes. {@code aviso} também aparece quando a IA não pôde
 * ser usada e a lista veio só das regras; nos demais casos é {@code null}.
 */
public record RecomendacaoResponse(
        Long id,
        OrigemRecomendacao origem,
        String aviso,
        List<FilmeRecomendadoResponse> recomendacoes) {
}
