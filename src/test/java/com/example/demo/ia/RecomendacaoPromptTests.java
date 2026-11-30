package com.example.demo.ia;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecomendacaoPromptTests {

    private final RecomendacaoPrompt prompt = new RecomendacaoPrompt(JsonMapper.builder().build());

    @Test
    void leJsonDentroDeBlocoDeCodigoEIdComoTexto() {
        List<RecomendacaoPrompt.Escolha> escolhas = prompt.lerResposta("""
                Aqui está:
                ```json
                {"recomendacoes": [
                  {"filmeId": 4, "justificativa": " Ótimo para a família. "},
                  {"filmeId": "7", "justificativa": "Clássico."},
                  {"filmeId": "abc", "justificativa": "id inválido"},
                  {"filmeId": 8}
                ]}
                ```""");

        assertEquals(List.of(new RecomendacaoPrompt.Escolha(4L, "Ótimo para a família."),
                new RecomendacaoPrompt.Escolha(7L, "Clássico.")), escolhas);
    }

    @Test
    void limitaOTamanhoDaJustificativa() {
        String longa = "a".repeat(500);
        List<RecomendacaoPrompt.Escolha> escolhas = prompt.lerResposta(
                "{\"recomendacoes\":[{\"filmeId\":1,\"justificativa\":\"" + longa + "\"}]}");

        assertEquals(RecomendacaoPrompt.LIMITE_JUSTIFICATIVA, escolhas.get(0).justificativa().length());
    }

    @Test
    void respostaSemJsonLancaExcecao() {
        assertThrows(IllegalArgumentException.class, () -> prompt.lerResposta("Não sei."));
        assertThrows(IllegalArgumentException.class, () -> prompt.lerResposta("{\"outra\": 1}"));
    }

    @Test
    void montaOPedidoComOsTemplatesDoClasspath() {
        String pedido = prompt.montarPedido("família com crianças", "leve", List.of(), null,
                List.of(new RecomendacaoPrompt.Candidato(1L, "Toy Story", "Brinquedos", List.of("Animação"), false, 81, 4.5)));

        assertTrue(pedido.contains("Com quem vai assistir: família com crianças"));
        assertTrue(pedido.contains("Categorias pedidas: nenhuma em especial"));
        assertTrue(pedido.contains("<descricao_usuario>(não informada)</descricao_usuario>"));
        assertTrue(pedido.contains("\"titulo\":\"Toy Story\""));
        assertFalse(pedido.contains("{{"));
        assertTrue(prompt.instrucoes().contains("Use somente os ids dessa lista"));
    }
}
