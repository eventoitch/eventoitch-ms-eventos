package com.eventoitch.eventos.client;

import com.eventoitch.eventos.dto.InscripcionDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@FeignClient(name = "inscripciones", url = "${inscripciones.service.url:}")
public interface InscripcionClient {

    /** Inscripciones del evento en cualquier estado. Inscripciones solo lo permite a ORGANIZADOR y ADMINISTRADOR. */
    @GetMapping(value = "api/inscripciones/evento/{eventoId}")
    List<InscripcionDTO> getByEvento(@PathVariable("eventoId") Long eventoId);
}
