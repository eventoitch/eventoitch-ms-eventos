package com.eventoitch.eventos.client;

import com.eventoitch.eventos.dto.AgendaDTO;
import com.eventoitch.eventos.dto.AgendaReservaDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "agenda", url = "${agenda.service.url:}")
public interface AgendaClient {

    @PostMapping(value = "api/agenda/reservar")
    AgendaDTO reservar(@RequestBody AgendaReservaDTO request);

    @GetMapping(value = "api/agenda/evento/{eventoId}")
    AgendaDTO getByEvento(@PathVariable("eventoId") Long eventoId);

    @PutMapping(value = "api/agenda/evento/{eventoId}")
    AgendaDTO actualizar(@PathVariable("eventoId") Long eventoId, @RequestBody AgendaReservaDTO request);

    @DeleteMapping(value = "api/agenda/evento/{eventoId}")
    void liberar(@PathVariable("eventoId") Long eventoId);
}
