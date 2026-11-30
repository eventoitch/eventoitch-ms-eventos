package com.eventoitch.eventos.dto;

/** Cuerpo de POST api/notificaciones: una notificacion por usuario. */
public record NotificacionRequestDTO(Long idUsuario, String titulo, String mensaje, Long idTipo) {
}
