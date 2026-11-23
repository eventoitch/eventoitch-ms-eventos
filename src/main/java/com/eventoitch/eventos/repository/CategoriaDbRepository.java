package com.eventoitch.eventos.repository;

import com.eventoitch.eventos.dto.CategoriaDTO;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** Lee la tabla categorias de la BD de Categorias (solo lectura, consulta parametrizada). */
@Repository
public class CategoriaDbRepository {

    private final JdbcTemplate jdbc;
    private final String sql;

    public CategoriaDbRepository(@Qualifier("categoriasJdbcTemplate") JdbcTemplate jdbc,
                                 @Value("${externo.categorias.schema}") String schema) {
        // El schema sale de configuracion, no del usuario; se valida para que no pueda inyectar SQL.
        if (!schema.matches("[A-Za-z0-9_]+")) {
            throw new IllegalStateException("Nombre de schema invalido para Categorias: " + schema);
        }
        this.jdbc = jdbc;
        this.sql = "SELECT id, nombre, estatus FROM `" + schema + "`.categorias WHERE id = ?";
    }

    public Optional<CategoriaDTO> findById(Long id) {
        return jdbc.query(sql,
                (rs, rowNum) -> new CategoriaDTO(rs.getLong("id"), rs.getString("nombre"),
                        (Integer) rs.getObject("estatus")),
                id).stream().findFirst();
    }
}
