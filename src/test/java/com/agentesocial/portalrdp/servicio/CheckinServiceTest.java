package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.RegistroLlegadaRepository;
import com.agentesocial.portalrdp.repositorio.SitioTrabajoRepository;

@ExtendWith(MockitoExtension.class)
class CheckinServiceTest {

    private static final Instant AHORA = Instant.parse("2026-10-30T18:00:00Z");
    private static final String ZONA = "America/Mexico_City";

    @Mock
    private EmpleadoService empleadoService;
    @Mock
    private SitioTrabajoRepository sitioRepository;
    @Mock
    private RegistroLlegadaRepository llegadaRepository;

    private PropiedadesAsistencia propiedades;
    private CheckinService servicio;
    private Empleado empleado;

    @BeforeEach
    void preparar() {
        propiedades = new PropiedadesAsistencia();
        propiedades.setZonaHorariaPorDefecto(ZONA);
        servicio = new CheckinService(empleadoService, sitioRepository, llegadaRepository, propiedades,
                Clock.fixed(AHORA, ZoneOffset.UTC));
        Departamento dep = new Departamento("Soporte", "SOP", null);
        ReflectionTestUtils.setField(dep, "id", 10L);
        Usuario usuario = new Usuario("Ana", "ana@healthcarepi.com", dep, Rol.EMPLEADO);
        ReflectionTestUtils.setField(usuario, "id", 1L);
        empleado = new Empleado(usuario, ZONA, LocalDate.of(2026, 1, 1));
        ReflectionTestUtils.setField(empleado, "id", 7L);
        lenient().when(empleadoService.obtener(1L)).thenReturn(empleado);
    }

    private SitioTrabajo sitio(long id, double lat, double lon, int radio) {
        SitioTrabajo s = new SitioTrabajo("Oficina", lat, lon, radio);
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }

    @Test
    void registrarDentroDeZonaGuardaConSitio() {
        when(sitioRepository.findByActivoTrueOrderByNombreAsc())
                .thenReturn(List.of(sitio(3L, 19.0, -99.0, 500)));

        servicio.registrar(1L, 19.0, -99.0, 12, "llegué");

        ArgumentCaptor<RegistroLlegada> captor = ArgumentCaptor.forClass(RegistroLlegada.class);
        verify(llegadaRepository).save(captor.capture());
        assertThat(captor.getValue().getSitioId()).isEqualTo(3L);
        assertThat(captor.getValue().getZonaNombre()).isEqualTo("Oficina");
        assertThat(captor.getValue().getNota()).isEqualTo("llegué");
    }

    @Test
    void registrarFueraDeZonaMarcaFueraSiNoSeExige() {
        when(sitioRepository.findByActivoTrueOrderByNombreAsc())
                .thenReturn(List.of(sitio(3L, 0.0, 0.0, 100)));

        servicio.registrar(1L, 19.0, -99.0, 12, null);

        ArgumentCaptor<RegistroLlegada> captor = ArgumentCaptor.forClass(RegistroLlegada.class);
        verify(llegadaRepository).save(captor.capture());
        assertThat(captor.getValue().getSitioId()).isNull();
        assertThat(captor.getValue().getZonaNombre()).isEqualTo("Fuera de zona");
    }

    @Test
    void registrarFueraDeZonaRechazaCuandoSeExige() {
        propiedades.setExigirSitioEnLlegada(true);
        when(sitioRepository.findByActivoTrueOrderByNombreAsc())
                .thenReturn(List.of(sitio(3L, 0.0, 0.0, 100)));

        assertThatThrownBy(() -> servicio.registrar(1L, 19.0, -99.0, 12, null))
                .isInstanceOf(ReglaNegocioException.class);
        verify(llegadaRepository, never()).save(any());
    }

    @Test
    void registrarSinCoordenadasRechaza() {
        assertThatThrownBy(() -> servicio.registrar(1L, null, -99.0, 12, null))
                .isInstanceOf(ReglaNegocioException.class);
        verify(llegadaRepository, never()).save(any());
    }

    @Test
    void registrarConCheckinsDesactivadosRechaza() {
        propiedades.setPermitirCheckins(false);

        assertThatThrownBy(() -> servicio.registrar(1L, 19.0, -99.0, 12, null))
                .isInstanceOf(ReglaNegocioException.class);
        verify(llegadaRepository, never()).save(any());
    }
}
