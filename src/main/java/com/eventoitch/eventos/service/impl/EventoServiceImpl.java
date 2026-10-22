package com.eventoitch.eventos.service.impl;

import com.eventoitch.eventos.client.AgendaClient;
import com.eventoitch.eventos.client.CategoriaClient;
import com.eventoitch.eventos.client.EspacioClient;
import com.eventoitch.eventos.client.NotificacionClient;
import com.eventoitch.eventos.dto.*;
import com.eventoitch.eventos.entity.EstadoEvento;
import com.eventoitch.eventos.entity.Evento;
import com.eventoitch.eventos.mapper.EventoMapper;
import com.eventoitch.eventos.repository.IEventoRepository;
import com.eventoitch.eventos.service.EventoService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@Primary
@Slf4j
@Service
@RequiredArgsConstructor
public class EventoServiceImpl implements EventoService {

    private final IEventoRepository iEventoRepository;
    private final CategoriaClient categoriaClient;
    private final EspacioClient espacioClient;
    private final AgendaClient agendaClient;
    private final NotificacionClient notificacionClient;

    // ---------------------------------------------------------------- Escenario 1: registro de evento

    @Override
    public EventoResponseDTO save(EventoRequestDTO request) {
        log.info("Registrando evento '{}'", request.getTitulo());
        validarCategoria(request.getCategoriaId());
        EspacioDTO espacio = getEspacioOrThrow(request.getEspacioId());
        validarEspacioParaEvento(espacio, request);

        Optional<Evento> existente = iEventoRepository.findByTituloIgnoreCaseAndEspacioIdAndOrganizadorId(
                request.getTitulo(), request.getEspacioId(), request.getOrganizadorId());
        if (existente.isPresent() && existente.get().getEstatus() == 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya existe un evento '" + request.getTitulo() + "' de este organizador en ese espacio");
        }
        Evento evento = existente.orElseGet(Evento::new);
        if (existente.isPresent()) {
            log.info("Reactivando evento inactivo {}", evento.getIdEvento());
        }
        EventoMapper.applyRequest(evento, request);
        evento = iEventoRepository.save(evento);

        // Agenda valida el traslape; si falla, se deja el evento inactivo (compensacion).
        AgendaDTO agenda;
        try {
            agenda = agendaClient.reservar(AgendaReservaDTO.builder()
                    .eventoId(evento.getIdEvento()).espacioId(request.getEspacioId())
                    .fecha(request.getFecha()).horaInicio(request.getHoraInicio())
                    .horaFin(request.getHoraFin()).build());
        } catch (RuntimeException e) {
            evento.setEstatus(0);
            iEventoRepository.save(evento);
            throw traducirErrorAgenda(e);
        }
        return EventoMapper.mapToEventoResponseDTO(evento, agenda);
    }

    // ---------------------------------------------------------------- consultas

    @Override
    public EventoResponseDTO getById(Long idEvento) {
        Evento evento = getEventoOrThrow(idEvento);
        return EventoMapper.mapToEventoResponseDTO(evento, getAgendaOrNull(idEvento));
    }

    @Override
    public List<EventoResponseDTO> getAll() {
        return iEventoRepository.findByEstatus(1).stream().map(this::toResponse).toList();
    }

    @Override
    public List<EventoResponseDTO> getByCategoria(Long categoriaId) {
        return iEventoRepository.findByCategoriaIdAndEstatus(categoriaId, 1).stream().map(this::toResponse).toList();
    }

    @Override
    public List<EventoResponseDTO> getByOrganizador(Long organizadorId) {
        return iEventoRepository.findByOrganizadorIdAndEstatus(organizadorId, 1).stream().map(this::toResponse).toList();
    }

    // ---------------------------------------------------------------- actualizacion y baja

    @Override
    public EventoResponseDTO update(Long idEvento, EventoUpdateDTO request) {
        Evento evento = getEventoOrThrow(idEvento);
        validarModificable(evento);
        if (request.getCategoriaId() != null) {
            validarCategoria(request.getCategoriaId());
            evento.setCategoriaId(request.getCategoriaId());
        }
        if (request.getTitulo() != null && !request.getTitulo().isBlank()) {
            evento.setTitulo(request.getTitulo());
        }
        if (request.getDescripcion() != null) {
            evento.setDescripcion(request.getDescripcion());
        }
        if (request.getCupoMaximo() != null) {
            EspacioDTO espacio = getEspacioOrThrow(evento.getEspacioId());
            validarCupo(request.getCupoMaximo(), espacio);
            evento.setCupoMaximo(request.getCupoMaximo());
        }
        return toResponse(iEventoRepository.save(evento));
    }

