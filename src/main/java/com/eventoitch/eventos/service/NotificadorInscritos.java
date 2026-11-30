package com.eventoitch.eventos.service;

import com.eventoitch.eventos.client.InscripcionClient;
import com.eventoitch.eventos.client.NotificacionClient;
import com.eventoitch.eventos.dto.InscripcionDTO;
import com.eventoitch.eventos.dto.NotificacionRequestDTO;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Avisa a cada inscrito de un evento. Es de mejor esfuerzo: el evento ya cambio y no se revierte, asi que los
 * fallos solo quedan en el log.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificadorInscritos {

    /** Limite de ms-notificaciones. */
    private static final int MAX_TITULO = 150;

    private final InscripcionClient inscripcionClient;
    private final NotificacionClient notificacionClient;

    public void avisar(Long eventoId, String titulo, String mensaje) {
        List<Long> usuarios;
        Optional<Long> idTipo;
        try {
            usuarios = inscripcionClient.getByEvento(eventoId).stream()
                    .filter(i -> "INSCRITO".equalsIgnoreCase(i.getEstado()))
                    .map(InscripcionDTO::getEstudianteId).filter(Objects::nonNull).distinct().toList();
            if (usuarios.isEmpty()) {
                return;
            }
            idTipo = tipoDeSistema();
        } catch (RuntimeException e) {
            log.warn("No se pudo preparar el aviso a los inscritos del evento {}: {}", eventoId, e.getMessage());
            return;
        }
        if (idTipo.isEmpty()) {
            log.warn("Sin aviso para el evento {}: Notificaciones no tiene un tipo activo sin correo", eventoId);
            return;
        }
        String corto = titulo.length() > MAX_TITULO ? titulo.substring(0, MAX_TITULO) : titulo;
        int enviados = 0;
        for (Long usuario : usuarios) {
            try {
                Long id = notificacionClient.crear(
                        new NotificacionRequestDTO(usuario, corto, mensaje, idTipo.get())).id();
                notificacionClient.enviar(id);
                enviados++;
            } catch (RuntimeException e) {
                log.warn("No se pudo notificar al usuario {} del evento {}: {}", usuario, eventoId, e.getMessage());
                // Sin respuesta del servicio no tiene caso esperar el tiempo limite por cada usuario restante.
                if (!(e instanceof FeignException fe) || fe.status() <= 0) {
                    break;
                }
            }
        }
        log.info("Evento {}: {} de {} inscritos notificados", eventoId, enviados, usuarios.size());
    }

    /**
     * El id del tipo es un catalogo de Notificaciones: se busca uno que no requiera correo (eventos no conoce los
     * correos), de preferencia el llamado SISTEMA.
     */
    private Optional<Long> tipoDeSistema() {
        if (!(notificacionClient.getTiposActivos() instanceof List<?> tipos)) {
            return Optional.empty();
        }
        Comparator<Map<?, ?>> sistemaPrimero = Comparator
                .comparing(t -> !"SISTEMA".equalsIgnoreCase(String.valueOf(t.get("nombre"))));
        return tipos.stream()
                .<Map<?, ?>>map(t -> (Map<?, ?>) t)
                .filter(t -> Boolean.FALSE.equals(t.get("requiereCorreo")))
                .sorted(sistemaPrimero)
                .map(t -> ((Number) t.get("id")).longValue())
                .findFirst();
    }
}
