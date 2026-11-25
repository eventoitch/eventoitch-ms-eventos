package com.eventoitch.eventos.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Conexion a la base de datos de Categorias (de un companero), separada de la nuestra.
 * No es un DataSource bean: asi Spring Boot sigue usando solo nuestra conexion principal.
 */
@Configuration
public class CategoriasDbConfig {

    @Bean
    public JdbcTemplate categoriasJdbcTemplate(
            @Value("${externo.categorias.host}") String host,
            @Value("${externo.categorias.port}") int port,
            @Value("${externo.categorias.user}") String user,
            @Value("${externo.categorias.password}") String password,
            @Value("${externo.categorias.ssl-mode}") String sslMode) {
        HikariDataSource ds = new HikariDataSource();
        ds.setPoolName("categorias-db");
        ds.setDriverClassName("com.mysql.cj.jdbc.Driver");
        ds.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/?sslMode=" + sslMode);
        ds.setUsername(user);
        ds.setPassword(password);
        ds.setMaximumPoolSize(3);
        return new JdbcTemplate(ds);
    }
}
