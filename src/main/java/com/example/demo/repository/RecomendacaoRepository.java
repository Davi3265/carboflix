package com.example.demo.repository;

import com.example.demo.entity.Recomendacao;
import com.example.demo.entity.enums.OrigemRecomendacao;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecomendacaoRepository extends JpaRepository<Recomendacao, Long> {

    /** Quantas recomendações da conta (somando todos os perfis) usaram a origem informada desde o instante dado. */
    long countByPerfilUsuarioIdAndOrigemAndCriadoEmAfter(Long usuarioId, OrigemRecomendacao origem,
                                                          LocalDateTime desde);
}
