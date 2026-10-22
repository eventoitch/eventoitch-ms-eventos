package com.eventoitch.eventos.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Aviso para todos los inscritos a un evento; Notificaciones resuelve los destinatarios. */
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class NotificacionEventoDTO {

    private Long eventoId;
    private String titulo;
    private String mensaje;
    /** EMAIL o SISTEMA. */
    private String tipo;
}
