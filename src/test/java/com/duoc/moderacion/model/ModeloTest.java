package com.duoc.moderacion.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class ModeloTest {

    @Test
    void accionNuevaRecibeLaFechaActual() {
        AccionModeracion a = new AccionModeracion();
        a.prePersist();
        assertThat(a.getFecha()).isNotNull();
    }

    @Test
    void accionRespetaLaFechaExistente() {
        LocalDateTime fecha = LocalDateTime.of(2020, 1, 1, 0, 0);
        AccionModeracion a = AccionModeracion.builder().fecha(fecha).build();
        a.prePersist();
        assertThat(a.getFecha()).isEqualTo(fecha);
    }

    @Test
    void cadaContenidoIndicaSuTipo() {
        assertThat(new Tema().getTipoContenido()).isEqualTo(TipoContenido.TEMA);
        assertThat(new Comentario().getTipoContenido()).isEqualTo(TipoContenido.COMENTARIO);
    }
}
