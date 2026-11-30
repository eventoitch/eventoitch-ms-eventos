package com.eventoitch.eventos.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record NotificacionCreadaDTO(Long id) {
}
