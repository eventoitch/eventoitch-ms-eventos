package com.eventoitch.eventos.service.impl;

import com.eventoitch.eventos.client.AgendaClient;
import com.eventoitch.eventos.client.CategoriaClient;
import com.eventoitch.eventos.client.EspacioClient;
import com.eventoitch.eventos.dto.*;
import com.eventoitch.eventos.entity.EstadoEvento;
import com.eventoitch.eventos.entity.Evento;
import com.eventoitch.eventos.mapper.EventoMapper;
import com.eventoitch.eventos.repository.EventoSpecs;
import com.eventoitch.eventos.repository.IEventoRepository;
import com.eventoitch.eventos.service.EventoService;
import com.eventoitch.eventos.service.NotificadorInscritos;
import com.eventoitch.eventos.util.TtlCache;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Primary
@Slf4j
@Service
@RequiredArgsConstructor
public class EventoServiceImpl implements EventoService {

    private final IEventoRepository iEventoRepository;
    private final CategoriaClient categoriaClient;
    private final EspacioClient espacioClient;
    private final AgendaClient agendaClient;

    /** Espacios y categorias casi no cambian: se reutilizan 30 s para no repetir consultas remotas al guardar. */
    private final TtlCache<Long, EspacioDTO> cacheEspacios = new TtlCache<>(30_000);
    private final TtlCache<Long, CategoriaDTO> cacheCategorias = new TtlCache<>(30_000);
    private final NotificadorInscritos notificador;
    private final Clock reloj;

    // ---------------------------------------------------------------- Escenario 1: registro de evento

