package com.example.demo.dto.response;

/** Um filme recomendado: o mesmo {@link FilmeResponse} da API mais a justificativa. */
public record FilmeRecomendadoResponse(FilmeResponse filme, String justificativa) {
}
