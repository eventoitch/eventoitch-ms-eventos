package com.eventoitch.eventos.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

/** Una ocurrencia del evento: donde y cuando se realiza. El mismo evento puede tener varias. */
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class ProgramacionDTO {

    @NotNull(message = "espacioId es obligatorio")
    private Long espacioId;

    @NotNull(message = "fechaInicio es obligatoria")
    private LocalDate fechaInicio;

    /** Si no viene, la programacion dura un solo dia. */
    private LocalDate fechaFin;

    @NotNull(message = "horaInicio es obligatoria")
    private LocalTime horaInicio;

    @NotNull(message = "horaFin es obligatoria")
    private LocalTime horaFin;
}
