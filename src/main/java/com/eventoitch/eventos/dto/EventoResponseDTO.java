package com.eventoitch.eventos.dto;

import com.eventoitch.eventos.entity.EstadoEvento;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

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
    private Long organizadorId;
    private Integer cupoMaximo;
    private Boolean esAlAireLibre;
    private EstadoEvento estado;
    private Integer estatus;
    private Integer porcentajeAsistenciaMinimo;
    private String ciclo;
    /** Programaciones tomadas de Agenda (un evento puede tener varias); null si Agenda no responde. */
    private List<AgendaDTO> agendas;
}
