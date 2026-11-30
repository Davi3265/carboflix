package com.example.demo.repository;

import com.example.demo.entity.Filme;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FilmeRepository extends JpaRepository<Filme, Long> {

    /** Todos os filmes já com as categorias carregadas (usado pela recomendação). */
    @Query("SELECT DISTINCT f FROM Filme f LEFT JOIN FETCH f.categorias")
    List<Filme> findAllComCategorias();
}
