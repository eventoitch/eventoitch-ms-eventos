package com.eventoitch.eventos.client;

import com.eventoitch.eventos.dto.CategoriaDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "categorias", url = "${categorias.service.url:}")
public interface CategoriaClient {

    @GetMapping(value = "api/categorias/{id}")
    CategoriaDTO getCategoriaById(@PathVariable("id") Long id);
}
