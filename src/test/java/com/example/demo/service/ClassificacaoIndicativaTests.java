package com.example.demo.service;

import com.example.demo.entity.enums.Companhia;
import com.example.demo.entity.enums.TipoPerfil;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassificacaoIndicativaTests {

    @Test
    void reconheceOsFormatosComuns() {
        assertEquals(OptionalInt.of(0), ClassificacaoIndicativa.idadeMinima("L"));
        assertEquals(OptionalInt.of(0), ClassificacaoIndicativa.idadeMinima(" livre "));
        assertEquals(OptionalInt.of(12), ClassificacaoIndicativa.idadeMinima("12"));
        assertEquals(OptionalInt.of(14), ClassificacaoIndicativa.idadeMinima("14 anos"));
        assertEquals(OptionalInt.of(16), ClassificacaoIndicativa.idadeMinima("16+"));
    }

    @Test
    void valorDesconhecidoFicaVazio() {
        assertTrue(ClassificacaoIndicativa.idadeMinima(null).isEmpty());
        assertTrue(ClassificacaoIndicativa.idadeMinima("Proibido").isEmpty());
        assertTrue(ClassificacaoIndicativa.idadeMinima("11").isEmpty());
    }

    @Test
    void perfilInfantilSoPermiteLivreE10() {
        assertTrue(ClassificacaoIndicativa.permitida("L", TipoPerfil.INFANTIL, Companhia.SOZINHO));
        assertTrue(ClassificacaoIndicativa.permitida("10", TipoPerfil.INFANTIL, Companhia.AMIGOS));
        assertFalse(ClassificacaoIndicativa.permitida("12", TipoPerfil.INFANTIL, Companhia.SOZINHO));
        assertFalse(ClassificacaoIndicativa.permitida("Proibido", TipoPerfil.INFANTIL, Companhia.SOZINHO));
    }

    @Test
    void adultoComFamiliaPermiteAte12() {
        assertTrue(ClassificacaoIndicativa.permitida("12", TipoPerfil.ADULTO, Companhia.FAMILIA));
        assertFalse(ClassificacaoIndicativa.permitida("14", TipoPerfil.ADULTO, Companhia.FAMILIA));
        assertFalse(ClassificacaoIndicativa.permitida("Proibido", TipoPerfil.ADULTO, Companhia.FAMILIA));
    }

    @Test
    void adultoNosDemaisCasosPermiteTudo() {
        assertTrue(ClassificacaoIndicativa.permitida("18", TipoPerfil.ADULTO, Companhia.SOZINHO));
        assertTrue(ClassificacaoIndicativa.permitida("Proibido", TipoPerfil.ADULTO, Companhia.CASAL));
    }
}
