package com.eventoitch.eventos.mapper;

import com.eventoitch.eventos.dto.AgendaDTO;
import com.eventoitch.eventos.dto.EventoRequestDTO;
import com.eventoitch.eventos.dto.EventoResponseDTO;
import com.eventoitch.eventos.entity.EstadoEvento;
import com.eventoitch.eventos.entity.Evento;

import java.util.List;

public class EventoMapper {

    private EventoMapper() {
    }

    public static Evento mapToEvento(EventoRequestDTO dto) {
        Evento evento = new Evento();
        applyRequest(evento, dto);
        return evento;
    }

    /** Copia los datos del request y deja el evento activo y PROGRAMADO. */
    public static void applyRequest(Evento evento, EventoRequestDTO dto) {
        evento.setTitulo(dto.getTitulo());
        evento.setDescripcion(dto.getDescripcion());
        evento.setCategoriaId(dto.getCategoriaId());
        evento.setOrganizadorId(dto.getOrganizadorId());
        evento.setCupoMaximo(dto.getCupoMaximo());
        evento.setEsAlAireLibre(dto.getEsAlAireLibre());
        evento.setPorcentajeAsistenciaMinimo(dto.getPorcentajeAsistenciaMinimo());
        evento.setCiclo(dto.getCiclo());
        evento.setEstado(EstadoEvento.PROGRAMADO);
        evento.setEstatus(1);
    }

    public static EventoResponseDTO mapToEventoResponseDTO(Evento evento, List<AgendaDTO> agendas) {
        return EventoResponseDTO.builder()
                .idEvento(evento.getIdEvento())
                .titulo(evento.getTitulo())
                .descripcion(evento.getDescripcion())
                .categoriaId(evento.getCategoriaId())
                .organizadorId(evento.getOrganizadorId())
                .cupoMaximo(evento.getCupoMaximo())
                .esAlAireLibre(evento.getEsAlAireLibre())
                .estado(evento.getEstado())
                .estatus(evento.getEstatus())
                .porcentajeAsistenciaMinimo(evento.getPorcentajeAsistenciaMinimo())
                .ciclo(evento.getCiclo())
                .agendas(agendas)
                .build();
    }
}
