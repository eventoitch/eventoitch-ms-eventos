package com.eventoitch.eventos;

import com.eventoitch.eventos.client.AgendaClient;
import com.eventoitch.eventos.client.CategoriaClient;
import com.eventoitch.eventos.client.EspacioClient;
import com.eventoitch.eventos.client.NotificacionClient;
import com.eventoitch.eventos.dto.*;
import com.eventoitch.eventos.entity.EstadoEvento;
import com.eventoitch.eventos.entity.Evento;
import com.eventoitch.eventos.repository.IEventoRepository;
import com.eventoitch.eventos.service.impl.EventoServiceImpl;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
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
    private NotificacionClient notificacionClient;

    private EventoServiceImpl service;
    private EventoRequestDTO request;

    @BeforeEach
    void setUp() {
        service = new EventoServiceImpl(repository, categoriaClient, espacioClient, agendaClient, notificacionClient);
        request = EventoRequestDTO.builder().titulo("Torneo de futbol").categoriaId(1L).espacioId(10L)
                .organizadorId(7L).cupoMaximo(100).esAlAireLibre(true).fecha(LocalDate.of(2026, 11, 5))
                .horaInicio(LocalTime.of(10, 0)).horaFin(LocalTime.of(12, 0)).build();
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
        when(repository.findByTituloIgnoreCaseAndEspacioIdAndOrganizadorId(any(), any(), any())).thenReturn(Optional.empty());
        when(repository.save(any(Evento.class))).thenAnswer(i -> {
            Evento e = i.getArgument(0);
            e.setIdEvento(1L);
            return e;
        });
        when(agendaClient.reservar(any())).thenReturn(AgendaDTO.builder().eventoId(1L).espacioId(10L).build());

        var response = service.save(request);

        assertEquals(EstadoEvento.PROGRAMADO, response.getEstado());
        assertNotNull(response.getAgenda());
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
        when(repository.findByTituloIgnoreCaseAndEspacioIdAndOrganizadorId(any(), any(), any())).thenReturn(Optional.empty());
        when(repository.save(any(Evento.class))).thenAnswer(i -> {
            Evento e = i.getArgument(0);
            e.setIdEvento(1L);
            return e;
        });
        FeignException conflicto = mock(FeignException.class);
        when(conflicto.status()).thenReturn(409);
        when(conflicto.contentUTF8()).thenReturn("{\"message\":\"Espacio ocupado\"}");
        when(agendaClient.reservar(any())).thenThrow(conflicto);

        var ex = assertThrows(ResponseStatusException.class, () -> service.save(request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(repository, times(2)).save(argThat(e -> true));
    }

    @Test
    void saveDeEventoActivoDuplicadoResponde409() {
        categoriaYEspacioValidos();
        when(repository.findByTituloIgnoreCaseAndEspacioIdAndOrganizadorId(any(), any(), any()))
                .thenReturn(Optional.of(eventoGuardado(EstadoEvento.PROGRAMADO)));

        var ex = assertThrows(ResponseStatusException.class, () -> service.save(request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void cancelarLiberaAgendaYNotificaInscritos() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.EN_RIESGO)));
        when(repository.save(any(Evento.class))).thenAnswer(i -> i.getArgument(0));
        when(agendaClient.getByEvento(1L)).thenReturn(null);

        var response = service.decidir(1L, DecisionRequestDTO.builder()
                .accion(AccionOrganizador.CANCELAR).motivo("Lluvia").build());

        assertEquals(EstadoEvento.CANCELADO, response.getEstado());
        verify(agendaClient).liberar(1L);
        verify(notificacionClient).notificarInscritos(any());
    }

    @Test
    void cancelarNoFallaSiNotificacionesNoResponde() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.EN_RIESGO)));
        when(repository.save(any(Evento.class))).thenAnswer(i -> i.getArgument(0));
        doThrow(new RuntimeException("sin conexion")).when(notificacionClient).notificarInscritos(any());

        var response = service.decidir(1L, DecisionRequestDTO.builder().accion(AccionOrganizador.CANCELAR).build());

        assertEquals(EstadoEvento.CANCELADO, response.getEstado());
    }

    @Test
    void mantenerNoNotifica() {
        when(repository.findById(1L)).thenReturn(Optional.of(eventoGuardado(EstadoEvento.EN_RIESGO)));
        when(repository.save(any(Evento.class))).thenAnswer(i -> i.getArgument(0));

        var response = service.decidir(1L, DecisionRequestDTO.builder().accion(AccionOrganizador.MANTENER).build());

        assertEquals(EstadoEvento.MANTENIDO, response.getEstado());
        verify(notificacionClient, never()).notificarInscritos(any());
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
}
