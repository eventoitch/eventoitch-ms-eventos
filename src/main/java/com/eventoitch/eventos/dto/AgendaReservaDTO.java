package com.eventoitch.eventos.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

/** Cuerpo de POST/PUT hacia Agenda (los campos nulos se omiten en la actualizacion). */
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class AgendaReservaDTO {

    private Long eventoId;
    private String tituloEvento;
    private Long espacioId;
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private LocalTime horaInicio;
    private LocalTime horaFin;
}
