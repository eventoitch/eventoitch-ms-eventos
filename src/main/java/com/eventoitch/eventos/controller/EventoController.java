package com.eventoitch.eventos.controller;

import com.eventoitch.eventos.dto.DecisionRequestDTO;
import com.eventoitch.eventos.dto.EventoFiltroDTO;
import com.eventoitch.eventos.dto.EventoRequestDTO;
import com.eventoitch.eventos.dto.EventoResponseDTO;
import com.eventoitch.eventos.dto.EventoUpdateDTO;
import com.eventoitch.eventos.dto.ProgramacionDTO;
import com.eventoitch.eventos.service.EventoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping(value = "api/evento")
@RequiredArgsConstructor
public class EventoController {

    private final EventoService eventoService;

    @PostMapping("save")
    public ResponseEntity<EventoResponseDTO> save(@Valid @RequestBody EventoRequestDTO request) {
        EventoResponseDTO creado = eventoService.save(request);
        return ResponseEntity.created(URI.create("/api/evento/" + creado.getIdEvento())).body(creado);
    }

    /** Listado unico de eventos activos. Parametros opcionales, combinados con AND; sin parametros los devuelve todos. */
    @GetMapping("buscar")
    public ResponseEntity<List<EventoResponseDTO>> buscar(@RequestParam(required = false) Long id,
                                                          @RequestParam(required = false) String titulo,
                                                          @RequestParam(required = false) String lugar,
                                                          @RequestParam(required = false) Long espacioId,
                                                          @RequestParam(required = false) Long categoriaId,
                                                          @RequestParam(required = false) Long organizadorId,
                                                          @RequestParam(required = false) String ciclo) {
        return ResponseEntity.ok(eventoService.buscar(EventoFiltroDTO.builder().id(id).titulo(titulo).lugar(lugar)
                .espacioId(espacioId).categoriaId(categoriaId).organizadorId(organizadorId).ciclo(ciclo).build()));
    }

    /** Todos los eventos activos. Lo usan Inscripciones y Constancias; equivale a buscar sin filtros. */
    @GetMapping
    public ResponseEntity<List<EventoResponseDTO>> listar() {
        return ResponseEntity.ok(eventoService.buscar(new EventoFiltroDTO()));
    }

    @PostMapping("{idEvento}/programacion")
    public ResponseEntity<EventoResponseDTO> agregarProgramacion(@PathVariable Long idEvento,
                                                                 @Valid @RequestBody ProgramacionDTO programacion) {
        return ResponseEntity.created(URI.create("/api/evento/" + idEvento))
                .body(eventoService.agregarProgramacion(idEvento, programacion));
    }

    @GetMapping("{idEvento}")
    public ResponseEntity<EventoResponseDTO> getById(@PathVariable Long idEvento) {
        return ResponseEntity.ok(eventoService.getById(idEvento));
    }

    @PutMapping("{idEvento}")
    public ResponseEntity<EventoResponseDTO> update(@PathVariable Long idEvento,
                                                    @Valid @RequestBody EventoUpdateDTO request) {
        return ResponseEntity.ok(eventoService.update(idEvento, request));
    }

    @DeleteMapping("{idEvento}")
    public ResponseEntity<Void> delete(@PathVariable Long idEvento) {
        eventoService.delete(idEvento);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("{idEvento}/en-riesgo")
    public ResponseEntity<EventoResponseDTO> marcarEnRiesgo(@PathVariable Long idEvento) {
        return ResponseEntity.ok(eventoService.marcarEnRiesgo(idEvento));
    }

    @PutMapping("{idEvento}/decision")
    public ResponseEntity<EventoResponseDTO> decidir(@PathVariable Long idEvento,
                                                     @Valid @RequestBody DecisionRequestDTO decision) {
        return ResponseEntity.ok(eventoService.decidir(idEvento, decision));
    }

    @PutMapping("{idEvento}/finalizar")
    public ResponseEntity<EventoResponseDTO> finalizar(@PathVariable Long idEvento) {
        return ResponseEntity.ok(eventoService.finalizar(idEvento));
    }
}
