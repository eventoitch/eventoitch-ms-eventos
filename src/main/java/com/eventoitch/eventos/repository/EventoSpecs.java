package com.eventoitch.eventos.repository;

import com.eventoitch.eventos.entity.Evento;
import org.springframework.data.jpa.domain.Specification;

import java.util.Collection;

public class EventoSpecs {

    private EventoSpecs() {
    }

    /**
     * Eventos activos que cumplen los filtros informados. {@code idsPorLugar} son los eventos que Agenda
     * ubica en el lugar buscado (null si no se filtro por lugar).
     */
    public static Specification<Evento> desde(Long id, String titulo, Collection<Long> idsPorLugar) {
        Specification<Evento> spec = (root, q, cb) -> cb.equal(root.get("estatus"), 1);
        if (id != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("idEvento"), id));
        }
        if (titulo != null && !titulo.isBlank()) {
            String patron = "%" + titulo.trim().toLowerCase() + "%";
            spec = spec.and((r, q, cb) -> cb.like(cb.lower(r.get("titulo")), patron));
        }
        if (idsPorLugar != null) {
            spec = spec.and((r, q, cb) -> r.get("idEvento").in(idsPorLugar));
        }
        return spec;
    }
}
