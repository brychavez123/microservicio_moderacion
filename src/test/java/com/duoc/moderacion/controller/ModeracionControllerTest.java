package com.duoc.moderacion.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.duoc.moderacion.dto.AccionModeracionResponse;
import com.duoc.moderacion.dto.ContenidoModeradoResponse;
import com.duoc.moderacion.dto.ResumenModeracionResponse;
import com.duoc.moderacion.exception.ConflictoException;
import com.duoc.moderacion.exception.RecursoNoEncontradoException;
import com.duoc.moderacion.model.EstadoPublicacion;
import com.duoc.moderacion.model.TipoAccion;
import com.duoc.moderacion.model.TipoContenido;
import com.duoc.moderacion.security.SecurityConfig;
import com.duoc.moderacion.service.ModeracionService;

@WebMvcTest(controllers = { ModeracionController.class, InfoController.class })
@Import(SecurityConfig.class)
class ModeracionControllerTest {

    private static final String MOTIVO = "{\"motivo\":\"Lenguaje ofensivo\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ModeracionService service;

    private final ContenidoModeradoResponse tema = new ContenidoModeradoResponse(TipoContenido.TEMA, 1L, "Tema 1",
            "Contenido", LocalDateTime.now(), EstadoPublicacion.BANEADO, "Lenguaje ofensivo", null, "Tecnología", 10L,
            "Ana");
    private final ContenidoModeradoResponse comentario = new ContenidoModeradoResponse(TipoContenido.COMENTARIO, 100L,
            "Tema 1", "Comentario", LocalDateTime.now(), EstadoPublicacion.ACTIVO, null, 1L, null, 11L, "Beto");
    private final AccionModeracionResponse accion = new AccionModeracionResponse(1L, TipoContenido.TEMA, 1L,
            TipoAccion.BANEAR, "Lenguaje ofensivo", LocalDateTime.now(), 2L, "Moderador");

    @Test
    void infoEsPublico() throws Exception {
        mvc.perform(get("/api/info")).andExpect(status().isOk()).andExpect(jsonPath("$.servicio").value("ms-moderacion"));
    }

