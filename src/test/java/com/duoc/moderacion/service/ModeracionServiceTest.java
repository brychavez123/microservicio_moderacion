package com.duoc.moderacion.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import com.duoc.moderacion.Datos;
import com.duoc.moderacion.dto.AccionModeracionResponse;
import com.duoc.moderacion.dto.ContenidoModeradoResponse;
import com.duoc.moderacion.dto.ResumenModeracionResponse;
import com.duoc.moderacion.exception.ConflictoException;
import com.duoc.moderacion.exception.RecursoNoEncontradoException;
import com.duoc.moderacion.model.AccionModeracion;
import com.duoc.moderacion.model.Comentario;
import com.duoc.moderacion.model.EstadoPublicacion;
import com.duoc.moderacion.model.Tema;
import com.duoc.moderacion.model.TipoAccion;
import com.duoc.moderacion.model.TipoContenido;
import com.duoc.moderacion.model.Usuario;
import com.duoc.moderacion.repository.AccionModeracionRepository;
import com.duoc.moderacion.repository.ComentarioRepository;
import com.duoc.moderacion.repository.TemaRepository;
import com.duoc.moderacion.repository.UsuarioRepository;
import com.duoc.moderacion.security.UsuarioActual;
import com.duoc.moderacion.strategy.AccionModeracionFactory;
import com.duoc.moderacion.strategy.BanearStrategy;
import com.duoc.moderacion.strategy.DesbanearStrategy;

@ExtendWith(MockitoExtension.class)
class ModeracionServiceTest {

    @Mock
    private TemaRepository temaRepository;
    @Mock
    private ComentarioRepository comentarioRepository;
    @Mock
    private AccionModeracionRepository accionRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    private ModeracionService service;

    private final Usuario moderador = Datos.usuario(2L, "mod@foro.cl", "MODERADOR");
    private final Authentication authMod = Datos.auth("mod@foro.cl", "MODERADOR");
    private Tema temaActivo;
    private Tema temaBaneado;
    private Comentario comentarioActivo;

    @BeforeEach
    void setUp() {
        // Factory y estrategias reales: se prueba el flujo completo Strategy + Factory + Builder
        AccionModeracionFactory factory = new AccionModeracionFactory(
                List.of(new BanearStrategy(), new DesbanearStrategy()));
        service = new ModeracionService(temaRepository, comentarioRepository, accionRepository, factory,
                new UsuarioActual(usuarioRepository));
        temaActivo = Datos.tema(1L, EstadoPublicacion.ACTIVO);
        temaBaneado = Datos.tema(2L, EstadoPublicacion.BANEADO);
        temaBaneado.setMotivoBaneo("Spam");
        comentarioActivo = Datos.comentario(100L, temaActivo, EstadoPublicacion.ACTIVO);
        lenient().when(usuarioRepository.findByEmailIgnoreCase("mod@foro.cl")).thenReturn(Optional.of(moderador));
    }

    private AccionModeracion accion(Long id, Usuario mod) {
        return AccionModeracion.builder().id(id).tipoContenido(TipoContenido.TEMA).contenidoId(1L)
                .accion(TipoAccion.BANEAR).motivo("Spam").moderador(mod).fecha(LocalDateTime.now()).build();
    }

    // ---------- temas ----------

    @Test
    void listarTemasTodosOPorEstado() {
        when(temaRepository.findAllByOrderByFechaCreacionDesc()).thenReturn(List.of(temaActivo, temaBaneado));
        when(temaRepository.findByEstadoOrderByFechaCreacionDesc(EstadoPublicacion.BANEADO)).thenReturn(List.of(temaBaneado));
        assertThat(service.listarTemas(null)).hasSize(2);
        List<ContenidoModeradoResponse> baneados = service.listarTemas(EstadoPublicacion.BANEADO);
        assertThat(baneados).hasSize(1);
        assertThat(baneados.get(0).motivoBaneo()).isEqualTo("Spam");
        assertThat(baneados.get(0).categoria()).isEqualTo("Tecnología");
        assertThat(baneados.get(0).tipo()).isEqualTo(TipoContenido.TEMA);
    }

    @Test
    void obtenerTema() {
        when(temaRepository.findById(1L)).thenReturn(Optional.of(temaActivo));
        assertThat(service.obtenerTema(1L).autor()).isEqualTo("Usuario 10");
    }

