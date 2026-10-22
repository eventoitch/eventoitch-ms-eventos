package com.eventoitch.eventos.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class EventoRequestDTO {

    @NotBlank(message = "titulo es obligatorio")
    private String titulo;

    private String descripcion;

    @NotNull(message = "categoriaId es obligatorio")
    private Long categoriaId;

    @NotNull(message = "espacioId es obligatorio")
    private Long espacioId;

    @NotNull(message = "organizadorId es obligatorio")
    private Long organizadorId;

    @NotNull(message = "cupoMaximo es obligatorio")
    @Min(value = 1, message = "cupoMaximo debe ser mayor a 0")
    private Integer cupoMaximo;

    @NotNull(message = "esAlAireLibre es obligatorio")
    private Boolean esAlAireLibre;

    // Datos de programacion: no se guardan en Eventos, se envian a Agenda.
    @NotNull(message = "fecha es obligatoria")
    private LocalDate fecha;

    @NotNull(message = "horaInicio es obligatoria")
    private LocalTime horaInicio;

    @NotNull(message = "horaFin es obligatoria")
    private LocalTime horaFin;
}
