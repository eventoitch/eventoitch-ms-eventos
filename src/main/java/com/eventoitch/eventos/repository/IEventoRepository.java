package com.eventoitch.eventos.repository;

import com.eventoitch.eventos.entity.Evento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface IEventoRepository extends JpaRepository<Evento, Long>, JpaSpecificationExecutor<Evento> {

    List<Evento> findByEstatus(Integer estatus);

    List<Evento> findByCategoriaIdAndEstatus(Long categoriaId, Integer estatus);

    List<Evento> findByOrganizadorIdAndEstatus(Long organizadorId, Integer estatus);

    Optional<Evento> findByTituloIgnoreCaseAndOrganizadorId(String titulo, Long organizadorId);
}