    @Override
    public EventoResponseDTO save(EventoRequestDTO request) {
        log.info("Registrando evento '{}' con {} programacion(es)", request.getTitulo(),
                request.getProgramaciones().size());
        validarProgramaciones(request.getProgramaciones());
        validarCategoria(request.getCategoriaId());
        request.getProgramaciones().forEach(p ->
                validarEspacioParaEvento(getEspacioOrThrow(p.getEspacioId()), request.getCupoMaximo(),
                        request.getEsAlAireLibre()));

        List<Evento> mismos = iEventoRepository.findByTituloIgnoreCaseAndOrganizadorIdAndCiclo(
                request.getTitulo(), request.getOrganizadorId(), request.getCiclo());
        mismos.stream().filter(e -> e.getEstatus() == 1).findFirst().ifPresent(activo -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya existe el evento '" + request.getTitulo() + "' de este organizador en el ciclo "
                            + request.getCiclo() + " (id " + activo.getIdEvento()
                            + "). Para otra fecha o lugar usa POST api/evento/{id}/programacion");
        });
        Optional<Evento> existente = mismos.stream().findFirst();
        Evento evento = existente.orElseGet(Evento::new);
        if (existente.isPresent()) {
            log.info("Reactivando evento inactivo {}", evento.getIdEvento());
        }
        EventoMapper.applyRequest(evento, request);
        evento = iEventoRepository.save(evento);

        // Agenda valida el traslape; si alguna falla, se liberan las ya reservadas y el evento queda inactivo (compensacion).
        List<AgendaDTO> reservadas = new ArrayList<>();
        try {
            for (ProgramacionDTO p : request.getProgramaciones()) {
                reservadas.add(reservarEnAgenda(evento, p));
            }
        } catch (RuntimeException e) {
            reservadas.forEach(a -> liberarSilencioso(a.getIdAgenda()));
            evento.setEstatus(0);
            iEventoRepository.save(evento);
            throw traducirErrorAgenda(e);
        }
        return EventoMapper.mapToEventoResponseDTO(evento, reservadas);
    }

    @Override
    public EventoResponseDTO agregarProgramacion(Long idEvento, ProgramacionDTO programacion) {
        Evento evento = getEventoOrThrow(idEvento);
        validarModificable(evento);
        validarProgramaciones(List.of(programacion));
        validarEspacioParaEvento(getEspacioOrThrow(programacion.getEspacioId()), evento.getCupoMaximo(),
                evento.getEsAlAireLibre());
        try {
            reservarEnAgenda(evento, programacion);
        } catch (RuntimeException e) {
            throw traducirErrorAgenda(e);
        }
        return toResponse(evento);
    }

    private AgendaDTO reservarEnAgenda(Evento evento, ProgramacionDTO p) {
        return agendaClient.reservar(AgendaReservaDTO.builder()
                .eventoId(evento.getIdEvento()).tituloEvento(evento.getTitulo()).espacioId(p.getEspacioId())
                .fechaInicio(p.getFechaInicio()).fechaFin(p.getFechaFin())
                .horaInicio(p.getHoraInicio()).horaFin(p.getHoraFin()).build());
    }

    // ---------------------------------------------------------------- consultas

    @Override
    public EventoResponseDTO getById(Long idEvento) {
        return toResponse(getEventoOrThrow(idEvento));
    }

    @Override
    public List<EventoResponseDTO> buscar(EventoFiltroDTO filtro) {
        Set<Long> idsPorLugar = null;
        boolean hayLugar = filtro.getLugar() != null && !filtro.getLugar().isBlank();
        if (hayLugar || filtro.getEspacioId() != null) {
            // El lugar vive en Agenda: se le pregunta que eventos tiene ahi.
            try {
                idsPorLugar = agendaClient.buscar(hayLugar ? filtro.getLugar().trim() : null, filtro.getEspacioId())
                        .stream().map(AgendaDTO::getEventoId).collect(Collectors.toSet());
            } catch (RuntimeException e) {
                throw traducirErrorAgenda(e);
            }
            if (idsPorLugar.isEmpty()) {
                return List.of();
            }
        }
        return toResponses(iEventoRepository
                .findAll(EventoSpecs.desde(filtro, idsPorLugar), Sort.by("idEvento")));
    }

    // ---------------------------------------------------------------- actualizacion y baja

    @Override
    public void validarPropietario(Long idEvento, Long usuarioId) {
        if (!usuarioId.equals(getEventoOrThrow(idEvento).getOrganizadorId())) {
            throw new AccessDeniedException("El evento " + idEvento + " es de otro organizador");
        }
    }

    @Override
    public EventoResponseDTO update(Long idEvento, EventoUpdateDTO request) {
        Evento evento = getEventoOrThrow(idEvento);
        validarModificable(evento);
        if (request.getCategoriaId() != null) {
            validarCategoria(request.getCategoriaId());
            evento.setCategoriaId(request.getCategoriaId());
        }
        boolean cambioTitulo = false;
        if (request.getTitulo() != null && !request.getTitulo().isBlank()) {
            cambioTitulo = !request.getTitulo().equals(evento.getTitulo());
            evento.setTitulo(request.getTitulo());
        }
        if (request.getDescripcion() != null) {
            evento.setDescripcion(request.getDescripcion());
        }
        if (request.getCiclo() != null) {
            evento.setCiclo(request.getCiclo());
        }
        if (cambioTitulo || request.getCiclo() != null) {
            validarEdicionUnica(evento);
        }
        if (request.getPorcentajeAsistenciaMinimo() != null) {
            evento.setPorcentajeAsistenciaMinimo(request.getPorcentajeAsistenciaMinimo());
        }
        if (request.getCupoMaximo() != null) {
            // El cupo debe caber en todos los espacios donde se programo el evento.
            getAgendasOrThrow(idEvento).stream().map(AgendaDTO::getEspacioId).distinct()
                    .forEach(id -> validarCupo(request.getCupoMaximo(), getEspacioOrThrow(id)));
            evento.setCupoMaximo(request.getCupoMaximo());
        }
        Evento guardado = iEventoRepository.save(evento);
        if (cambioTitulo) {
            try {
                agendaClient.actualizarTitulo(idEvento, new TituloEventoDTO(guardado.getTitulo()));
            } catch (RuntimeException e) {
                log.warn("No se pudo actualizar el titulo en la agenda del evento {}: {}", idEvento, e.getMessage());
            }
        }
        return toResponse(guardado);
    }

    @Override
    public void delete(Long idEvento) {
        Evento evento = getEventoOrThrow(idEvento);
        evento.setEstatus(0);
        iEventoRepository.save(evento);
        try {
            agendaClient.liberarPorEvento(idEvento);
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
            case CANCELAR -> cancelar(evento, decision);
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
        validarTerminado(evento);
        evento.setEstado(EstadoEvento.FINALIZADO);
        return toResponse(iEventoRepository.save(evento));
    }

    private void cambiarUbicacion(Evento evento, DecisionRequestDTO decision) {
        if (decision.getNuevoEspacioId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "nuevoEspacioId es obligatorio para CAMBIAR_UBICACION");
        }
        EspacioDTO espacio = getEspacioOrThrow(decision.getNuevoEspacioId());
        validarCupo(evento.getCupoMaximo(), espacio);
        List<AgendaDTO> agendas = getAgendasOrThrow(evento.getIdEvento());
        AgendaDTO agenda = resolverAgenda(evento, agendas, decision.getAgendaId());
        try {
            agendaClient.actualizar(agenda.getIdAgenda(),
                    AgendaReservaDTO.builder().espacioId(decision.getNuevoEspacioId()).build());
        } catch (RuntimeException e) {
            throw traducirErrorAgenda(e);
        }
        // Con varias programaciones el tipo de lugar del evento ya no depende de una sola.
        if (agendas.size() == 1) {
            evento.setEsAlAireLibre(Boolean.TRUE.equals(espacio.getEsAlAireLibre()));
        }
        evento.setEstado(EstadoEvento.CAMBIO_UBICACION);
    }

    private void reprogramar(Evento evento, DecisionRequestDTO decision) {
        if (decision.getNuevaFechaInicio() == null || decision.getNuevaHoraInicio() == null
                || decision.getNuevaHoraFin() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "nuevaFechaInicio, nuevaHoraInicio y nuevaHoraFin son obligatorias para REPROGRAMAR");
        }
        validarProgramaciones(List.of(ProgramacionDTO.builder()
                .fechaInicio(decision.getNuevaFechaInicio()).fechaFin(decision.getNuevaFechaFin())
                .horaInicio(decision.getNuevaHoraInicio()).horaFin(decision.getNuevaHoraFin()).build()));
        AgendaDTO agenda = resolverAgenda(evento, getAgendasOrThrow(evento.getIdEvento()), decision.getAgendaId());
        try {
            agendaClient.actualizar(agenda.getIdAgenda(), AgendaReservaDTO.builder()
                    .fechaInicio(decision.getNuevaFechaInicio()).fechaFin(decision.getNuevaFechaFin())
                    .horaInicio(decision.getNuevaHoraInicio()).horaFin(decision.getNuevaHoraFin()).build());
        } catch (RuntimeException e) {
            throw traducirErrorAgenda(e);
        }
        evento.setEstado(EstadoEvento.REPROGRAMADO);
    }

    /** Sin agendaId se cancela el evento completo; con agendaId solo esa programacion. */
    private void cancelar(Evento evento, DecisionRequestDTO decision) {
        if (decision.getAgendaId() == null) {
            evento.setEstado(EstadoEvento.CANCELADO);
            try {
                agendaClient.liberarPorEvento(evento.getIdEvento());
            } catch (RuntimeException e) {
                log.warn("Evento {} cancelado pero no se pudo liberar su agenda: {}", evento.getIdEvento(), e.getMessage());
            }
            return;
        }
        List<AgendaDTO> agendas = getAgendasOrThrow(evento.getIdEvento());
        AgendaDTO agenda = resolverAgenda(evento, agendas, decision.getAgendaId());
        try {
            agendaClient.liberar(agenda.getIdAgenda());
        } catch (RuntimeException e) {
            throw traducirErrorAgenda(e);
        }
        if (agendas.size() == 1) {
            evento.setEstado(EstadoEvento.CANCELADO);
        }
    }

    /** La programacion indicada, o la unica que tiene el evento si no se indico ninguna. */
    private AgendaDTO resolverAgenda(Evento evento, List<AgendaDTO> agendas, Long agendaId) {
        if (agendaId != null) {
            return agendas.stream().filter(a -> agendaId.equals(a.getIdAgenda())).findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "La agenda " + agendaId + " no pertenece al evento " + evento.getIdEvento()));
        }
        if (agendas.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "El evento " + evento.getIdEvento() + " no tiene agenda");
        }
        if (agendas.size() > 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El evento " + evento.getIdEvento() + " tiene " + agendas.size()
                            + " programaciones: indica agendaId");
        }
        return agendas.get(0);
    }

    /** Notificar es de mejor esfuerzo: el evento ya cambio de estado y no se debe revertir. */
    private void notificarInscritos(Evento evento, DecisionRequestDTO decision) {
        // Cancelar una sola programacion de varias no cancela el evento.
        boolean soloUnaProgramacion = decision.getAccion() == AccionOrganizador.CANCELAR
                && evento.getEstado() != EstadoEvento.CANCELADO;
        String accion = soloUnaProgramacion ? "modificado (se cancelo una de sus fechas)" : switch (decision.getAccion()) {
            case CANCELAR -> "cancelado";
            case REPROGRAMAR -> "reprogramado";
            case CAMBIAR_UBICACION -> "cambiado de ubicacion";
            default -> "actualizado";
        };
        String motivo = decision.getMotivo() == null || decision.getMotivo().isBlank() ? "" : " Motivo: " + decision.getMotivo();
        notificador.avisar(evento.getIdEvento(), "Evento " + accion + ": " + evento.getTitulo(),
                "El evento '" + evento.getTitulo() + "' ha sido " + accion + "." + motivo);
    }

    // ---------------------------------------------------------------- validaciones y helpers

    private Evento getEventoOrThrow(Long idEvento) {
        return iEventoRepository.findById(idEvento)
                .filter(e -> e.getEstatus() == 1)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Evento no encontrado: " + idEvento));
    }

    /** No puede haber dos eventos activos con el mismo titulo, organizador y ciclo. */
    private void validarEdicionUnica(Evento evento) {
        if (evento.getCiclo() == null) {
            return;
        }
        boolean repetido = iEventoRepository.findByTituloIgnoreCaseAndOrganizadorIdAndCiclo(
                        evento.getTitulo(), evento.getOrganizadorId(), evento.getCiclo()).stream()
                .anyMatch(e -> e.getEstatus() == 1 && !e.getIdEvento().equals(evento.getIdEvento()));
        if (repetido) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya existe otro evento '" + evento.getTitulo() + "' de este organizador en el ciclo " + evento.getCiclo());
        }
    }

    private void validarModificable(Evento evento) {
        if (evento.getEstado() == EstadoEvento.CANCELADO || evento.getEstado() == EstadoEvento.FINALIZADO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El evento " + evento.getIdEvento() + " esta " + evento.getEstado() + " y no se puede modificar");
        }
    }

    /** Solo se finaliza cuando ya terminaron todas las programaciones: asi no queda un espacio apartado a futuro. */
    private void validarTerminado(Evento evento) {
        List<AgendaDTO> agendas = getAgendasOrThrow(evento.getIdEvento());
        if (agendas.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El evento " + evento.getIdEvento() + " no tiene programaciones: no se puede finalizar");
        }
        LocalDateTime ahora = LocalDateTime.now(reloj);
        boolean pendiente = agendas.stream().anyMatch(a -> ahora.isBefore(
                (a.getFechaFin() != null ? a.getFechaFin() : a.getFechaInicio()).atTime(a.getHoraFin())));
        if (pendiente) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El evento " + evento.getIdEvento() + " aun no termina: no se puede finalizar");
        }
    }

    /** Reglas de fechas y horas de cada programacion: no fechas pasadas, fin despues de inicio. */
    private void validarProgramaciones(List<ProgramacionDTO> programaciones) {
        LocalDate hoy = LocalDate.now(reloj);
        for (ProgramacionDTO p : programaciones) {
            if (p.getFechaInicio().isBefore(hoy)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La fecha de inicio no puede ser pasada: " + p.getFechaInicio());
            }
            LocalDate fin = p.getFechaFin() != null ? p.getFechaFin() : p.getFechaInicio();
            if (fin.isBefore(p.getFechaInicio())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "fechaFin (" + fin + ") no puede ser antes de fechaInicio (" + p.getFechaInicio() + ")");
            }
            if (!p.getHoraFin().isAfter(p.getHoraInicio())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "horaFin (" + p.getHoraFin() + ") debe ser despues de horaInicio (" + p.getHoraInicio() + ")");
            }
        }
    }

    private void validarCategoria(Long categoriaId) {
        CategoriaDTO categoria;
        try {
            categoria = cacheCategorias.get(categoriaId, () -> categoriaClient.getCategoriaById(categoriaId));
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoria no encontrada: " + categoriaId);
        } catch (RuntimeException e) {
            log.error("Error consultando el servicio de Categorias: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio de Categorias no responde");
        }
        if (categoria.getEstatus() != null && categoria.getEstatus() == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoria inactiva: " + categoriaId);
        }
    }

    private EspacioDTO getEspacioOrThrow(Long espacioId) {
        EspacioDTO espacio;
        try {
            espacio = cacheEspacios.get(espacioId, () -> espacioClient.getEspacioById(espacioId));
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

    private void validarEspacioParaEvento(EspacioDTO espacio, Integer cupoMaximo, Boolean esAlAireLibre) {
        validarCupo(cupoMaximo, espacio);
        if (Boolean.TRUE.equals(esAlAireLibre) != Boolean.TRUE.equals(espacio.getEsAlAireLibre())) {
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
        int i = body.indexOf("\"mensaje\":\"");
        if (i < 0) {
            return "error " + fe.status();
        }
        int inicio = i + "\"mensaje\":\"".length();
        int fin = body.indexOf('"', inicio);
        return fin > inicio ? body.substring(inicio, fin) : "error " + fe.status();
    }

    private EventoResponseDTO toResponse(Evento evento) {
        return EventoMapper.mapToEventoResponseDTO(evento, getAgendasOrNull(evento.getIdEvento()));
    }

    /**
     * Arma varias respuestas con UNA sola llamada a Agenda (antes era una llamada por evento, y cada una
     * cruzaba internet hasta TiDB). Con un solo evento se usa la consulta por evento.
     */
    private List<EventoResponseDTO> toResponses(List<Evento> eventos) {
        if (eventos.size() <= 1) {
            return eventos.stream().map(this::toResponse).toList();
        }
        Map<Long, List<AgendaDTO>> porEvento;
        try {
            porEvento = agendaClient.getAll().stream()
                    .sorted(Comparator.comparing(AgendaDTO::getFechaInicio, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(AgendaDTO::getHoraInicio, Comparator.nullsLast(Comparator.naturalOrder())))
                    .collect(Collectors.groupingBy(AgendaDTO::getEventoId));
        } catch (RuntimeException e) {
            log.warn("No se pudieron obtener las agendas: {}", e.getMessage());
            return eventos.stream().map(ev -> EventoMapper.mapToEventoResponseDTO(ev, null)).toList();
        }
        return eventos.stream()
                .map(ev -> EventoMapper.mapToEventoResponseDTO(ev, porEvento.getOrDefault(ev.getIdEvento(), List.of())))
                .toList();
    }

    /** Degradacion controlada al leer: si Agenda falla, el evento se devuelve con agendas null. */
    private List<AgendaDTO> getAgendasOrNull(Long idEvento) {
        try {
            return agendaClient.getByEvento(idEvento);
        } catch (RuntimeException e) {
            log.warn("No se pudo obtener la agenda del evento {}: {}", idEvento, e.getMessage());
            return null;
        }
    }

    /** Al escribir se falla fuerte: sin la agenda no se puede decidir ni validar. */
    private List<AgendaDTO> getAgendasOrThrow(Long idEvento) {
        try {
            return agendaClient.getByEvento(idEvento);
        } catch (RuntimeException e) {
            throw traducirErrorAgenda(e);
        }
    }

    private void liberarSilencioso(Long idAgenda) {
        try {
            agendaClient.liberar(idAgenda);
        } catch (RuntimeException e) {
            log.warn("No se pudo liberar la agenda {} al compensar: {}", idAgenda, e.getMessage());
        }
    }
}
