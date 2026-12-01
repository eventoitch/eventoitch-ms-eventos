package com.eventoitch.eventos.client;

import com.eventoitch.eventos.dto.EspacioDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "ms-espacios", url = "${espacios.service.url:}")
public interface EspacioClient {

    @GetMapping(value = "api/espacios/{id}")
    EspacioDTO getEspacioById(@PathVariable("id") Long id);
}
