package com.duoc.moderacion.strategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.duoc.moderacion.Datos;
import com.duoc.moderacion.exception.ConflictoException;
import com.duoc.moderacion.model.Comentario;
import com.duoc.moderacion.model.EstadoPublicacion;
import com.duoc.moderacion.model.Tema;
import com.duoc.moderacion.model.TipoAccion;

class EstrategiasTest {

    private final BanearStrategy banear = new BanearStrategy();
    private final DesbanearStrategy desbanear = new DesbanearStrategy();

    @Test
    void factoryEntregaLaEstrategiaDeCadaAccion() {
        AccionModeracionFactory factory = new AccionModeracionFactory(List.of(banear, desbanear));
        assertThat(factory.obtener(TipoAccion.BANEAR)).isSameAs(banear);
        assertThat(factory.obtener(TipoAccion.DESBANEAR)).isSameAs(desbanear);
    }

    @Test
    void factorySinEstrategiaLanzaError() {
        AccionModeracionFactory factory = new AccionModeracionFactory(List.of(banear));
        assertThatThrownBy(() -> factory.obtener(TipoAccion.DESBANEAR)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DESBANEAR");
    }

    @Test
    void banearComentarioYaBaneadoUsaElNombreCorrecto() {
        Comentario c = Datos.comentario(5L, null, EstadoPublicacion.BANEADO);
        assertThatThrownBy(() -> banear.validar(c, "motivo"))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("El comentario con id 5 ya está baneado");
    }

    @Test
    void banearSinMotivoONuloLanzaConflicto() {
        Tema t = Datos.tema(1L, EstadoPublicacion.ACTIVO);
        assertThatThrownBy(() -> banear.validar(t, null)).isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> banear.validar(t, "  ")).isInstanceOf(ConflictoException.class);
    }

    @Test
    void banearYDesbanearCambianElEstado() {
        Tema t = Datos.tema(1L, EstadoPublicacion.ACTIVO);
        banear.validar(t, "Spam");
        banear.aplicar(t, "  Spam  ");
        assertThat(t.getEstado()).isEqualTo(EstadoPublicacion.BANEADO);
        assertThat(t.getMotivoBaneo()).isEqualTo("Spam");

        desbanear.validar(t, null);
        desbanear.aplicar(t, null);
        assertThat(t.getEstado()).isEqualTo(EstadoPublicacion.ACTIVO);
        assertThat(t.getMotivoBaneo()).isNull();
    }
}
