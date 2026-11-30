package com.example.demo.entity.enums;

/**
 * De onde veio a lista devolvida ao usuário: {@code IA} quando o LLM
 * escolheu ao menos um dos filmes; {@code REGRAS} quando a resposta saiu
 * só do ranking por regras (IA desligada, fora do ar, limite atingido ou
 * candidatos insuficientes). Fica registrado na tabela {@code recomendacao}
 * para comparar depois os dois resultados.
 */
public enum OrigemRecomendacao {
    IA,
    REGRAS
}
