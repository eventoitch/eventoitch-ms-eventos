package com.eventoitch.eventos.service;

import com.eventoitch.eventos.dto.DecisionRequestDTO;
import com.eventoitch.eventos.dto.EventoFiltroDTO;
import com.eventoitch.eventos.dto.EventoRequestDTO;
import com.eventoitch.eventos.dto.EventoResponseDTO;
import com.eventoitch.eventos.dto.EventoUpdateDTO;
import com.eventoitch.eventos.dto.ProgramacionDTO;

import java.util.List;

public interface EventoService {

    EventoResponseDTO save(EventoRequestDTO request);

    EventoResponseDTO getById(Long idEvento);

    List<EventoResponseDTO> getAll();

    List<EventoResponseDTO> getByCategoria(Long categoriaId);

    List<EventoResponseDTO> getByOrganizador(Long organizadorId);

    /** Busca por nombre, id o lugar (nombre o id del espacio). Los filtros informados se combinan con AND. */
    List<EventoResponseDTO> buscar(EventoFiltroDTO filtro);

    /** Agrega otra fecha/lugar a un evento existente (otra parte del ciclo u otro ciclo escolar). */
    EventoResponseDTO agregarProgramacion(Long idEvento, ProgramacionDTO programacion);

    EventoResponseDTO update(Long idEvento, EventoUpdateDTO request);

    void delete(Long idEvento);

    /** Lo invoca Clima cuando detecta riesgo meteorologico en un evento al aire libre. */
    EventoResponseDTO marcarEnRiesgo(Long idEvento);

    /** El organizador decide: mantener, cambiar ubicacion, reprogramar o cancelar. */
    EventoResponseDTO decidir(Long idEvento, DecisionRequestDTO decision);

    EventoResponseDTO finalizar(Long idEvento);
}
