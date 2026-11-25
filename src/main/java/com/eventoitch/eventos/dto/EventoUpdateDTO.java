package com.eventoitch.eventos.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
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

    @Size(max = 255, message = "titulo no puede pasar de 255 caracteres")
    private String titulo;

    @Size(max = 1000, message = "descripcion no puede pasar de 1000 caracteres")
    private String descripcion;
    private Long categoriaId;

    @Min(value = 1, message = "cupoMaximo debe ser mayor a 0")
    private Integer cupoMaximo;
}
