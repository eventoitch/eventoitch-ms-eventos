package com.eventoitch.eventos;

import com.eventoitch.eventos.client.InscripcionClient;
import com.eventoitch.eventos.client.NotificacionClient;
import com.eventoitch.eventos.dto.InscripcionDTO;
import com.eventoitch.eventos.dto.NotificacionCreadaDTO;
import com.eventoitch.eventos.service.NotificadorInscritos;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificadorInscritosTest {

    @Mock
    private InscripcionClient inscripcionClient;
    @Mock
    private NotificacionClient notificacionClient;

    private NotificadorInscritos notificador;

    @BeforeEach
    void setUp() {
        notificador = new NotificadorInscritos(inscripcionClient, notificacionClient);
    }

    private void dosInscritosYUnCancelado() {
        when(inscripcionClient.getByEvento(1L)).thenReturn(List.of(new InscripcionDTO(1L, 7L, "INSCRITO"),
                new InscripcionDTO(2L, 8L, "INSCRITO"), new InscripcionDTO(3L, 9L, "CANCELADO")));
    }

    private static Map<String, Object> tipo(int id, String nombre, boolean requiereCorreo) {
        return Map.of("id", id, "nombre", nombre, "requiereCorreo", requiereCorreo);
    }

    @Test
    void creaYEnviaUnaPorCadaInscritoConElTipoDeSistema() {
        dosInscritosYUnCancelado();
        when(notificacionClient.getTiposActivos()).thenReturn(List.of(
                tipo(1, "EMAIL", true), tipo(2, "Aviso", false), tipo(3, "SISTEMA", false)));
        when(notificacionClient.crear(any())).thenReturn(new NotificacionCreadaDTO(11L), new NotificacionCreadaDTO(12L));

        notificador.avisar(1L, "x".repeat(200), "mensaje");

        verify(notificacionClient, times(2)).crear(argThat(r -> r.idTipo() == 3L && r.titulo().length() == 150
                && (r.idUsuario() == 7L || r.idUsuario() == 8L)));
        verify(notificacionClient).enviar(11L);
        verify(notificacionClient).enviar(12L);
    }

    @Test
    void sinTiposNoCreaNada() {
        dosInscritosYUnCancelado();
        when(notificacionClient.getTiposActivos()).thenReturn(Map.of("mensaje", "No hay tipos"));

        notificador.avisar(1L, "t", "m");

        verify(notificacionClient, never()).crear(any());
    }

    @Test
    void siInscripcionesFallaNoPropagaElError() {
        when(inscripcionClient.getByEvento(1L)).thenThrow(new RuntimeException("sin conexion"));

        assertDoesNotThrow(() -> notificador.avisar(1L, "t", "m"));
        verifyNoInteractions(notificacionClient);
    }

    @Test
    void unRechazoNoDetieneALosDemas() {
        dosInscritosYUnCancelado();
        when(notificacionClient.getTiposActivos()).thenReturn(List.of(tipo(3, "SISTEMA", false)));
        FeignException rechazo = mock(FeignException.class);
        when(rechazo.status()).thenReturn(400);
        when(notificacionClient.crear(any())).thenThrow(rechazo).thenReturn(new NotificacionCreadaDTO(12L));

        notificador.avisar(1L, "t", "m");

        verify(notificacionClient).enviar(12L);
    }
}
