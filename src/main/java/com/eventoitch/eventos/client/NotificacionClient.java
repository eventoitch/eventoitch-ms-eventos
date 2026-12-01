package com.eventoitch.eventos.client;

import com.eventoitch.eventos.dto.NotificacionCreadaDTO;
import com.eventoitch.eventos.dto.NotificacionRequestDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "ms-notificaciones", url = "${notificaciones.service.url:}")
public interface NotificacionClient {

    /** Devuelve una lista de tipos, o un objeto {"mensaje": ...} cuando no hay ninguno: por eso es Object. */
    @GetMapping(value = "api/tipos-notificacion")
    Object getTiposActivos();

    @PostMapping(value = "api/notificaciones")
    NotificacionCreadaDTO crear(@RequestBody NotificacionRequestDTO request);

    /** La bandeja del usuario solo muestra las notificaciones enviadas. */
    @PostMapping(value = "api/notificaciones/{id}/enviar")
    void enviar(@PathVariable("id") Long id);
}
