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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(value = "api/evento")
@RequiredArgsConstructor
public class EventoController {

    private final EventoService eventoService;

    @PostMapping("save")
    public ResponseEntity<EventoResponseDTO> save(@Valid @RequestBody EventoRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventoService.save(request));
    }

    @GetMapping
    public ResponseEntity<List<EventoResponseDTO>> getAll() {
        return ResponseEntity.ok(eventoService.getAll());
    }

    /** Todos los parametros son opcionales y se combinan con AND. */
    @GetMapping("buscar")
    public ResponseEntity<List<EventoResponseDTO>> buscar(@RequestParam(required = false) Long id,
                                                          @RequestParam(required = false) String titulo,
                                                          @RequestParam(required = false) String lugar,
                                                          @RequestParam(required = false) Long espacioId) {
        return ResponseEntity.ok(eventoService.buscar(
                EventoFiltroDTO.builder().id(id).titulo(titulo).lugar(lugar).espacioId(espacioId).build()));
    }

    @PostMapping("{idEvento}/programacion")
    public ResponseEntity<EventoResponseDTO> agregarProgramacion(@PathVariable Long idEvento,
                                                                 @Valid @RequestBody ProgramacionDTO programacion) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventoService.agregarProgramacion(idEvento, programacion));
    }

    @GetMapping("{idEvento}")
    public ResponseEntity<EventoResponseDTO> getById(@PathVariable Long idEvento) {
        return ResponseEntity.ok(eventoService.getById(idEvento));
    }

    @GetMapping("categoria/{categoriaId}")
    public ResponseEntity<List<EventoResponseDTO>> getByCategoria(@PathVariable Long categoriaId) {
        return ResponseEntity.ok(eventoService.getByCategoria(categoriaId));
    }

    @GetMapping("organizador/{organizadorId}")
    public ResponseEntity<List<EventoResponseDTO>> getByOrganizador(@PathVariable Long organizadorId) {
        return ResponseEntity.ok(eventoService.getByOrganizador(organizadorId));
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
