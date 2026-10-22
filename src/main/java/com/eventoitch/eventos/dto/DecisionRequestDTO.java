package com.eventoitch.eventos.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

/** Decision del organizador cuando el evento esta en riesgo (o cuando necesita cambiarlo). */
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class DecisionRequestDTO {

    @NotNull(message = "accion es obligatoria")
    private AccionOrganizador accion;

    /** Obligatorio con CAMBIAR_UBICACION. */
    private Long nuevoEspacioId;

    /** Obligatorios con REPROGRAMAR. */
    private LocalDate nuevaFecha;
    private LocalTime nuevaHoraInicio;
    private LocalTime nuevaHoraFin;

    private String motivo;
}
