package com.eventoitch.eventos;

import com.eventoitch.eventos.client.AgendaClient;

import com.eventoitch.eventos.client.EspacioClient;
import com.eventoitch.eventos.service.NotificadorInscritos;
import com.eventoitch.eventos.dto.*;
import com.eventoitch.eventos.entity.EstadoEvento;
import com.eventoitch.eventos.entity.Evento;
import com.eventoitch.eventos.client.CategoriaClient;
import com.eventoitch.eventos.repository.IEventoRepository;
import com.eventoitch.eventos.service.impl.EventoServiceImpl;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventoServiceImplTest {

    @Mock
    private IEventoRepository repository;
    @Mock
    private CategoriaClient categoriaClient;
    @Mock
    private EspacioClient espacioClient;
    @Mock
    private AgendaClient agendaClient;
    @Mock
    private NotificadorInscritos notificador;

    /** 18:30 en el plantel: en UTC ya es el dia siguiente. */
    private static final LocalDate HOY = LocalDate.of(2026, 11, 29);
    private static final Clock RELOJ = Clock.fixed(
            HOY.atTime(18, 30).atZone(ZoneId.of("America/Mexico_City")).toInstant(), ZoneId.of("America/Mexico_City"));

    private EventoServiceImpl service;
    private EventoRequestDTO request;

    @BeforeEach
    void setUp() {
        service = new EventoServiceImpl(repository, categoriaClient, espacioClient, agendaClient, notificador, RELOJ);
        request = EventoRequestDTO.builder().titulo("Torneo de futbol").ciclo("2027-1").categoriaId(1L)
                .organizadorId(7L).cupoMaximo(100).esAlAireLibre(true)
                .programaciones(List.of(programacion(HOY.plusDays(10)))).build();
    }

    private ProgramacionDTO programacion(LocalDate fecha) {
        return ProgramacionDTO.builder().espacioId(10L).fechaInicio(fecha)
                .horaInicio(LocalTime.of(10, 0)).horaFin(LocalTime.of(12, 0)).build();
    }

    private AgendaDTO agenda(Long idAgenda) {
        return AgendaDTO.builder().idAgenda(idAgenda).eventoId(1L).espacioId(10L).build();
    }

    private void categoriaYEspacioValidos() {
        when(categoriaClient.getCategoriaById(1L)).thenReturn(new CategoriaDTO(1L, "Deportivo", 1));
        when(espacioClient.getEspacioById(10L)).thenReturn(new EspacioDTO(10L, "Cancha", 200, true, "DISPONIBLE", 1));
    }

    private Evento eventoGuardado(EstadoEvento estado) {
        Evento e = new Evento();
        e.setIdEvento(1L);
        e.setTitulo("Torneo de futbol");
        e.setCupoMaximo(100);
        e.setEsAlAireLibre(true);
        e.setEstado(estado);
        e.setEstatus(1);
        return e;
    }

    @Test
    void saveReservaAgendaYDejaEventoProgramado() {
        categoriaYEspacioValidos();
        when(repository.findByTituloIgnoreCaseAndOrganizadorIdAndCiclo(any(), any(), any())).thenReturn(List.of());
        when(repository.save(any(Evento.class))).thenAnswer(i -> {
            Evento e = i.getArgument(0);
            e.setIdEvento(1L);
            return e;
        });
        when(agendaClient.reservar(any())).thenReturn(agenda(5L));

        var response = service.save(request);

        assertEquals(EstadoEvento.PROGRAMADO, response.getEstado());
        assertEquals(1, response.getAgendas().size());
    }

    @Test
    void saveConVariasProgramacionesReservaUnaAgendaPorCada() {
        request.setProgramaciones(List.of(programacion(HOY.plusDays(10)), programacion(HOY.plusMonths(6))));
        categoriaYEspacioValidos();
        when(repository.findByTituloIgnoreCaseAndOrganizadorIdAndCiclo(any(), any(), any())).thenReturn(List.of());
        when(repository.save(any(Evento.class))).thenAnswer(i -> {
            Evento e = i.getArgument(0);
            e.setIdEvento(1L);
            return e;
        });
        when(agendaClient.reservar(any())).thenReturn(agenda(5L), agenda(6L));

        var response = service.save(request);

        assertEquals(2, response.getAgendas().size());
        verify(agendaClient, times(2)).reservar(any());
    }

    @Test
    void saveSiFallaLaSegundaProgramacionLiberaLaPrimeraYDeshaceElEvento() {
        request.setProgramaciones(List.of(programacion(HOY.plusDays(10)), programacion(HOY.plusMonths(6))));
        categoriaYEspacioValidos();
        when(repository.findByTituloIgnoreCaseAndOrganizadorIdAndCiclo(any(), any(), any())).thenReturn(List.of());
        when(repository.save(any(Evento.class))).thenAnswer(i -> {
            Evento e = i.getArgument(0);
            e.setIdEvento(1L);
            return e;
        });
        FeignException conflicto = mock(FeignException.class);
        when(conflicto.status()).thenReturn(409);
        when(conflicto.contentUTF8()).thenReturn("{\"mensaje\":\"Espacio ocupado\"}");
        when(agendaClient.reservar(any())).thenReturn(agenda(5L)).thenThrow(conflicto);

        var ex = assertThrows(ResponseStatusException.class, () -> service.save(request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(agendaClient).liberar(5L);
    }

    @Test
    void agregarProgramacionReservaOtraAgendaParaElMismoEvento() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.PROGRAMADO)));
        when(espacioClient.getEspacioById(10L)).thenReturn(new EspacioDTO(10L, "Cancha", 200, true, "DISPONIBLE", 1));
        when(agendaClient.reservar(any())).thenReturn(agenda(6L));
        when(agendaClient.getByEvento(1L)).thenReturn(List.of(agenda(5L), agenda(6L)));

        var response = service.agregarProgramacion(1L, programacion(HOY.plusMonths(6)));

        assertEquals(2, response.getAgendas().size());
        verify(agendaClient).reservar(argThat(r -> r.getEventoId() == 1L && "Torneo de futbol".equals(r.getTituloEvento())));
    }

    @Test
    void buscarPorLugarSoloDevuelveEventosUbicadosAhi() {
        when(agendaClient.buscar("cancha", null)).thenReturn(List.of(agenda(5L)));
        when(repository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(eventoGuardado(EstadoEvento.PROGRAMADO)));
        when(agendaClient.getByEvento(1L)).thenReturn(List.of(agenda(5L)));

        var resultado = service.buscar(EventoFiltroDTO.builder().lugar("cancha").build());

        assertEquals(1, resultado.size());
    }

    @Test
    void buscarPorLugarSinCoincidenciasNoConsultaEventos() {
        when(agendaClient.buscar("nada", null)).thenReturn(List.of());

        var resultado = service.buscar(EventoFiltroDTO.builder().lugar("nada").build());

        assertTrue(resultado.isEmpty());
        verify(repository, never()).findAll(any(Specification.class), any(Sort.class));
    }

    @Test
    void buscarPorLugarConAgendaCaidaResponde503() {
        when(agendaClient.buscar(any(), any())).thenThrow(new RuntimeException("sin conexion"));

        var ex = assertThrows(ResponseStatusException.class,
                () -> service.buscar(EventoFiltroDTO.builder().lugar("cancha").build()));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }

    @Test
    void cambiarElTituloActualizaLaCopiaEnAgenda() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.PROGRAMADO)));
        when(repository.save(any(Evento.class))).thenAnswer(i -> i.getArgument(0));

        service.update(1L, EventoUpdateDTO.builder().titulo("Torneo relampago").build());

        verify(agendaClient).actualizarTitulo(eq(1L), argThat(t -> "Torneo relampago".equals(t.getTitulo())));
    }

    @Test
    void saveConCupoMayorALaCapacidadResponde400() {
        when(categoriaClient.getCategoriaById(1L)).thenReturn(new CategoriaDTO(1L, "Deportivo", 1));
        when(espacioClient.getEspacioById(10L)).thenReturn(new EspacioDTO(10L, "Cancha", 50, true, "DISPONIBLE", 1));

        var ex = assertThrows(ResponseStatusException.class, () -> service.save(request));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(agendaClient, never()).reservar(any());
    }

    @Test
    void saveConTraslapeEnAgendaDejaEventoInactivoYResponde409() {
        categoriaYEspacioValidos();
        when(repository.findByTituloIgnoreCaseAndOrganizadorIdAndCiclo(any(), any(), any())).thenReturn(List.of());
        when(repository.save(any(Evento.class))).thenAnswer(i -> {
            Evento e = i.getArgument(0);
            e.setIdEvento(1L);
            return e;
        });
        FeignException conflicto = mock(FeignException.class);
        when(conflicto.status()).thenReturn(409);
        when(conflicto.contentUTF8()).thenReturn("{\"mensaje\":\"Espacio ocupado\"}");
        when(agendaClient.reservar(any())).thenThrow(conflicto);

        var ex = assertThrows(ResponseStatusException.class, () -> service.save(request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(repository, times(2)).save(argThat(e -> true));
    }

    @Test
    void saveDeEventoActivoDuplicadoResponde409() {
        categoriaYEspacioValidos();
        when(repository.findByTituloIgnoreCaseAndOrganizadorIdAndCiclo(any(), any(), any()))
                .thenReturn(List.of(eventoGuardado(EstadoEvento.PROGRAMADO)));

        var ex = assertThrows(ResponseStatusException.class, () -> service.save(request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void cancelarLiberaAgendaYNotificaInscritos() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.EN_RIESGO)));
        when(repository.save(any(Evento.class))).thenAnswer(i -> i.getArgument(0));

        var response = service.decidir(1L, DecisionRequestDTO.builder()
                .accion(AccionOrganizador.CANCELAR).motivo("Lluvia").build());

        assertEquals(EstadoEvento.CANCELADO, response.getEstado());
        verify(agendaClient).liberarPorEvento(1L);
        verify(notificador).avisar(eq(1L), any(), any());
    }

    @Test
    void cancelarUnaProgramacionDejaVivoElEventoSiHayMas() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.EN_RIESGO)));
        when(repository.save(any(Evento.class))).thenAnswer(i -> i.getArgument(0));
        when(agendaClient.getByEvento(1L)).thenReturn(List.of(agenda(5L), agenda(6L)));

        var response = service.decidir(1L, DecisionRequestDTO.builder()
                .accion(AccionOrganizador.CANCELAR).agendaId(5L).build());

        assertEquals(EstadoEvento.EN_RIESGO, response.getEstado());
        verify(agendaClient).liberar(5L);
        verify(agendaClient, never()).liberarPorEvento(any());
    }

    @Test
    void cancelarLaUnicaProgramacionCancelaElEvento() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.EN_RIESGO)));
        when(repository.save(any(Evento.class))).thenAnswer(i -> i.getArgument(0));
        when(agendaClient.getByEvento(1L)).thenReturn(List.of(agenda(5L)));

        var response = service.decidir(1L, DecisionRequestDTO.builder()
                .accion(AccionOrganizador.CANCELAR).agendaId(5L).build());

        assertEquals(EstadoEvento.CANCELADO, response.getEstado());
    }

    @Test
    void reprogramarConVariasProgramacionesSinAgendaIdResponde400() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.EN_RIESGO)));
        when(agendaClient.getByEvento(1L)).thenReturn(List.of(agenda(5L), agenda(6L)));

        var ex = assertThrows(ResponseStatusException.class, () -> service.decidir(1L, DecisionRequestDTO.builder()
                .accion(AccionOrganizador.REPROGRAMAR).nuevaFechaInicio(HOY.plusDays(30))
                .nuevaHoraInicio(LocalTime.of(9, 0)).nuevaHoraFin(LocalTime.of(11, 0)).build()));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(agendaClient, never()).actualizar(any(), any());
    }

    @Test
    void reprogramarUnaProgramacionLaActualizaPorSuId() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.EN_RIESGO)));
        when(repository.save(any(Evento.class))).thenAnswer(i -> i.getArgument(0));
        when(agendaClient.getByEvento(1L)).thenReturn(List.of(agenda(5L), agenda(6L)));

        var response = service.decidir(1L, DecisionRequestDTO.builder().accion(AccionOrganizador.REPROGRAMAR)
                .agendaId(6L).nuevaFechaInicio(HOY.plusDays(30))
                .nuevaHoraInicio(LocalTime.of(9, 0)).nuevaHoraFin(LocalTime.of(11, 0)).build());

        assertEquals(EstadoEvento.REPROGRAMADO, response.getEstado());
        verify(agendaClient).actualizar(eq(6L), any());
    }

    @Test
    void agendaDeOtroEventoResponde404() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.EN_RIESGO)));
        when(agendaClient.getByEvento(1L)).thenReturn(List.of(agenda(5L)));

        var ex = assertThrows(ResponseStatusException.class, () -> service.decidir(1L, DecisionRequestDTO.builder()
                .accion(AccionOrganizador.CANCELAR).agendaId(99L).build()));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void mantenerNoNotifica() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.EN_RIESGO)));
        when(repository.save(any(Evento.class))).thenAnswer(i -> i.getArgument(0));

        var response = service.decidir(1L, DecisionRequestDTO.builder().accion(AccionOrganizador.MANTENER).build());

        assertEquals(EstadoEvento.MANTENIDO, response.getEstado());
        verifyNoInteractions(notificador);
    }

    @Test
    void reprogramarSinFechaResponde400() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.EN_RIESGO)));

        var ex = assertThrows(ResponseStatusException.class,
                () -> service.decidir(1L, DecisionRequestDTO.builder().accion(AccionOrganizador.REPROGRAMAR).build()));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void eventoCanceladoNoSePuedeModificar() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.CANCELADO)));

        var ex = assertThrows(ResponseStatusException.class, () -> service.marcarEnRiesgo(1L));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void porLaTardeLaFechaDeHoyNoCuentaComoPasada() {
        categoriaYEspacioValidos();
        when(repository.findByTituloIgnoreCaseAndOrganizadorIdAndCiclo(any(), any(), any())).thenReturn(List.of());
        when(repository.save(any(Evento.class))).thenAnswer(i -> i.getArgument(0));
        when(agendaClient.reservar(any())).thenReturn(agenda(5L));
        request.setProgramaciones(List.of(programacion(HOY)));

        assertDoesNotThrow(() -> service.save(request));
    }

    @Test
    void fechaDeAyerResponde400() {
        request.setProgramaciones(List.of(programacion(HOY.minusDays(1))));

        var ex = assertThrows(ResponseStatusException.class, () -> service.save(request));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(repository, agendaClient);
    }

    private AgendaDTO agendaEn(LocalDate fecha, int horaFin) {
        return AgendaDTO.builder().idAgenda(5L).eventoId(1L).espacioId(10L).fechaInicio(fecha).fechaFin(fecha)
                .horaInicio(LocalTime.of(10, 0)).horaFin(LocalTime.of(horaFin, 0)).build();
    }

    @Test
    void agregarProgramacionEnFechaPasadaResponde400() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.PROGRAMADO)));

        var ex = assertThrows(ResponseStatusException.class,
                () -> service.agregarProgramacion(1L, programacion(HOY.minusDays(1))));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(agendaClient, never()).reservar(any());
    }

    @Test
    void reprogramarAUnaFechaPasadaResponde400() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.EN_RIESGO)));

        var ex = assertThrows(ResponseStatusException.class, () -> service.decidir(1L, DecisionRequestDTO.builder()
                .accion(AccionOrganizador.REPROGRAMAR).nuevaFechaInicio(HOY.minusDays(1))
                .nuevaHoraInicio(LocalTime.of(9, 0)).nuevaHoraFin(LocalTime.of(11, 0)).build()));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(agendaClient, never()).actualizar(any(), any());
    }

    @Test
    void finalizarAntesDeQueTermineResponde409() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.PROGRAMADO)));
        when(agendaClient.getByEvento(1L)).thenReturn(List.of(agendaEn(HOY, 19)));   // son las 18:30

        var ex = assertThrows(ResponseStatusException.class, () -> service.finalizar(1L));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void finalizarUnEventoTerminadoFunciona() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.PROGRAMADO)));
        when(repository.save(any(Evento.class))).thenAnswer(i -> i.getArgument(0));
        when(agendaClient.getByEvento(1L)).thenReturn(List.of(agendaEn(HOY, 18)));

        assertEquals(EstadoEvento.FINALIZADO, service.finalizar(1L).getEstado());
    }

    @Test
    void soloElOrganizadorDelEventoPasaLaValidacionDePropietario() {
        Evento evento = eventoGuardado(EstadoEvento.PROGRAMADO);
        evento.setOrganizadorId(7L);
        when(repository.findById(1L)).thenReturn(Optional.of(evento));

        assertDoesNotThrow(() -> service.validarPropietario(1L, 7L));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.validarPropietario(1L, 8L));
    }
}
