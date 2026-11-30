package com.example.demo;

import com.example.demo.config.TokenConfig;
import com.example.demo.entity.Categoria;
import com.example.demo.entity.Filme;
import com.example.demo.entity.Perfil;
import com.example.demo.entity.Recomendacao;
import com.example.demo.entity.Usuario;
import com.example.demo.entity.enums.TipoPerfil;
import com.example.demo.repository.AvaliacaoRepository;
import com.example.demo.repository.CategoriaRepository;
import com.example.demo.repository.FilmeRepository;
import com.example.demo.repository.PerfilRepository;
import com.example.demo.repository.RecomendacaoRepository;
import com.example.demo.repository.ResumoAvaliacoes;
import com.example.demo.repository.UsuarioRepository;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * POST /recomendacoes com o contexto real de MVC, JWT e OpenAPI; só os
 * repositórios são simulados. Sem LLM_API_KEY, a recomendação sai pelas regras.
 */
@SpringBootTest(properties = {
        "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
                + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
                + "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration,"
                + "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration",
        "DB_PASSWORD=apenas-teste-sem-banco",
        "jwt.secret=segredo-apenas-para-os-testes-locais",
        "llm.api-key="
})
@AutoConfigureMockMvc
class RecomendacaoApiTests {

    @Autowired MockMvc mvc;
    @Autowired TokenConfig tokens;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean PerfilRepository perfis;
    @MockitoBean FilmeRepository filmes;
    @MockitoBean CategoriaRepository categorias;
    @MockitoBean AvaliacaoRepository avaliacoes;
    @MockitoBean RecomendacaoRepository recomendacoes;

    private String bearer;

    @BeforeEach
    void configurar() {
        Usuario conta = new Usuario();
        conta.setId(10L);
        conta.setNome("Gustavo");
        conta.setEmail("gustavo@exemplo.com");
        conta.setSenhaHash("x");
        when(usuarios.findByEmail(conta.getEmail())).thenReturn(Optional.of(conta));
        bearer = "Bearer " + tokens.generateToken(conta);

        Perfil perfil = new Perfil();
        perfil.setId(1L);
        perfil.setUsuario(conta);
        perfil.setNomePerfil("Gustavo");
        perfil.setTipo(TipoPerfil.ADULTO);
        when(perfis.findByIdAndUsuarioId(1L, 10L)).thenReturn(Optional.of(perfil));

        Categoria aventura = new Categoria();
        aventura.setId(1L);
        aventura.setNome("Aventura");
        when(filmes.findAllComCategorias()).thenReturn(List.of(
                filme(1L, "Up", "L", 96, aventura),
                filme(2L, "Interestelar", "10", 169, aventura),
                filme(3L, "Matrix", "14", 136)));
        when(avaliacoes.resumoPorFilme()).thenReturn(List.of(new ResumoAvaliacoes(2L, 4.8, 5L)));
        when(recomendacoes.save(any(Recomendacao.class))).thenAnswer(i -> {
            Recomendacao r = i.getArgument(0);
            r.setId(7L);
            return r;
        });
    }

    @Test
    void semTokenRetorna401() throws Exception {
        mvc.perform(post("/recomendacoes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"perfilId\":1,\"companhia\":\"SOZINHO\",\"clima\":\"LEVE\"}"))
                .andExpect(status().isUnauthorized());
        verify(recomendacoes, never()).save(any(Recomendacao.class));
    }

    @Test
    void perfilDeOutraContaRetorna404() throws Exception {
        mvc.perform(post("/recomendacoes").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"perfilId\":20,\"companhia\":\"SOZINHO\",\"clima\":\"LEVE\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Perfil não encontrado."));
        verify(recomendacoes, never()).save(any(Recomendacao.class));
    }

    @Test
    void validaOCorpo() throws Exception {
        String descricaoLonga = "a".repeat(301);
        mvc.perform(post("/recomendacoes").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"perfilId\":1,\"clima\":\"LEVE\",\"descricao\":\"" + descricaoLonga + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.companhia").exists())
                .andExpect(jsonPath("$.campos.descricao").exists());
    }

    @Test
    void recomendaPelasRegrasQuandoAIaNaoEstaConfigurada() throws Exception {
        mvc.perform(post("/recomendacoes").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"perfilId\":1,\"categoriaIds\":[],\"duracaoMaxMin\":null,"
                                + "\"companhia\":\"SOZINHO\",\"clima\":\"EMOCIONANTE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.origem").value("REGRAS"))
                .andExpect(jsonPath("$.aviso").isString())
                .andExpect(jsonPath("$.recomendacoes.length()").value(3))
                .andExpect(jsonPath("$.recomendacoes[0].filme.titulo").value("Interestelar"))
                .andExpect(jsonPath("$.recomendacoes[0].filme.mediaAvaliacoes").value(4.8))
                .andExpect(jsonPath("$.recomendacoes[0].filme.categorias[0].nome").value("Aventura"))
                .andExpect(jsonPath("$.recomendacoes[0].justificativa").isString());
    }

    @Test
    void openApiDocumentaARecomendacao() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/recomendacoes'].post.tags[0]").value("Recomendacao"))
                .andExpect(jsonPath("$.paths['/recomendacoes'].post.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/recomendacoes'].post.responses['404']").exists());
    }

    private static Filme filme(Long id, String titulo, String classificacao, int duracao, Categoria... categorias) {
        Filme f = new Filme();
        f.setId(id);
        f.setTitulo(titulo);
        f.setAnoLancamento(2000);
        f.setDuracaoMin(duracao);
        f.setClassificacaoIndicativa(classificacao);
        f.setCategorias(new LinkedHashSet<>(List.of(categorias)));
        return f;
    }
}
