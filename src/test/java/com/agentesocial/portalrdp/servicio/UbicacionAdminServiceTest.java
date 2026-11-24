package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.agentesocial.portalrdp.dominio.Departamento;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.RegistroLlegada;
import com.agentesocial.portalrdp.dominio.Rol;
import com.agentesocial.portalrdp.dominio.SitioTrabajo;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.repositorio.RegistroLlegadaRepository;
import com.agentesocial.portalrdp.repositorio.SitioTrabajoRepository;

@ExtendWith(MockitoExtension.class)
class UbicacionAdminServiceTest {

    private static final Instant AHORA = Instant.parse("2026-10-30T18:00:00Z");
    private static final long ACTOR_ID = 99L;
    private static final String ACTOR = "admin@healthcarepi.com";

    @Mock
    private SitioTrabajoRepository sitioRepository;
    @Mock
    private RegistroLlegadaRepository llegadaRepository;
    @Mock
    private AuditoriaService auditoriaService;

    private UbicacionAdminService servicio;
    private Empleado empleado;

    @BeforeEach
    void preparar() {
        servicio = new UbicacionAdminService(sitioRepository, llegadaRepository, auditoriaService,
                Clock.fixed(AHORA, ZoneOffset.UTC));
        Departamento dep = new Departamento("Soporte", "SOP", null);
        ReflectionTestUtils.setField(dep, "id", 10L);
        Usuario usuario = new Usuario("Ana", "ana@healthcarepi.com", dep, Rol.EMPLEADO);
        ReflectionTestUtils.setField(usuario, "id", 1L);
        empleado = new Empleado(usuario, "America/Mexico_City", LocalDate.of(2026, 1, 1));
        ReflectionTestUtils.setField(empleado, "id", 7L);
    }

    private RegistroLlegada llegada(long id) {
        RegistroLlegada l = new RegistroLlegada(empleado, AHORA, LocalDate.of(2026, 10, 30), 19.0, -99.0, 10);
        ReflectionTestUtils.setField(l, "id", id);
        return l;
    }

    @Test
    void crearSitioRechazaRadioInvalido() {
        assertThatThrownBy(() -> servicio.crearSitio("Oficina", 19.0, -99.0, 0))
                .isInstanceOf(ReglaNegocioException.class);
        verify(sitioRepository, never()).save(any());
    }

    @Test
    void crearSitioRechazaCoordenadasInvalidas() {
        assertThatThrownBy(() -> servicio.crearSitio("Oficina", 200.0, -99.0, 100))
                .isInstanceOf(ReglaNegocioException.class);
        verify(sitioRepository, never()).save(any());
    }

    @Test
    void crearSitioValidoGuarda() {
        servicio.crearSitio("  Oficina Centro  ", 19.0, -99.0, 150);
        verify(sitioRepository).save(any(SitioTrabajo.class));
    }

    @Test
    void anularLlegadaMarcaYAudita() {
        RegistroLlegada l = llegada(5L);
        when(llegadaRepository.findById(5L)).thenReturn(Optional.of(l));

        servicio.anularLlegada(5L, "ubicación falsa", ACTOR_ID, ACTOR);

        assertThat(l.estaAnulado()).isTrue();
        assertThat(l.getMotivoAnulacion()).isEqualTo("ubicación falsa");
        verify(auditoriaService).asistenciaLlegadaAnulada(eq(ACTOR_ID), eq(ACTOR), eq(1L), anyString());
    }

    @Test
    void anularLlegadaRechazaSiYaAnulada() {
        RegistroLlegada l = llegada(5L);
        l.anular(AHORA, ACTOR_ID, "ya");
        when(llegadaRepository.findById(5L)).thenReturn(Optional.of(l));

        assertThatThrownBy(() -> servicio.anularLlegada(5L, "otra vez", ACTOR_ID, ACTOR))
                .isInstanceOf(ReglaNegocioException.class);
        verify(llegadaRepository, never()).save(any());
    }
}
