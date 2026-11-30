package com.example.demo.entity.enums;

/**
 * Resposta da pergunta "Com quem vai assistir?" do formulário de
 * recomendação. {@code FAMILIA} é "família com crianças": para perfis
 * ADULTO ela limita a classificação indicativa a L, 10 e 12.
 */
public enum Companhia {
    SOZINHO,
    CASAL,
    FAMILIA,
    AMIGOS
}