    @Override
    public void delete(Long idEvento) {
        Evento evento = getEventoOrThrow(idEvento);
        evento.setEstatus(0);
        iEventoRepository.save(evento);
        try {
            agendaClient.liberar(idEvento);
        } catch (RuntimeException e) {
            log.warn("No se pudo liberar la agenda del evento {}: {}", idEvento, e.getMessage());
        }
        log.info("Evento {} dado de baja (estatus 0)", idEvento);
    }

    // ---------------------------------------------------------------- Escenarios 3 y 4: riesgo y decision

    @Override
    public EventoResponseDTO marcarEnRiesgo(Long idEvento) {
        Evento evento = getEventoOrThrow(idEvento);
        validarModificable(evento);
        evento.setEstado(EstadoEvento.EN_RIESGO);
        log.warn("Evento {} marcado EN_RIESGO por condiciones meteorologicas", idEvento);
        return toResponse(iEventoRepository.save(evento));
    }

    @Override
    public EventoResponseDTO decidir(Long idEvento, DecisionRequestDTO decision) {
        Evento evento = getEventoOrThrow(idEvento);
        validarModificable(evento);
        log.info("Evento {}: decision del organizador {}", idEvento, decision.getAccion());

        switch (decision.getAccion()) {
            case MANTENER -> evento.setEstado(EstadoEvento.MANTENIDO);
            case CAMBIAR_UBICACION -> cambiarUbicacion(evento, decision);
            case REPROGRAMAR -> reprogramar(evento, decision);
            case CANCELAR -> cancelar(evento);
        }
        Evento guardado = iEventoRepository.save(evento);

        if (decision.getAccion() != AccionOrganizador.MANTENER) {
            notificarInscritos(guardado, decision);
        }
        return toResponse(guardado);
    }

    @Override
    public EventoResponseDTO finalizar(Long idEvento) {
        Evento evento = getEventoOrThrow(idEvento);
        validarModificable(evento);
        evento.setEstado(EstadoEvento.FINALIZADO);
        return toResponse(iEventoRepository.save(evento));
    }

