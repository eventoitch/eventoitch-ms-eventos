package com.eventoitch.eventos.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "evento")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Evento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idEvento;

    @Column(name = "titulo", nullable = false)
    private String titulo;

    @Column(name = "descripcion", length = 1000)
    private String descripcion;

    /** Referencia debil al microservicio Categorias (no es llave foranea). */
    @Column(name = "categoriaId", nullable = false)
    private Long categoriaId;

    /** Referencia debil al microservicio Espacios. */
    @Column(name = "espacioId", nullable = false)
    private Long espacioId;

    /** Referencia debil al microservicio Usuarios. */
    @Column(name = "organizadorId", nullable = false)
    private Long organizadorId;

    @Column(name = "cupoMaximo", nullable = false)
    private Integer cupoMaximo;

    @Column(name = "esAlAireLibre", nullable = false)
    private Boolean esAlAireLibre;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false)
    private EstadoEvento estado;

    /** 1 = activo, 0 = inactivo (borrado logico). */
    @Column(name = "estatus", nullable = false)
    private Integer estatus;
}
