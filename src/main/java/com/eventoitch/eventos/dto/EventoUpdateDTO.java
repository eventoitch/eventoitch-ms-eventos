package com.eventoitch.eventos.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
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

    /** Opcional (1 a 100): % de asistencia necesario para la constancia. Si no se manda, no cambia. */
    @Min(value = 1, message = "porcentajeAsistenciaMinimo debe estar entre 1 y 100")
    @Max(value = 100, message = "porcentajeAsistenciaMinimo debe estar entre 1 y 100")
    private Integer porcentajeAsistenciaMinimo;

    /** Opcional. Sirve tambien para asignar ciclo a los eventos anteriores. */
    @Pattern(regexp = EventoRequestDTO.FORMATO_CICLO, message = "ciclo debe ser AAAA-1 o AAAA-2, por ejemplo 2027-1")
    private String ciclo;
}
