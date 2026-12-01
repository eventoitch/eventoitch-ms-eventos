package com.eventoitch.eventos.client;

import com.eventoitch.eventos.dto.AgendaDTO;
import com.eventoitch.eventos.dto.AgendaReservaDTO;
import com.eventoitch.eventos.dto.TituloEventoDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@FeignClient(name = "ms-agenda", url = "${agenda.service.url:}")
public interface AgendaClient {

    @PostMapping(value = "api/agenda/reservar")
    AgendaDTO reservar(@RequestBody AgendaReservaDTO request);

    /** Todas las programaciones activas (una sola llamada para armar listas de eventos). */
    default List<AgendaDTO> getAll() {
        return buscar(null, null);
    }

    @GetMapping(value = "api/agenda/evento/{eventoId}")
    List<AgendaDTO> getByEvento(@PathVariable("eventoId") Long eventoId);

    /** Busca programaciones por nombre o id de espacio; los parametros nulos no se envian. */
    @GetMapping(value = "api/agenda/buscar")
    List<AgendaDTO> buscar(@RequestParam(value = "espacio", required = false) String espacio,
                           @RequestParam(value = "espacioId", required = false) Long espacioId);

    @PutMapping(value = "api/agenda/{idAgenda}")
    AgendaDTO actualizar(@PathVariable("idAgenda") Long idAgenda, @RequestBody AgendaReservaDTO request);

    @PutMapping(value = "api/agenda/evento/{eventoId}/titulo")
    void actualizarTitulo(@PathVariable("eventoId") Long eventoId, @RequestBody TituloEventoDTO request);

    @DeleteMapping(value = "api/agenda/{idAgenda}")
    void liberar(@PathVariable("idAgenda") Long idAgenda);

    @DeleteMapping(value = "api/agenda/evento/{eventoId}")
    void liberarPorEvento(@PathVariable("eventoId") Long eventoId);
}
