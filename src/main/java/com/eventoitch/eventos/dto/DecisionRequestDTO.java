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

    /**
     * Programacion afectada. Si el evento tiene una sola, es opcional. Con varias es obligatorio para
     * CAMBIAR_UBICACION y REPROGRAMAR; en CANCELAR, sin agendaId se cancela el evento completo.
     */
    private Long agendaId;

    /** Obligatorio con CAMBIAR_UBICACION. */
    private Long nuevoEspacioId;

    /** Obligatorios con REPROGRAMAR. */
    private LocalDate nuevaFechaInicio;
    /** Opcional: si no viene se conserva la duracion en dias de la programacion. */
    private LocalDate nuevaFechaFin;
    private LocalTime nuevaHoraInicio;
    private LocalTime nuevaHoraFin;

    private String motivo;
}
