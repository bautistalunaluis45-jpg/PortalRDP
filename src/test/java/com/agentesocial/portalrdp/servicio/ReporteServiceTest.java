package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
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
import com.agentesocial.portalrdp.dominio.ReporteDiario;
import com.agentesocial.portalrdp.dominio.RevisionReporte;
import com.agentesocial.portalrdp.dominio.Rol;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.SanitizadorHtml;
import com.agentesocial.portalrdp.repositorio.ReporteDiarioRepository;
import com.agentesocial.portalrdp.repositorio.RevisionReporteRepository;

@ExtendWith(MockitoExtension.class)
class ReporteServiceTest {

    private static final Instant AHORA = Instant.parse("2026-10-30T18:00:00Z");
    private static final String ZONA = "America/Mexico_City";
    private static final LocalDate HOY = LocalDate.of(2026, 10, 30);

    @Mock
    private EmpleadoService empleadoService;
    @Mock
    private ReporteDiarioRepository reporteRepository;
    @Mock
    private RevisionReporteRepository revisionRepository;

    private ReporteService servicio;
    private Empleado empleado;

    @BeforeEach
    void preparar() {
        servicio = new ReporteService(empleadoService, reporteRepository, revisionRepository,
                new SanitizadorHtml(), Clock.fixed(AHORA, ZoneOffset.UTC));
        Departamento dep = new Departamento("Soporte", "SOP", null);
        ReflectionTestUtils.setField(dep, "id", 10L);
        Usuario usuario = new Usuario("Ana", "ana@healthcarepi.com", dep, Rol.EMPLEADO);
        ReflectionTestUtils.setField(usuario, "id", 1L);
        empleado = new Empleado(usuario, ZONA, LocalDate.of(2026, 1, 1));
        ReflectionTestUtils.setField(empleado, "id", 7L);
        when(empleadoService.obtener(1L)).thenReturn(empleado);
    }

    @Test
    void guardarCreaReporteDeHoyConHtmlYRevision() {
        when(reporteRepository.findByEmpleado_IdAndFechaLaboral(7L, HOY)).thenReturn(Optional.empty());
        when(reporteRepository.save(any(ReporteDiario.class))).thenAnswer(inv -> inv.getArgument(0));

        servicio.guardar(1L, "<b>Terminé</b> el <i>reporte</i>", "<ul><li>Plan</li></ul>");

        ArgumentCaptor<ReporteDiario> captor = ArgumentCaptor.forClass(ReporteDiario.class);
        verify(reporteRepository).save(captor.capture());
        assertThat(captor.getValue().getFechaLaboral()).isEqualTo(HOY);
        assertThat(captor.getValue().getContenido()).contains("<b>Terminé</b>").contains("<i>reporte</i>");
        assertThat(captor.getValue().getPlanManana()).contains("<li>Plan</li>");
        verify(revisionRepository).save(any(RevisionReporte.class));
    }

    @Test
    void guardarEliminaScriptsYEtiquetasPeligrosas() {
        when(reporteRepository.findByEmpleado_IdAndFechaLaboral(7L, HOY)).thenReturn(Optional.empty());
        when(reporteRepository.save(any(ReporteDiario.class))).thenAnswer(inv -> inv.getArgument(0));

        servicio.guardar(1L, "<b>Hola</b><script>alert(1)</script>", null);

        ArgumentCaptor<ReporteDiario> captor = ArgumentCaptor.forClass(ReporteDiario.class);
        verify(reporteRepository).save(captor.capture());
        assertThat(captor.getValue().getContenido()).contains("<b>Hola</b>").doesNotContain("script");
    }

    @Test
    void guardarActualizaElReporteDeHoy() {
        ReporteDiario existente = new ReporteDiario(empleado, HOY, "<p>viejo</p>", null);
        when(reporteRepository.findByEmpleado_IdAndFechaLaboral(7L, HOY)).thenReturn(Optional.of(existente));
        when(reporteRepository.save(any(ReporteDiario.class))).thenAnswer(inv -> inv.getArgument(0));

        servicio.guardar(1L, "<i>nuevo</i>", "   "); // mañana vacío

        assertThat(existente.getContenido()).contains("<i>nuevo</i>");
        assertThat(existente.getPlanManana()).isNull();
    }

    @Test
    void guardarRechazaCuandoHiceHoyNoTieneTexto() {
        assertThatThrownBy(() -> servicio.guardar(1L, "<p><br></p>", "algo"))
                .isInstanceOf(ReglaNegocioException.class);
        verify(reporteRepository, never()).save(any());
    }

    @Test
    void panelDevuelveHtmlYElHistorialExcluyeHoy() {
        ReporteDiario hoyRep = new ReporteDiario(empleado, HOY, "<b>a</b>", "<i>c</i>");
        ReporteDiario ayerRep = new ReporteDiario(empleado, HOY.minusDays(1), "<u>ayer</u>", null);
        ReflectionTestUtils.setField(ayerRep, "actualizadoEn", AHORA);
        when(reporteRepository.findByEmpleado_IdAndFechaLaboral(7L, HOY)).thenReturn(Optional.of(hoyRep));
        when(reporteRepository.findByEmpleado_IdOrderByFechaLaboralDesc(7L))
                .thenReturn(List.of(hoyRep, ayerRep));

        ReportesVista vista = servicio.panel(1L);

        assertThat(vista.hoyHiceHtml()).isEqualTo("<b>a</b>");
        assertThat(vista.hoyHareHtml()).isEqualTo("<i>c</i>");
        assertThat(vista.historial()).hasSize(1);
        assertThat(vista.historial().get(0).hiceHtml()).isEqualTo("<u>ayer</u>");
    }
}
