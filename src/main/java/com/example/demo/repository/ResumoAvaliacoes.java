package com.example.demo.repository;

/**
 * Média e total de avaliações de um filme, calculados numa única consulta
 * agrupada ({@link AvaliacaoRepository#resumoPorFilme()}) em vez de uma
 * consulta por filme.
 */
public record ResumoAvaliacoes(Long filmeId, Double media, Long total) {
}
