package com.duoc.moderacion;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import com.duoc.moderacion.model.Categoria;
import com.duoc.moderacion.model.Comentario;
import com.duoc.moderacion.model.EstadoPublicacion;
import com.duoc.moderacion.model.Rol;
import com.duoc.moderacion.model.Tema;
import com.duoc.moderacion.model.Usuario;

/** Datos de prueba compartidos. Usuario, Rol y Categoria son de solo lectura, por eso se llenan por reflexión. */
public final class Datos {

    private Datos() {
    }

    public static Usuario usuario(Long id, String email, String rol) {
        Rol r = new Rol();
        ReflectionTestUtils.setField(r, "id", 1L);
        ReflectionTestUtils.setField(r, "nombre", rol);
        Usuario u = new Usuario();
        ReflectionTestUtils.setField(u, "id", id);
        ReflectionTestUtils.setField(u, "nombre", "Usuario " + id);
        ReflectionTestUtils.setField(u, "email", email);
        ReflectionTestUtils.setField(u, "password", "hash");
        ReflectionTestUtils.setField(u, "rol", r);
        return u;
    }

    public static Categoria categoria(Long id, String nombre) {
        Categoria c = new Categoria();
        ReflectionTestUtils.setField(c, "id", id);
        ReflectionTestUtils.setField(c, "nombre", nombre);
        return c;
    }

    public static Tema tema(Long id, EstadoPublicacion estado) {
        Tema t = new Tema();
        t.setId(id);
        t.setTitulo("Tema " + id);
        t.setContenido("Contenido " + id);
        t.setFechaCreacion(LocalDateTime.of(2026, 12, 1, 10, 0));
        t.setEstado(estado);
        t.setUsuario(usuario(10L, "ana@foro.cl", "USUARIO"));
        t.setCategoria(categoria(1L, "Tecnología"));
        return t;
    }

    public static Comentario comentario(Long id, Tema tema, EstadoPublicacion estado) {
        Comentario c = new Comentario();
        c.setId(id);
        c.setContenido("Comentario " + id);
        c.setFecha(LocalDateTime.of(2026, 12, 2, 10, 0));
        c.setEstado(estado);
        c.setTema(tema);
        c.setUsuario(usuario(11L, "beto@foro.cl", "USUARIO"));
        return c;
    }

    public static Authentication auth(String email, String rol) {
        return new UsernamePasswordAuthenticationToken(email, "x", List.of(new SimpleGrantedAuthority("ROLE_" + rol)));
    }
}