    @Test
    void sinLoginDevuelve401() throws Exception {
        mvc.perform(get("/api/moderacion/resumen")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Debes autenticarte con un email y contraseña válidos"));
    }

    @Test
    @WithMockUser(username = "ana@foro.cl", roles = "USUARIO")
    void usuarioComunDevuelve403() throws Exception {
        mvc.perform(get("/api/moderacion/temas")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Tu rol no tiene permisos para realizar esta acción"));
    }

    @Test
    @WithMockUser(username = "mod@foro.cl", roles = "MODERADOR")
    void moderadorNoPuedeBorrarHistorial() throws Exception {
        mvc.perform(delete("/api/moderacion/historial/1")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "mod@foro.cl", roles = "MODERADOR")
    void consultasDelPanel() throws Exception {
        when(service.resumen()).thenReturn(new ResumenModeracionResponse(10, 2, 30, 3, 5, 1, 4));
        when(service.listarTemas(EstadoPublicacion.BANEADO)).thenReturn(List.of(tema));
        when(service.listarTemas(null)).thenReturn(List.of(tema));
        when(service.obtenerTema(1L)).thenReturn(tema);
        when(service.listarComentarios(null)).thenReturn(List.of(comentario));
        when(service.obtenerComentario(100L)).thenReturn(comentario);
        when(service.historial(TipoContenido.TEMA, 1L)).thenReturn(List.of(accion));
        when(service.obtenerAccion(1L)).thenReturn(accion);
        when(service.historialPorModerador(2L)).thenReturn(List.of(accion));

        mvc.perform(get("/api/moderacion/resumen")).andExpect(status().isOk()).andExpect(jsonPath("$.temasBaneados").value(2));
        mvc.perform(get("/api/moderacion/temas").param("estado", "BANEADO")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].motivoBaneo").value("Lenguaje ofensivo"));
        mvc.perform(get("/api/moderacion/temas")).andExpect(status().isOk());
        mvc.perform(get("/api/moderacion/temas/1")).andExpect(status().isOk()).andExpect(jsonPath("$.tipo").value("TEMA"));
        mvc.perform(get("/api/moderacion/comentarios")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(100));
        mvc.perform(get("/api/moderacion/comentarios/100")).andExpect(status().isOk());
        mvc.perform(get("/api/moderacion/historial").param("tipo", "TEMA").param("contenidoId", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].accion").value("BANEAR"));
        mvc.perform(get("/api/moderacion/historial/1")).andExpect(status().isOk());
        mvc.perform(get("/api/moderacion/historial/moderador/2")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "mod@foro.cl", roles = "MODERADOR")
    void estadoInvalidoDevuelve400() throws Exception {
        mvc.perform(get("/api/moderacion/temas").param("estado", "OCULTO")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El parámetro 'estado' tiene un valor inválido: OCULTO"));
    }

    @Test
    @WithMockUser(username = "mod@foro.cl", roles = "MODERADOR")
    void banearYDesbanearTema() throws Exception {
        when(service.moderarTema(eq(1L), eq(TipoAccion.BANEAR), eq("Lenguaje ofensivo"), any())).thenReturn(tema);
        when(service.moderarTema(eq(1L), eq(TipoAccion.DESBANEAR), isNull(), any())).thenReturn(tema);
        when(service.moderarTema(eq(1L), eq(TipoAccion.DESBANEAR), eq("Lenguaje ofensivo"), any())).thenReturn(tema);

        mvc.perform(put("/api/moderacion/temas/1/banear").contentType(MediaType.APPLICATION_JSON).content(MOTIVO))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("BANEADO"));
        mvc.perform(put("/api/moderacion/temas/1/desbanear")).andExpect(status().isOk());
        mvc.perform(put("/api/moderacion/temas/1/desbanear").contentType(MediaType.APPLICATION_JSON).content(MOTIVO))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "admin@foro.cl", roles = "ADMIN")
    void banearYDesbanearComentario() throws Exception {
        when(service.moderarComentario(eq(100L), eq(TipoAccion.BANEAR), eq("Lenguaje ofensivo"), any()))
                .thenReturn(comentario);
        when(service.moderarComentario(eq(100L), eq(TipoAccion.DESBANEAR), isNull(), any())).thenReturn(comentario);

        mvc.perform(put("/api/moderacion/comentarios/100/banear").contentType(MediaType.APPLICATION_JSON).content(MOTIVO))
                .andExpect(status().isOk());
        mvc.perform(put("/api/moderacion/comentarios/100/desbanear")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "mod@foro.cl", roles = "MODERADOR")
    void motivoMuyCortoDevuelve400() throws Exception {
        mvc.perform(put("/api/moderacion/temas/1/banear").contentType(MediaType.APPLICATION_JSON)
                .content("{\"motivo\":\"no\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalles.motivo").exists());
    }

    @Test
    @WithMockUser(username = "mod@foro.cl", roles = "MODERADOR")
    void cuerpoNoJsonDevuelve400() throws Exception {
        mvc.perform(put("/api/moderacion/temas/1/banear").contentType(MediaType.APPLICATION_JSON).content("{malo"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "mod@foro.cl", roles = "MODERADOR")
    void banearYaBaneadoDevuelve409YNoExiste404() throws Exception {
        when(service.moderarTema(eq(1L), eq(TipoAccion.BANEAR), any(), any()))
                .thenThrow(new ConflictoException("ya está baneado"));
        when(service.obtenerTema(9L)).thenThrow(new RecursoNoEncontradoException("No existe"));
        mvc.perform(put("/api/moderacion/temas/1/banear").contentType(MediaType.APPLICATION_JSON).content(MOTIVO))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/moderacion/temas/9")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "admin@foro.cl", roles = "ADMIN")
    void adminEliminaRegistroDelHistorial() throws Exception {
        mvc.perform(delete("/api/moderacion/historial/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value("Registro de moderación 1 eliminado correctamente"));
        verify(service).eliminarAccion(1L);
    }

    @Test
    @WithMockUser(username = "admin@foro.cl", roles = "ADMIN")
    void erroresGenerales() throws Exception {
        doThrow(new DataIntegrityViolationException("fk")).when(service).eliminarAccion(2L);
        when(service.resumen()).thenThrow(new IllegalStateException("boom"));
        mvc.perform(delete("/api/moderacion/historial/2")).andExpect(status().isConflict());
        mvc.perform(get("/api/moderacion/resumen")).andExpect(status().isInternalServerError());
        mvc.perform(post("/api/moderacion/resumen")).andExpect(status().isMethodNotAllowed());
        mvc.perform(get("/api/moderacion/no-existe/1/2")).andExpect(status().isNotFound());
    }
}
