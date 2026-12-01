package com.eventoitch.eventos.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** DTO espejo de Inscripciones: solo lo necesario para saber a quien avisar. */
@JsonIgnoreProperties(ignoreUnknown = true)
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class InscripcionDTO {

    private Long id;
    private Long estudianteId;
    private String estado;
}
