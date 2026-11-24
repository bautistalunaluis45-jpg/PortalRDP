package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import com.agentesocial.portalrdp.dominio.Departamento;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.ReporteDiario;
import com.agentesocial.portalrdp.dominio.RevisionReporte;
import com.agentesocial.portalrdp.dominio.Rol;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.infraestructura.SanitizadorHtml;
import com.agentesocial.portalrdp.repositorio.ReporteDiarioRepository;
import com.agentesocial.portalrdp.repositorio.RevisionReporteRepository;

@ExtendWith(MockitoExtension.class)
class ReporteAdminServiceTest {

    private static final Instant AHORA = Instant.parse("2026-10-30T18:00:00Z");
    private static final LocalDate HOY = LocalDate.of(2026, 10, 30);

    @Mock
    private ReporteDiarioRepository reporteRepository;
    @Mock
    private RevisionReporteRepository revisionRepository;

    private ReporteAdminService servicio;
    private Empleado empleado;

    @BeforeEach
    void preparar() {
        servicio = new ReporteAdminService(reporteRepository, revisionRepository, new SanitizadorHtml());
        Departamento dep = new Departamento("Soporte", "SOP", null);
        ReflectionTestUtils.setField(dep, "id", 10L);
        Usuario usuario = new Usuario("Ana", "ana@healthcarepi.com", dep, Rol.EMPLEADO);
        ReflectionTestUtils.setField(usuario, "id", 1L);
        empleado = new Empleado(usuario, "America/Mexico_City", LocalDate.of(2026, 1, 1));
        ReflectionTestUtils.setField(empleado, "id", 7L);
    }

    @Test
    void exportarCsvUsaTextoPlanoDeAmbosCampos() {
        ReporteDiario r = new ReporteDiario(empleado, HOY, "<b>linea 1</b>", "<i>plan 1</i>");
        when(reporteRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(r)));

        String csv = servicio.exportarCsv(new FiltroRegistros(null, null, null));

        assertThat(csv).startsWith("Fecha,Empleado,Qué hice hoy,Qué haré mañana\n");
        assertThat(csv).contains("\"Ana\"");
        assertThat(csv).contains("linea 1").doesNotContain("<b>");
        assertThat(csv).contains("plan 1");
    }

    @Test
    void detalleDevuelveHtmlDeAmbosCamposYRevisiones() {
        ReporteDiario r = new ReporteDiario(empleado, HOY, "<b>a</b>", "<i>c</i>");
        ReflectionTestUtils.setField(r, "id", 5L);
        ReflectionTestUtils.setField(r, "actualizadoEn", AHORA);
        RevisionReporte v = new RevisionReporte(r, "<b>a</b>", "<i>c</i>");
        ReflectionTestUtils.setField(v, "guardadoEn", AHORA);
        when(reporteRepository.findById(5L)).thenReturn(Optional.of(r));
        when(revisionRepository.findByReporte_IdOrderByGuardadoEnDesc(5L)).thenReturn(List.of(v));

        ReporteDetalleAdminVista detalle = servicio.detalle(5L);

        assertThat(detalle.hiceHtml()).isEqualTo("<b>a</b>");
        assertThat(detalle.hareHtml()).isEqualTo("<i>c</i>");
        assertThat(detalle.revisiones()).hasSize(1);
        assertThat(detalle.revisiones().get(0).hiceHtml()).isEqualTo("<b>a</b>");
        // El resumen de la cabecera es texto plano, sin etiquetas.
        assertThat(detalle.cabecera().resumen()).isEqualTo("a");
    }
}
