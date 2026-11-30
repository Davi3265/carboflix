package com.example.demo.doc;

import com.example.demo.dto.request.RecomendacaoRequest;
import com.example.demo.dto.response.RecomendacaoResponse;
import com.example.demo.entity.Usuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "Recomendacao", description = "Recomendação de filmes por formulário, com IA")
public interface RecomendacaoControllerDoc {

    @Operation(summary = "Recomenda 3 filmes do catálogo a partir das respostas do formulário",
            description = """
                    Regras filtram o catálogo (classificação indicativa conforme o tipo do perfil e a companhia, \
                    e duração máxima) e um LLM escolhe 3 filmes entre os candidatos, com uma justificativa \
                    para cada. Se a IA estiver desligada ou falhar, a lista sai pelas regras \
                    (categorias pedidas e maior média de avaliações) e o campo `aviso` explica. \
                    Quando não há filmes suficientes para os critérios, a resposta continua 200 com os \
                    filmes que existirem (0 a 2) e um `aviso`.

                    Classificações permitidas: perfil INFANTIL → L e 10; perfil ADULTO com \
                    companhia FAMILIA → L, 10 e 12; demais casos → todas.""",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(value = """
                            {
                              "perfilId": 1,
                              "categoriaIds": [1, 2],
                              "duracaoMaxMin": 120,
                              "companhia": "FAMILIA",
                              "clima": "LEVE",
                              "descricao": "Algo divertido com aventura, sem cenas pesadas"
                            }"""))))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recomendação feita (veja `origem` e `aviso`)",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = RecomendacaoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos (campos obrigatórios, descrição acima de 300 caracteres...)"),
            @ApiResponse(responseCode = "401", description = "Token ausente ou inválido"),
            @ApiResponse(responseCode = "404", description = "Perfil não encontrado na conta ou categoria inexistente")
    })
    ResponseEntity<RecomendacaoResponse> recomendar(@Parameter(hidden = true) Usuario usuarioAutenticado,
                                                    RecomendacaoRequest request);
}
