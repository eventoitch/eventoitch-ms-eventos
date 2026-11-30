package com.eventoitch.eventos.repository;

import com.eventoitch.eventos.dto.EventoFiltroDTO;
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
    public static Specification<Evento> desde(EventoFiltroDTO filtro, Collection<Long> idsPorLugar) {
        Long id = filtro.getId();
        String titulo = filtro.getTitulo();
        Specification<Evento> spec = (root, q, cb) -> cb.equal(root.get("estatus"), 1);
        if (id != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("idEvento"), id));
        }
        if (titulo != null && !titulo.isBlank()) {
            String patron = "%" + titulo.trim().toLowerCase() + "%";
            spec = spec.and((r, q, cb) -> cb.like(cb.lower(r.get("titulo")), patron));
        }
        if (filtro.getCategoriaId() != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("categoriaId"), filtro.getCategoriaId()));
        }
        if (filtro.getOrganizadorId() != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("organizadorId"), filtro.getOrganizadorId()));
        }
        if (filtro.getCiclo() != null && !filtro.getCiclo().isBlank()) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("ciclo"), filtro.getCiclo().trim()));
        }
        if (idsPorLugar != null) {
            spec = spec.and((r, q, cb) -> r.get("idEvento").in(idsPorLugar));
        }
        return spec;
    }
}
