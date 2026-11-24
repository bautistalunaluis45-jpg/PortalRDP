package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.agentesocial.portalrdp.dominio.Departamento;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.Rol;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.EmpleadoRepository;
import com.agentesocial.portalrdp.repositorio.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class EmpleadoServiceTest {

    private static final Instant AHORA = Instant.parse("2026-10-30T12:00:00Z");
    private static final String ZONA = "America/Mexico_City";

    @Mock
    private EmpleadoRepository empleadoRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    private EmpleadoService servicio;
    private Usuario usuario;

    @BeforeEach
    void preparar() {
        PropiedadesAsistencia propiedades = new PropiedadesAsistencia();
        propiedades.setZonaHorariaPorDefecto(ZONA);
        servicio = new EmpleadoService(empleadoRepository, usuarioRepository, propiedades,
                Clock.fixed(AHORA, ZoneOffset.UTC));
        Departamento dep = new Departamento("Soporte", "SOP", null);
        ReflectionTestUtils.setField(dep, "id", 10L);
        usuario = new Usuario("Ana", "ana@healthcarepi.com", dep, Rol.EMPLEADO);
        ReflectionTestUtils.setField(usuario, "id", 1L);
    }

    @Test
    void devuelveElEmpleadoExistenteSinCrearlo() {
        Empleado existente = new Empleado(usuario, ZONA, LocalDate.of(2026, 1, 1));
        when(empleadoRepository.findByUsuario_Id(1L)).thenReturn(Optional.of(existente));

        assertThat(servicio.obtener(1L)).isSameAs(existente);
        verify(empleadoRepository, org.mockito.Mockito.never()).save(any());
    }

    @Test
    void provisionaElEmpleadoEnLaPrimeraInteraccion() {
        when(empleadoRepository.findByUsuario_Id(1L)).thenReturn(Optional.empty());
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario));
        when(empleadoRepository.save(any(Empleado.class))).thenAnswer(inv -> inv.getArgument(0));

        Empleado creado = servicio.obtener(1L);

        ArgumentCaptor<Empleado> captor = ArgumentCaptor.forClass(Empleado.class);
        verify(empleadoRepository).save(captor.capture());
        assertThat(captor.getValue().getUsuario()).isSameAs(usuario);
        assertThat(captor.getValue().getZonaHoraria()).isEqualTo(ZONA);
        assertThat(creado).isSameAs(captor.getValue());
    }
}
