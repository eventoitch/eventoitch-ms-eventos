package com.eventoitch.eventos.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

/** DTO espejo de Agenda. */
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class AgendaDTO {

    private Long idAgenda;
    private Long eventoId;
    private String tituloEvento;
    private Long espacioId;
    private String nombreEspacio;
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private LocalTime horaInicio;
    private LocalTime horaFin;
    private String estadoDisponibilidad;
}
