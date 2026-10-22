package com.eventoitch.eventos.dto;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Edicion de datos descriptivos. El espacio y el horario se cambian con la decision del organizador. */
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class EventoUpdateDTO {

    private String titulo;
    private String descripcion;
    private Long categoriaId;

    @Min(value = 1, message = "cupoMaximo debe ser mayor a 0")
    private Integer cupoMaximo;
}
