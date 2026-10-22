package com.eventoitch.eventos.client;

import com.eventoitch.eventos.dto.NotificacionEventoDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "notificaciones", url = "${notificaciones.service.url:}")
public interface NotificacionClient {

    @PostMapping(value = "api/notificacion/evento")
    void notificarInscritos(@RequestBody NotificacionEventoDTO request);
}
