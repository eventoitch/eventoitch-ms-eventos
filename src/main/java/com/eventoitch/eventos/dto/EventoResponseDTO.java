package com.eventoitch.eventos.dto;

import com.eventoitch.eventos.entity.EstadoEvento;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class EventoResponseDTO {

    private Long idEvento;
    private String titulo;
    private String descripcion;
    private Long categoriaId;
    private Long espacioId;
    private Long organizadorId;
    private Integer cupoMaximo;
    private Boolean esAlAireLibre;
    private EstadoEvento estado;
    private Integer estatus;
    /** Horario tomado de Agenda; null si Agenda no responde. */
    private AgendaDTO agenda;
}
