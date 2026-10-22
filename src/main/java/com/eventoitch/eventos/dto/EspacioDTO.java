package com.eventoitch.eventos.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** DTO espejo de Espacios. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class EspacioDTO {

    private Long id;
    private String nombre;
    private Integer capacidad;
    private Boolean esAlAireLibre;
    private String estado;
    private Integer estatus;
}
