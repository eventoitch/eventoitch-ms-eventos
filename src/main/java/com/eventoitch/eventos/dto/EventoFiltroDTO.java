package com.eventoitch.eventos.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Filtros de busqueda de eventos. Todos son opcionales y se combinan con AND. */
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class EventoFiltroDTO {

    private Long id;
    /** Parte del titulo (sin distinguir mayusculas). */
    private String titulo;
    /** Parte del nombre del lugar (espacio) donde se programo el evento. */
    private String lugar;
    private Long espacioId;
    private Long categoriaId;
    private Long organizadorId;
    private String ciclo;
}
