package com.duoc.moderacion.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import com.duoc.moderacion.Datos;
import com.duoc.moderacion.repository.UsuarioRepository;

class SeguridadTest {

    private final UsuarioRepository repo = mock(UsuarioRepository.class);

    @Test
    void usuarioActualReconoceLosRoles() {
        UsuarioActual actual = new UsuarioActual(repo);
        assertThat(actual.esAdmin(Datos.auth("a@foro.cl", "ADMIN"))).isTrue();
        assertThat(actual.esAdmin(Datos.auth("m@foro.cl", "MODERADOR"))).isFalse();
        assertThat(actual.puedeModerar(Datos.auth("a@foro.cl", "ADMIN"))).isTrue();
        assertThat(actual.puedeModerar(Datos.auth("m@foro.cl", "MODERADOR"))).isTrue();
        assertThat(actual.puedeModerar(Datos.auth("u@foro.cl", "USUARIO"))).isFalse();
        assertThat(actual.puedeModerar(null)).isFalse();
    }

    @Test
    void detailsServiceCargaElUsuarioConSuRol() {
        when(repo.findByEmailIgnoreCase("mod@foro.cl")).thenReturn(Optional.of(Datos.usuario(2L, "mod@foro.cl", "moderador")));
        UserDetails d = new UsuarioDetailsService(repo).loadUserByUsername("mod@foro.cl");
        assertThat(d.getAuthorities()).extracting("authority").containsExactly("ROLE_MODERADOR");
    }

    @Test
    void detailsServiceUsuarioInexistente() {
        when(repo.findByEmailIgnoreCase("no@foro.cl")).thenReturn(Optional.empty());
        UsuarioDetailsService service = new UsuarioDetailsService(repo);
        assertThatThrownBy(() -> service.loadUserByUsername("no@foro.cl")).isInstanceOf(UsernameNotFoundException.class);
    }
}
