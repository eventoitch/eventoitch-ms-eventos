package com.eventoitch.eventos.security;

import com.eventoitch.eventos.controller.EventoController;
import com.eventoitch.eventos.dto.EventoRequestDTO;
import com.eventoitch.eventos.dto.EventoResponseDTO;
import com.eventoitch.eventos.exception.GlobalExceptionHandler;
import com.eventoitch.eventos.service.EventoService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Permisos de EventoController: el catalogo (buscar y detalle) es publico para el front sin sesion;
 * las escrituras son solo de ORGANIZADOR y ADMINISTRADOR, y el organizador de un evento nuevo sale
 * del token cuando quien lo crea es organizador.
 */
@WebMvcTest(controllers = EventoController.class)
@Import({SecurityConfig.class, ManejadorErroresSeguridad.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "seguridad.jwt.secreto=secreto-de-pruebas-con-al-menos-treinta-y-dos-caracteres")
class EventoControllerSeguridadTest {

    private static final long USUARIO_DEL_TOKEN = 7L;
    private static final String EVENTO_NUEVO = """
            {"titulo":"Hackathon","ciclo":"2027-1","categoriaId":1,"organizadorId":99,
             "cupoMaximo":30,"esAlAireLibre":false,
             "programaciones":[{"espacioId":2,"fechaInicio":"2027-02-10","horaInicio":"09:00","horaFin":"12:00"}]}
            """;

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private EventoService eventoService;
    @Value("${seguridad.jwt.secreto}")
    private String secreto;

    @Test
    void elCatalogoSeConsultaSinSesion() throws Exception {
        when(eventoService.buscar(any())).thenReturn(List.of());
        when(eventoService.getById(5L)).thenReturn(EventoResponseDTO.builder().idEvento(5L).build());

        mvc.perform(get("/api/evento/buscar").param("titulo", "hack")).andExpect(status().isOk());
        mvc.perform(get("/api/evento/5")).andExpect(status().isOk());
    }

    @Test
    void elListadoCompletoSigueRequiriendoSesion() throws Exception {
        mvc.perform(get("/api/evento")).andExpect(status().isUnauthorized());
    }

    @Test
    void sinSesionNoSeEscribe() throws Exception {
        mvc.perform(json(post("/api/evento/save"))).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/evento/5")).andExpect(status().isUnauthorized());
    }

    @Test
    void unEstudianteNoGestionaEventos() throws Exception {
        String estudiante = bearer("ESTUDIANTE");
        for (MockHttpServletRequestBuilder escritura : List.of(
                json(post("/api/evento/save")),
                json(post("/api/evento/5/programacion")),
                json(put("/api/evento/5")),
                delete("/api/evento/5"),
                put("/api/evento/5/en-riesgo"),
                json(put("/api/evento/5/decision")),
                put("/api/evento/5/finalizar"))) {
            mvc.perform(escritura.header(HttpHeaders.AUTHORIZATION, estudiante))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void elOrganizadorCreaEventosASuNombreAunqueElCuerpoDigaOtro() throws Exception {
        when(eventoService.save(any())).thenReturn(EventoResponseDTO.builder().idEvento(1L).build());

        mvc.perform(json(post("/api/evento/save")).header(HttpHeaders.AUTHORIZATION, bearer("ORGANIZADOR")))
                .andExpect(status().isCreated());

        assertThat(organizadorEnviado()).isEqualTo(USUARIO_DEL_TOKEN);
    }

    @Test
    void elAdministradorPuedeAsignarElOrganizador() throws Exception {
        when(eventoService.save(any())).thenReturn(EventoResponseDTO.builder().idEvento(1L).build());

        mvc.perform(json(post("/api/evento/save")).header(HttpHeaders.AUTHORIZATION, bearer("ADMINISTRADOR")))
                .andExpect(status().isCreated());

        assertThat(organizadorEnviado()).isEqualTo(99L);
    }

    @Test
    void unOrganizadorNoModificaEventosAjenos() throws Exception {
        doThrow(new AccessDeniedException("ajeno")).when(eventoService).validarPropietario(5L, USUARIO_DEL_TOKEN);

        for (MockHttpServletRequestBuilder escritura : escriturasDeUnEvento()) {
            mvc.perform(escritura.header(HttpHeaders.AUTHORIZATION, bearer("ORGANIZADOR")))
                    .andExpect(status().isForbidden());
        }
        verify(eventoService, times(6)).validarPropietario(5L, USUARIO_DEL_TOKEN);
        verifyNoMoreInteractions(eventoService);
    }

    @Test
    void elAdministradorModificaEventosAjenos() throws Exception {
        for (MockHttpServletRequestBuilder escritura : escriturasDeUnEvento()) {
            mvc.perform(escritura.header(HttpHeaders.AUTHORIZATION, bearer("ADMINISTRADOR")))
                    .andExpect(status().is2xxSuccessful());
        }
        verify(eventoService, never()).validarPropietario(any(), any());
    }

    private static List<MockHttpServletRequestBuilder> escriturasDeUnEvento() {
        return List.of(
                post("/api/evento/5/programacion").contentType(MediaType.APPLICATION_JSON).content("""
                        {"espacioId":2,"fechaInicio":"2027-02-10","horaInicio":"09:00","horaFin":"12:00"}"""),
                put("/api/evento/5").contentType(MediaType.APPLICATION_JSON).content("{}"),
                delete("/api/evento/5"),
                put("/api/evento/5/en-riesgo"),
                put("/api/evento/5/decision").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accion\":\"MANTENER\"}"),
                put("/api/evento/5/finalizar"));
    }

    private Long organizadorEnviado() {
        ArgumentCaptor<EventoRequestDTO> enviado = ArgumentCaptor.forClass(EventoRequestDTO.class);
        verify(eventoService).save(enviado.capture());
        return enviado.getValue().getOrganizadorId();
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder peticion) {
        return peticion.contentType(MediaType.APPLICATION_JSON).content(EVENTO_NUEVO);
    }

    private String bearer(String rol) {
        String token = Jwts.builder().subject("ana@itch.edu.mx").claim("tipo", "ACCESS")
                .claim("usuarioId", USUARIO_DEL_TOKEN).claim("rol", rol).id(UUID.randomUUID().toString())
                .issuedAt(new Date()).expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
        return "Bearer " + token;
    }
}
