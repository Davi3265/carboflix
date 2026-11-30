package com.example.demo.entity;

import com.example.demo.entity.enums.Clima;
import com.example.demo.entity.enums.Companhia;
import com.example.demo.entity.enums.OrigemRecomendacao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Histórico das recomendações: as respostas do formulário, os filmes
 * devolvidos e se a lista veio da IA ou só das regras.
 */
@Entity
@Table(name = "recomendacao")
public class Recomendacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "perfil_id", nullable = false)
    private Perfil perfil;

    @Column(name = "categoria_ids", length = 500)
    private String categoriaIds;

    @Column(name = "duracao_max_min")
    private Integer duracaoMaxMin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Companhia companhia;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Clima clima;

    @Column(length = 300)
    private String descricao;

    @Column(name = "filme_ids", nullable = false, length = 255)
    private String filmeIds;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrigemRecomendacao origem;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    public Recomendacao() {
    }

    @PrePersist
    private void registrarCriacao() {
        if (criadoEm == null) {
            criadoEm = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Perfil getPerfil() {
        return perfil;
    }

    public void setPerfil(Perfil perfil) {
        this.perfil = perfil;
    }

    public String getCategoriaIds() {
        return categoriaIds;
    }

    public void setCategoriaIds(String categoriaIds) {
        this.categoriaIds = categoriaIds;
    }

    public Integer getDuracaoMaxMin() {
        return duracaoMaxMin;
    }

    public void setDuracaoMaxMin(Integer duracaoMaxMin) {
        this.duracaoMaxMin = duracaoMaxMin;
    }

    public Companhia getCompanhia() {
        return companhia;
    }

    public void setCompanhia(Companhia companhia) {
        this.companhia = companhia;
    }

    public Clima getClima() {
        return clima;
    }

    public void setClima(Clima clima) {
        this.clima = clima;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public String getFilmeIds() {
        return filmeIds;
    }

    public void setFilmeIds(String filmeIds) {
        this.filmeIds = filmeIds;
    }

    public OrigemRecomendacao getOrigem() {
        return origem;
    }

    public void setOrigem(OrigemRecomendacao origem) {
        this.origem = origem;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(LocalDateTime criadoEm) {
        this.criadoEm = criadoEm;
    }
}
