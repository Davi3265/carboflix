package com.example.demo.dto.request;

import com.example.demo.entity.enums.Clima;
import com.example.demo.entity.enums.Companhia;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

/**
 * Respostas do formulário de recomendação.
 *
 * <ul>
 *   <li>{@code perfilId}: não é uma pergunta; o backend usa o tipo do perfil
 *       (ADULTO ou INFANTIL) para aplicar a regra de classificação.</li>
 *   <li>{@code categoriaIds}: opcional; prioriza (não exclui) filmes dessas categorias.</li>
 *   <li>{@code duracaoMaxMin}: opcional; {@code null} significa "sem limite".</li>
 *   <li>{@code descricao}: texto livre opcional, interpretado pela IA.</li>
 * </ul>
 */
public record RecomendacaoRequest(

        @NotNull(message = "perfilId é obrigatório.")
        Long perfilId,

        @Size(max = 20, message = "Escolha no máximo 20 categorias.")
        Set<@NotNull(message = "categoriaIds não pode conter valores nulos.") Long> categoriaIds,

        @Min(value = 1, message = "Duração máxima deve ser maior que zero.")
        Integer duracaoMaxMin,

        @NotNull(message = "Companhia é obrigatória (SOZINHO, CASAL, FAMILIA ou AMIGOS).")
        Companhia companhia,

        @NotNull(message = "Clima é obrigatório (LEVE, EMOCIONANTE, TENSO ou REFLEXIVO).")
        Clima clima,

        @Size(max = 300, message = "Descrição deve ter no máximo 300 caracteres.")
        String descricao) {
}
