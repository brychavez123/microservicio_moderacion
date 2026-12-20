package com.duoc.moderacion.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.MissingServletRequestParameterException;

import com.duoc.moderacion.dto.ErrorResponse;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/moderacion/temas");

    @Test
    void parametroFaltanteDevuelve400() {
        ResponseEntity<ErrorResponse> r = handler.parametroFaltante(
                new MissingServletRequestParameterException("estado", "String"), req);
        assertThat(r.getStatusCode().value()).isEqualTo(400);
        assertThat(r.getBody().mensaje()).isEqualTo("Falta el parámetro obligatorio 'estado'");
    }

    @Test
    void accesoDenegadoDevuelve403() {
        ResponseEntity<ErrorResponse> r = handler.accesoDenegado(new AccesoDenegadoException("No puedes"), req);
        assertThat(r.getStatusCode().value()).isEqualTo(403);
        assertThat(r.getBody().mensaje()).isEqualTo("No puedes");
        assertThat(r.getBody().path()).isEqualTo("/api/moderacion/temas");
    }
}
