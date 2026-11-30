package com.example.demo.service;

import com.example.demo.entity.enums.Companhia;
import com.example.demo.entity.enums.TipoPerfil;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Regras de classificação indicativa da recomendação.
 *
 * <p>Na API a classificação do filme é um texto livre (o front só oferece
 * L, 10, 12, 14, 16 e 18). Aqui ela é convertida para a idade mínima; um
 * valor fora desse padrão é tratado como desconhecido e nunca é liberado
 * quando existe limite (perfil infantil ou família com crianças), para que
 * um cadastro mal preenchido não chegue a uma criança.
 *
 * <table>
 *   <tr><th>Situação</th><th>Classificações permitidas</th></tr>
 *   <tr><td>Perfil INFANTIL</td><td>L e 10</td></tr>
 *   <tr><td>Perfil ADULTO, companhia FAMILIA</td><td>L, 10 e 12</td></tr>
 *   <tr><td>Perfil ADULTO, demais casos</td><td>Todas</td></tr>
 * </table>
 */
public final class ClassificacaoIndicativa {

    private static final Set<Integer> IDADES_VALIDAS = Set.of(0, 10, 12, 14, 16, 18);

    private ClassificacaoIndicativa() {
    }

    /** Idade mínima da classificação ("L" = 0), ou vazio se o valor não for reconhecido. */
    public static OptionalInt idadeMinima(String classificacao) {
        if (classificacao == null) {
            return OptionalInt.empty();
        }
        String valor = classificacao.trim().toUpperCase(Locale.ROOT)
                .replace("ANOS", "")
                .replace("+", "")
                .trim();
        if (valor.equals("L") || valor.equals("LIVRE")) {
            return OptionalInt.of(0);
        }
        if (!valor.matches("\\d{1,2}")) {
            return OptionalInt.empty();
        }
        int idade = Integer.parseInt(valor);
        return IDADES_VALIDAS.contains(idade) ? OptionalInt.of(idade) : OptionalInt.empty();
    }

    /** Idade máxima permitida para o perfil e a companhia, ou vazio quando não há limite. */
    public static OptionalInt limite(TipoPerfil tipoPerfil, Companhia companhia) {
        if (tipoPerfil == TipoPerfil.INFANTIL) {
            return OptionalInt.of(10);
        }
        if (companhia == Companhia.FAMILIA) {
            return OptionalInt.of(12);
        }
        return OptionalInt.empty();
    }

    public static boolean permitida(String classificacao, TipoPerfil tipoPerfil, Companhia companhia) {
        OptionalInt limite = limite(tipoPerfil, companhia);
        if (limite.isEmpty()) {
            return true;
        }
        OptionalInt idade = idadeMinima(classificacao);
        return idade.isPresent() && idade.getAsInt() <= limite.getAsInt();
    }
}
