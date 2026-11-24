package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.ReporteDiario;
import com.agentesocial.portalrdp.dominio.RevisionReporte;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.SanitizadorHtml;
import com.agentesocial.portalrdp.repositorio.ReporteDiarioRepository;
import com.agentesocial.portalrdp.repositorio.RevisionReporteRepository;

/**
 * Reportes diarios del empleado. Cada reporte tiene dos campos con formato enriquecido
 * (HTML saneado): "qué hice hoy" (obligatorio) y "qué haré mañana" (opcional). Solo se
 * puede crear o editar el reporte del DÍA ACTUAL; los días anteriores quedan de lectura.
 */
@Service
public class ReporteService {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Locale ES = new Locale("es");
    private static final int MAX_HTML = 20000;

    private final EmpleadoService empleadoService;
    private final ReporteDiarioRepository reporteRepository;
    private final RevisionReporteRepository revisionRepository;
    private final SanitizadorHtml sanitizador;
    private final Clock reloj;

    public ReporteService(EmpleadoService empleadoService,
                          ReporteDiarioRepository reporteRepository,
                          RevisionReporteRepository revisionRepository,
                          SanitizadorHtml sanitizador,
                          Clock reloj) {
        this.empleadoService = empleadoService;
        this.reporteRepository = reporteRepository;
        this.revisionRepository = revisionRepository;
        this.sanitizador = sanitizador;
        this.reloj = reloj;
    }

    @Transactional
    public ReportesVista panel(Long usuarioId) {
        Empleado empleado = empleadoService.obtener(usuarioId);
        ZoneId zona = ZoneId.of(empleado.getZonaHoraria());
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), zona);

        ReporteDiario deHoy = reporteRepository.findByEmpleado_IdAndFechaLaboral(empleado.getId(), hoy).orElse(null);
        String hoyHice = deHoy != null ? deHoy.getContenido() : "";
        String hoyHare = deHoy != null && deHoy.getPlanManana() != null ? deHoy.getPlanManana() : "";

        List<ReporteVista> historial = reporteRepository.findByEmpleado_IdOrderByFechaLaboralDesc(empleado.getId())
                .stream()
                .filter(r -> !r.getFechaLaboral().equals(hoy))
                .map(r -> toVista(r, zona))
                .toList();

        return new ReportesVista(diaConFecha(hoy), hoyHice, hoyHare, historial);
    }

    /**
     * Guarda (crea o actualiza) el reporte de HOY. El HTML se sanea. "qué hice hoy" es
     * obligatorio (debe tener texto); "qué haré mañana" es opcional. Solo el día actual.
     */
    @Transactional
    public void guardar(Long usuarioId, String contenido, String planManana) {
        Empleado empleado = empleadoService.obtener(usuarioId);
        ZoneId zona = ZoneId.of(empleado.getZonaHoraria());
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), zona);

        String hiceHtml = sanitizador.limpiar(contenido);
        if (sanitizador.texto(hiceHtml).isBlank()) {
            throw new ReglaNegocioException("El reporte «¿Qué hice hoy?» es obligatorio.");
        }
        String limpioHare = sanitizador.limpiar(planManana);
        String hareHtml = sanitizador.texto(limpioHare).isBlank() ? null : limpioHare;
        if (hiceHtml.length() > MAX_HTML || (hareHtml != null && hareHtml.length() > MAX_HTML)) {
            throw new ReglaNegocioException("El reporte es demasiado largo.");
        }

        ReporteDiario reporte = reporteRepository.findByEmpleado_IdAndFechaLaboral(empleado.getId(), hoy)
                .orElse(null);
        if (reporte == null) {
            reporte = new ReporteDiario(empleado, hoy, hiceHtml, hareHtml);
        } else {
            reporte.setContenido(hiceHtml);
            reporte.setPlanManana(hareHtml);
        }
        reporte = reporteRepository.save(reporte);
        revisionRepository.save(new RevisionReporte(reporte, hiceHtml, hareHtml));
    }

    private ReporteVista toVista(ReporteDiario r, ZoneId zona) {
        return new ReporteVista(
                FECHA.format(r.getFechaLaboral()),
                r.getContenido(),
                r.getPlanManana() != null ? r.getPlanManana() : "",
                FECHA_HORA.format(r.getActualizadoEn().atZone(zona)),
                r.fueEditado());
    }

    private static String diaConFecha(LocalDate fecha) {
        String d = fecha.getDayOfWeek().getDisplayName(TextStyle.FULL, ES);
        return d.substring(0, 1).toUpperCase(ES) + d.substring(1) + " " + FECHA.format(fecha);
    }
}
