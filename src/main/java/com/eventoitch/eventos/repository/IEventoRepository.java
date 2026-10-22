package com.eventoitch.eventos.repository;

import com.eventoitch.eventos.entity.Evento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IEventoRepository extends JpaRepository<Evento, Long> {

    List<Evento> findByEstatus(Integer estatus);

    List<Evento> findByCategoriaIdAndEstatus(Long categoriaId, Integer estatus);

    List<Evento> findByOrganizadorIdAndEstatus(Long organizadorId, Integer estatus);

    Optional<Evento> findByTituloIgnoreCaseAndEspacioIdAndOrganizadorId(String titulo, Long espacioId, Long organizadorId);
}
