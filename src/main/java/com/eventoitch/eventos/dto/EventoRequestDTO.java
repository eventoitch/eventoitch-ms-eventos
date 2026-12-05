package com.eventoitch.eventos.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class EventoRequestDTO {

    public static final String FORMATO_CICLO = "\\d{4}-[12]";

    @NotBlank(message = "titulo es obligatorio")
    @Size(max = 255, message = "titulo no puede pasar de 255 caracteres")
    private String titulo;

    @Size(max = 1000, message = "descripcion no puede pasar de 1000 caracteres")
    private String descripcion;

    /** Edicion del evento. El mismo evento en otro ciclo es un registro nuevo. */
    @NotBlank(message = "ciclo es obligatorio")
    @Pattern(regexp = EventoRequestDTO.FORMATO_CICLO, message = "ciclo debe ser AAAA-1 o AAAA-2, por ejemplo 2027-1")
    private String ciclo;

    @NotNull(message = "categoriaId es obligatorio")
    private Long categoriaId;

    /**
     * Solo lo usa un ADMINISTRADOR para crear el evento a nombre de un organizador. Si crea un
     * ORGANIZADOR, o el administrador no lo manda, se toma el usuarioId del token (EventoController).
     */
    private Long organizadorId;

    @NotNull(message = "cupoMaximo es obligatorio")
    @Min(value = 1, message = "cupoMaximo debe ser mayor a 0")
    private Integer cupoMaximo;

    @NotNull(message = "esAlAireLibre es obligatorio")
    private Boolean esAlAireLibre;

    /** Opcional (1 a 100): % de asistencia necesario para la constancia. Si no se manda, es automatico segun la duracion. */
    @Min(value = 1, message = "porcentajeAsistenciaMinimo debe estar entre 1 y 100")
    @Max(value = 100, message = "porcentajeAsistenciaMinimo debe estar entre 1 y 100")
    private Integer porcentajeAsistenciaMinimo;

    /** Fechas y lugares donde se realiza. No se guardan en Eventos: se envian a Agenda. */
    @NotEmpty(message = "programaciones debe tener al menos una")
    @Valid
    private List<ProgramacionDTO> programaciones;
}
