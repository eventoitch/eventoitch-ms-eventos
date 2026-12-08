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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping(value = "api/evento")
@RequiredArgsConstructor
public class EventoController {

    private final EventoService eventoService;

    /**
     * Crea un evento. Un ORGANIZADOR siempre lo crea a su nombre (usuarioId del token), aunque el cuerpo
     * traiga otro organizadorId; un ADMINISTRADOR puede asignarlo y, si no lo manda, queda a su nombre.
     * Los roles permitidos se revisan en SecurityConfig.
     */
    @PostMapping("save")
    public ResponseEntity<EventoResponseDTO> save(@Valid @RequestBody EventoRequestDTO request,
                                                  @AuthenticationPrincipal Jwt jwt) {
        request.setOrganizadorId(organizadorDe(request, jwt));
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
                                                                 @Valid @RequestBody ProgramacionDTO programacion,
                                                                 @AuthenticationPrincipal Jwt jwt) {
        exigirPropietario(idEvento, jwt);
        return ResponseEntity.created(URI.create("/api/evento/" + idEvento))
                .body(eventoService.agregarProgramacion(idEvento, programacion));
    }

    @GetMapping("{idEvento}")
    public ResponseEntity<EventoResponseDTO> getById(@PathVariable Long idEvento) {
        return ResponseEntity.ok(eventoService.getById(idEvento));
    }

    @PutMapping("{idEvento}")
    public ResponseEntity<EventoResponseDTO> update(@PathVariable Long idEvento,
                                                    @Valid @RequestBody EventoUpdateDTO request,
                                                    @AuthenticationPrincipal Jwt jwt) {
        exigirPropietario(idEvento, jwt);
        return ResponseEntity.ok(eventoService.update(idEvento, request));
    }

    @DeleteMapping("{idEvento}")
    public ResponseEntity<Void> delete(@PathVariable Long idEvento, @AuthenticationPrincipal Jwt jwt) {
        exigirPropietario(idEvento, jwt);
        eventoService.delete(idEvento);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("{idEvento}/en-riesgo")
    public ResponseEntity<EventoResponseDTO> marcarEnRiesgo(@PathVariable Long idEvento, @AuthenticationPrincipal Jwt jwt) {
        exigirPropietario(idEvento, jwt);
        return ResponseEntity.ok(eventoService.marcarEnRiesgo(idEvento));
    }

    @PutMapping("{idEvento}/decision")
    public ResponseEntity<EventoResponseDTO> decidir(@PathVariable Long idEvento,
                                                     @Valid @RequestBody DecisionRequestDTO decision,
                                                     @AuthenticationPrincipal Jwt jwt) {
        exigirPropietario(idEvento, jwt);
        return ResponseEntity.ok(eventoService.decidir(idEvento, decision));
    }

    @PutMapping("{idEvento}/finalizar")
    public ResponseEntity<EventoResponseDTO> finalizar(@PathVariable Long idEvento, @AuthenticationPrincipal Jwt jwt) {
        exigirPropietario(idEvento, jwt);
        return ResponseEntity.ok(eventoService.finalizar(idEvento));
    }

    /** Salvo el ADMINISTRADOR, solo el organizador del evento puede modificarlo (403). */
    private void exigirPropietario(Long idEvento, Jwt jwt) {
        if (!"ADMINISTRADOR".equals(jwt.getClaimAsString("rol"))) {
            eventoService.validarPropietario(idEvento, jwt.<Number>getClaim("usuarioId").longValue());
        }
    }

    private static Long organizadorDe(EventoRequestDTO request, Jwt jwt) {
        Long usuarioId = jwt.<Number>getClaim("usuarioId").longValue();
        boolean esAdministrador = "ADMINISTRADOR".equals(jwt.getClaimAsString("rol"));
        return esAdministrador && request.getOrganizadorId() != null ? request.getOrganizadorId() : usuarioId;
    }
}