    private void cambiarUbicacion(Evento evento, DecisionRequestDTO decision) {
        if (decision.getNuevoEspacioId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "nuevoEspacioId es obligatorio para CAMBIAR_UBICACION");
        }
        EspacioDTO espacio = getEspacioOrThrow(decision.getNuevoEspacioId());
        validarCupo(evento.getCupoMaximo(), espacio);
        try {
            agendaClient.actualizar(evento.getIdEvento(),
                    AgendaReservaDTO.builder().espacioId(decision.getNuevoEspacioId()).build());
        } catch (RuntimeException e) {
            throw traducirErrorAgenda(e);
        }
        evento.setEspacioId(decision.getNuevoEspacioId());
        evento.setEsAlAireLibre(Boolean.TRUE.equals(espacio.getEsAlAireLibre()));
        evento.setEstado(EstadoEvento.CAMBIO_UBICACION);
    }

    private void reprogramar(Evento evento, DecisionRequestDTO decision) {
        if (decision.getNuevaFecha() == null || decision.getNuevaHoraInicio() == null
                || decision.getNuevaHoraFin() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "nuevaFecha, nuevaHoraInicio y nuevaHoraFin son obligatorias para REPROGRAMAR");
        }
        try {
            agendaClient.actualizar(evento.getIdEvento(), AgendaReservaDTO.builder()
                    .fecha(decision.getNuevaFecha()).horaInicio(decision.getNuevaHoraInicio())
                    .horaFin(decision.getNuevaHoraFin()).build());
        } catch (RuntimeException e) {
            throw traducirErrorAgenda(e);
        }
        evento.setEstado(EstadoEvento.REPROGRAMADO);
    }

    private void cancelar(Evento evento) {
        evento.setEstado(EstadoEvento.CANCELADO);
        try {
            agendaClient.liberar(evento.getIdEvento());
        } catch (RuntimeException e) {
            log.warn("Evento {} cancelado pero no se pudo liberar su agenda: {}", evento.getIdEvento(), e.getMessage());
        }
    }

    /** Notificar es de mejor esfuerzo: el evento ya cambio de estado y no se debe revertir. */
    private void notificarInscritos(Evento evento, DecisionRequestDTO decision) {
        String accion = switch (decision.getAccion()) {
            case CANCELAR -> "cancelado";
            case REPROGRAMAR -> "reprogramado";
            case CAMBIAR_UBICACION -> "cambiado de ubicacion";
            default -> "actualizado";
        };
        String motivo = decision.getMotivo() == null || decision.getMotivo().isBlank() ? "" : " Motivo: " + decision.getMotivo();
        try {
            notificacionClient.notificarInscritos(NotificacionEventoDTO.builder()
                    .eventoId(evento.getIdEvento())
                    .titulo("Evento " + accion + ": " + evento.getTitulo())
                    .mensaje("El evento '" + evento.getTitulo() + "' ha sido " + accion + "." + motivo)
                    .tipo("SISTEMA").build());
        } catch (RuntimeException e) {
            log.warn("No se pudo notificar a los inscritos del evento {}: {}", evento.getIdEvento(), e.getMessage());
        }
    }

    // ---------------------------------------------------------------- validaciones y helpers

    private Evento getEventoOrThrow(Long idEvento) {
        return iEventoRepository.findById(idEvento)
                .filter(e -> e.getEstatus() == 1)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Evento no encontrado: " + idEvento));
    }

    private void validarModificable(Evento evento) {
        if (evento.getEstado() == EstadoEvento.CANCELADO || evento.getEstado() == EstadoEvento.FINALIZADO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El evento " + evento.getIdEvento() + " esta " + evento.getEstado() + " y no se puede modificar");
        }
    }

    private void validarCategoria(Long categoriaId) {
        CategoriaDTO categoria;
        try {
            categoria = categoriaClient.getCategoriaById(categoriaId);
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoria no encontrada: " + categoriaId);
        } catch (FeignException e) {
            log.error("Error consultando Categorias: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio de Categorias no responde");
        }
        if (categoria.getEstatus() != null && categoria.getEstatus() == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoria inactiva: " + categoriaId);
        }
    }

    private EspacioDTO getEspacioOrThrow(Long espacioId) {
        EspacioDTO espacio;
        try {
            espacio = espacioClient.getEspacioById(espacioId);
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Espacio no encontrado: " + espacioId);
        } catch (FeignException e) {
            log.error("Error consultando Espacios: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio de Espacios no responde");
        }
        if (espacio.getEstatus() != null && espacio.getEstatus() == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Espacio inactivo: " + espacioId);
        }
        return espacio;
    }

    private void validarEspacioParaEvento(EspacioDTO espacio, EventoRequestDTO request) {
        validarCupo(request.getCupoMaximo(), espacio);
        if (Boolean.TRUE.equals(request.getEsAlAireLibre()) != Boolean.TRUE.equals(espacio.getEsAlAireLibre())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "esAlAireLibre no coincide con el espacio '" + espacio.getNombre() + "'");
        }
    }

    private void validarCupo(Integer cupoMaximo, EspacioDTO espacio) {
        if (espacio.getCapacidad() != null && cupoMaximo > espacio.getCapacidad()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "cupoMaximo (" + cupoMaximo + ") excede la capacidad del espacio '" + espacio.getNombre()
                            + "' (" + espacio.getCapacidad() + ")");
        }
    }

    /** Conserva el codigo de Agenda (409 traslape, 400 rango, 404) para que el cliente vea la causa real. */
    private ResponseStatusException traducirErrorAgenda(RuntimeException e) {
        if (e instanceof FeignException fe && fe.status() > 0) {
            log.warn("Agenda rechazo la operacion: {}", fe.getMessage());
            return new ResponseStatusException(HttpStatus.valueOf(fe.status()), "Agenda: " + extraerMensaje(fe));
        }
        log.error("Agenda no responde: {}", e.getMessage());
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio de Agenda no responde");
    }

    private String extraerMensaje(FeignException fe) {
        String body = fe.contentUTF8();
        int i = body.indexOf("\"message\":\"");
        if (i < 0) {
            return "error " + fe.status();
        }
        int inicio = i + "\"message\":\"".length();
        int fin = body.indexOf('"', inicio);
        return fin > inicio ? body.substring(inicio, fin) : "error " + fe.status();
    }

    private EventoResponseDTO toResponse(Evento evento) {
        return EventoMapper.mapToEventoResponseDTO(evento, getAgendaOrNull(evento.getIdEvento()));
    }

    /** Degradacion controlada al leer: si Agenda falla, el evento se devuelve con agenda null. */
    private AgendaDTO getAgendaOrNull(Long idEvento) {
        try {
            return agendaClient.getByEvento(idEvento);
        } catch (RuntimeException e) {
            log.warn("No se pudo obtener la agenda del evento {}: {}", idEvento, e.getMessage());
            return null;
        }
    }
}
