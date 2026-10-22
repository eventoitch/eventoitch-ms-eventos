package com.eventoitch.eventos.service;

import com.eventoitch.eventos.dto.DecisionRequestDTO;
import com.eventoitch.eventos.dto.EventoRequestDTO;
import com.eventoitch.eventos.dto.EventoResponseDTO;
import com.eventoitch.eventos.dto.EventoUpdateDTO;

import java.util.List;

public interface EventoService {

    EventoResponseDTO save(EventoRequestDTO request);

    EventoResponseDTO getById(Long idEvento);

    List<EventoResponseDTO> getAll();

    List<EventoResponseDTO> getByCategoria(Long categoriaId);

    List<EventoResponseDTO> getByOrganizador(Long organizadorId);

    EventoResponseDTO update(Long idEvento, EventoUpdateDTO request);

    void delete(Long idEvento);

    /** Lo invoca Clima cuando detecta riesgo meteorologico en un evento al aire libre. */
    EventoResponseDTO marcarEnRiesgo(Long idEvento);

    /** El organizador decide: mantener, cambiar ubicacion, reprogramar o cancelar. */
    EventoResponseDTO decidir(Long idEvento, DecisionRequestDTO decision);

    EventoResponseDTO finalizar(Long idEvento);
}