    @Test
    void temaSinCategoriaNiAutorDevuelveNulos() {
        Tema t = new Tema();
        t.setId(3L);
        when(temaRepository.findById(3L)).thenReturn(Optional.of(t));
        ContenidoModeradoResponse r = service.obtenerTema(3L);
        assertThat(r.categoria()).isNull();
        assertThat(r.autorId()).isNull();
        assertThat(r.autor()).isNull();
    }

    @Test
    void obtenerTemaInexistente() {
        when(temaRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.obtenerTema(9L)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void banearTemaGuardaElRegistroEnElHistorial() {
        when(temaRepository.findById(1L)).thenReturn(Optional.of(temaActivo));

        ContenidoModeradoResponse r = service.moderarTema(1L, TipoAccion.BANEAR, "  Lenguaje ofensivo  ", authMod);

        assertThat(r.estado()).isEqualTo(EstadoPublicacion.BANEADO);
        assertThat(r.motivoBaneo()).isEqualTo("Lenguaje ofensivo");
        ArgumentCaptor<AccionModeracion> captor = ArgumentCaptor.forClass(AccionModeracion.class);
        verify(accionRepository).save(captor.capture());
        AccionModeracion registro = captor.getValue();
        assertThat(registro.getTipoContenido()).isEqualTo(TipoContenido.TEMA);
        assertThat(registro.getContenidoId()).isEqualTo(1L);
        assertThat(registro.getAccion()).isEqualTo(TipoAccion.BANEAR);
        assertThat(registro.getMotivo()).isEqualTo("Lenguaje ofensivo");
        assertThat(registro.getModerador()).isSameAs(moderador);
    }

    @Test
    void banearTemaYaBaneadoLanzaConflicto() {
        when(temaRepository.findById(2L)).thenReturn(Optional.of(temaBaneado));
        assertThatThrownBy(() -> service.moderarTema(2L, TipoAccion.BANEAR, "Otra vez", authMod))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("El tema");
        verify(accionRepository, never()).save(any());
    }

    @Test
    void desbanearTemaSinMotivo() {
        when(temaRepository.findById(2L)).thenReturn(Optional.of(temaBaneado));
        ContenidoModeradoResponse r = service.moderarTema(2L, TipoAccion.DESBANEAR, null, authMod);
        assertThat(r.estado()).isEqualTo(EstadoPublicacion.ACTIVO);
        assertThat(r.motivoBaneo()).isNull();
        ArgumentCaptor<AccionModeracion> captor = ArgumentCaptor.forClass(AccionModeracion.class);
        verify(accionRepository).save(captor.capture());
        assertThat(captor.getValue().getMotivo()).isNull();
    }

    @Test
    void desbanearConMotivoEnBlancoNoLoGuarda() {
        when(temaRepository.findById(2L)).thenReturn(Optional.of(temaBaneado));
        service.moderarTema(2L, TipoAccion.DESBANEAR, "   ", authMod);
        ArgumentCaptor<AccionModeracion> captor = ArgumentCaptor.forClass(AccionModeracion.class);
        verify(accionRepository).save(captor.capture());
        assertThat(captor.getValue().getMotivo()).isNull();
    }

    @Test
    void moderarConUsuarioAutenticadoInexistente() {
        when(temaRepository.findById(1L)).thenReturn(Optional.of(temaActivo));
        when(usuarioRepository.findByEmailIgnoreCase("fantasma@foro.cl")).thenReturn(Optional.empty());
        Authentication fantasma = Datos.auth("fantasma@foro.cl", "MODERADOR");
        assertThatThrownBy(() -> service.moderarTema(1L, TipoAccion.BANEAR, "Spam total", fantasma))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------- comentarios ----------

    @Test
    void listarComentariosTodosOPorEstado() {
        when(comentarioRepository.findAllByOrderByFechaDesc()).thenReturn(List.of(comentarioActivo));
        when(comentarioRepository.findByEstadoOrderByFechaDesc(EstadoPublicacion.ACTIVO)).thenReturn(List.of(comentarioActivo));
        assertThat(service.listarComentarios(null)).hasSize(1);
        ContenidoModeradoResponse r = service.listarComentarios(EstadoPublicacion.ACTIVO).get(0);
        assertThat(r.tipo()).isEqualTo(TipoContenido.COMENTARIO);
        assertThat(r.titulo()).isEqualTo("Tema 1");
        assertThat(r.temaId()).isEqualTo(1L);
        assertThat(r.autorId()).isEqualTo(11L);
    }

    @Test
    void comentarioSinTemaNiAutorDevuelveNulos() {
        Comentario c = new Comentario();
        c.setId(5L);
        when(comentarioRepository.findById(5L)).thenReturn(Optional.of(c));
        ContenidoModeradoResponse r = service.obtenerComentario(5L);
        assertThat(r.titulo()).isNull();
        assertThat(r.temaId()).isNull();
        assertThat(r.autor()).isNull();
    }

    @Test
    void obtenerComentarioInexistente() {
        when(comentarioRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.obtenerComentario(9L)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void banearComentario() {
        when(comentarioRepository.findById(100L)).thenReturn(Optional.of(comentarioActivo));
        ContenidoModeradoResponse r = service.moderarComentario(100L, TipoAccion.BANEAR, "Insultos", authMod);
        assertThat(r.estado()).isEqualTo(EstadoPublicacion.BANEADO);
        verify(accionRepository).save(any(AccionModeracion.class));
    }

    @Test
    void banearComentarioSinMotivoLanzaConflicto() {
        when(comentarioRepository.findById(100L)).thenReturn(Optional.of(comentarioActivo));
        assertThatThrownBy(() -> service.moderarComentario(100L, TipoAccion.BANEAR, " ", authMod))
                .isInstanceOf(ConflictoException.class).hasMessage("Debes indicar el motivo del baneo");
    }

    @Test
    void desbanearComentarioActivoLanzaConflicto() {
        when(comentarioRepository.findById(100L)).thenReturn(Optional.of(comentarioActivo));
        assertThatThrownBy(() -> service.moderarComentario(100L, TipoAccion.DESBANEAR, null, authMod))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("no está baneado");
    }

    // ---------- historial y resumen ----------

    @Test
    void historialConYSinFiltros() {
        List<AccionModeracion> lista = List.of(accion(1L, moderador));
        when(accionRepository.findAllByOrderByFechaDesc()).thenReturn(lista);
        when(accionRepository.findByTipoContenidoOrderByFechaDesc(TipoContenido.TEMA)).thenReturn(lista);
        when(accionRepository.findByTipoContenidoAndContenidoIdOrderByFechaDesc(TipoContenido.TEMA, 1L)).thenReturn(lista);

        assertThat(service.historial(null, null)).hasSize(1);
        assertThat(service.historial(null, 1L)).hasSize(1);
        assertThat(service.historial(TipoContenido.TEMA, null)).hasSize(1);
        List<AccionModeracionResponse> r = service.historial(TipoContenido.TEMA, 1L);
        assertThat(r.get(0).moderador()).isEqualTo("Usuario 2");
        assertThat(r.get(0).moderadorId()).isEqualTo(2L);
    }

    @Test
    void accionDeModeradorEliminadoMuestraTextoPorDefecto() {
        when(accionRepository.findById(1L)).thenReturn(Optional.of(accion(1L, null)));
        AccionModeracionResponse r = service.obtenerAccion(1L);
        assertThat(r.moderador()).isEqualTo("Usuario eliminado");
        assertThat(r.moderadorId()).isNull();
    }

    @Test
    void historialPorModerador() {
        when(accionRepository.findByModeradorIdOrderByFechaDesc(2L)).thenReturn(List.of(accion(1L, moderador)));
        assertThat(service.historialPorModerador(2L)).hasSize(1);
    }

    @Test
    void eliminarAccion() {
        AccionModeracion a = accion(1L, moderador);
        when(accionRepository.findById(1L)).thenReturn(Optional.of(a));
        service.eliminarAccion(1L);
        verify(accionRepository).delete(a);
    }

    @Test
    void eliminarAccionInexistente() {
        when(accionRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.eliminarAccion(9L)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void resumen() {
        when(temaRepository.countByEstado(EstadoPublicacion.ACTIVO)).thenReturn(10L);
        when(temaRepository.countByEstado(EstadoPublicacion.BANEADO)).thenReturn(2L);
        when(comentarioRepository.countByEstado(EstadoPublicacion.ACTIVO)).thenReturn(30L);
        when(comentarioRepository.countByEstado(EstadoPublicacion.BANEADO)).thenReturn(3L);
        when(accionRepository.countByAccion(TipoAccion.BANEAR)).thenReturn(5L);
        when(accionRepository.countByAccion(TipoAccion.DESBANEAR)).thenReturn(1L);
        when(accionRepository.countByFechaAfter(any())).thenReturn(4L);
        assertThat(service.resumen()).isEqualTo(new ResumenModeracionResponse(10, 2, 30, 3, 5, 1, 4));
    }
}
