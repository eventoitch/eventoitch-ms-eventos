package com.eventoitch.eventos.repository;

import com.eventoitch.eventos.entity.Evento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface IEventoRepository extends JpaRepository<Evento, Long>, JpaSpecificationExecutor<Evento> {

    /** Lista y no Optional: puede haber varios inactivos con la misma combinacion. */
    List<Evento> findByTituloIgnoreCaseAndOrganizadorIdAndCiclo(String titulo, Long organizadorId, String ciclo);
}
