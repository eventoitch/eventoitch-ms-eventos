package com.eventoitch.eventos.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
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

    @NotBlank(message = "titulo es obligatorio")
    @Size(max = 255, message = "titulo no puede pasar de 255 caracteres")
    private String titulo;

    @Size(max = 1000, message = "descripcion no puede pasar de 1000 caracteres")
    private String descripcion;

    @NotNull(message = "categoriaId es obligatorio")
    private Long categoriaId;

    @NotNull(message = "organizadorId es obligatorio")
    private Long organizadorId;

    @NotNull(message = "cupoMaximo es obligatorio")
    @Min(value = 1, message = "cupoMaximo debe ser mayor a 0")
    private Integer cupoMaximo;

    @NotNull(message = "esAlAireLibre es obligatorio")
    private Boolean esAlAireLibre;

    /** Fechas y lugares donde se realiza. No se guardan en Eventos: se envian a Agenda. */
    @NotEmpty(message = "programaciones debe tener al menos una")
    @Valid
    private List<ProgramacionDTO> programaciones;
}
