package com.agentesocial.portalrdp.servicio;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.ReporteDiario;
import com.agentesocial.portalrdp.dominio.RevisionReporte;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.SanitizadorHtml;
import com.agentesocial.portalrdp.repositorio.ReporteDiarioRepository;
import com.agentesocial.portalrdp.repositorio.RevisionReporteRepository;

import jakarta.persistence.criteria.Predicate;

/**
 * Administración de reportes diarios: consulta con filtros, detalle con los dos
 * campos (HTML) e historial de versiones, y exportación CSV (texto plano).
 */
@Service
public class ReporteAdminService {

    public static final int TAMANO_PAGINA = 25;
    private static final int TOPE_CSV = 10_000;
    private static final int RESUMEN_MAX = 120;

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ReporteDiarioRepository reporteRepository;
    private final RevisionReporteRepository revisionRepository;
    private final SanitizadorHtml sanitizador;

    public ReporteAdminService(ReporteDiarioRepository reporteRepository,
                               RevisionReporteRepository revisionRepository,
                               SanitizadorHtml sanitizador) {
        this.reporteRepository = reporteRepository;
        this.revisionRepository = revisionRepository;
        this.sanitizador = sanitizador;
    }

    @Transactional(readOnly = true)
    public ResultadoReportes listar(FiltroReportes filtro, int pagina) {
        int p = Math.max(pagina, 0);
        Pageable pageable = PageRequest.of(p, TAMANO_PAGINA, Sort.by(Sort.Direction.DESC, "fechaLaboral"));
        Page<ReporteDiario> page = reporteRepository.findAll(spec(filtro), pageable);

        List<Long> ids = page.getContent().stream().map(ReporteDiario::getId).toList();
        Map<Long, Integer> revisiones = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] fila : revisionRepository.contarPorReporte(ids)) {
                revisiones.put((Long) fila[0], ((Number) fila[1]).intValue());
            }
        }
        List<ReporteAdminVista> filas = new ArrayList<>();
        for (ReporteDiario r : page.getContent()) {
            filas.add(fila(r, revisiones.getOrDefault(r.getId(), 0)));
        }
        return new ResultadoReportes(filas, p, page.getTotalPages(), page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public ReporteDetalleAdminVista detalle(Long reporteId) {
        ReporteDiario r = reporteRepository.findById(reporteId)
                .orElseThrow(() -> new ReglaNegocioException("Reporte no encontrado."));
        ZoneId zona = ZoneId.of(r.getEmpleado().getZonaHoraria());
        List<RevisionVista> revisiones = new ArrayList<>();
        for (RevisionReporte v : revisionRepository.findByReporte_IdOrderByGuardadoEnDesc(reporteId)) {
            revisiones.add(new RevisionVista(FECHA_HORA.format(v.getGuardadoEn().atZone(zona)),
                    v.getContenido(), v.getPlanManana() != null ? v.getPlanManana() : ""));
        }
        return new ReporteDetalleAdminVista(fila(r, revisiones.size()),
                r.getContenido(), r.getPlanManana() != null ? r.getPlanManana() : "", revisiones);
    }

    @Transactional(readOnly = true)
    public String exportarCsv(FiltroReportes filtro) {
        Pageable tope = PageRequest.of(0, TOPE_CSV, Sort.by(Sort.Direction.DESC, "fechaLaboral"));
        List<ReporteDiario> reportes = reporteRepository.findAll(spec(filtro), tope).getContent();
        StringBuilder sb = new StringBuilder("Fecha,Empleado,Qué hizo,Qué hará mañana\n");
        for (ReporteDiario r : reportes) {
            sb.append(csv(FECHA.format(r.getFechaLaboral()))).append(',')
                    .append(csv(r.getEmpleado().getUsuario().getNombre())).append(',')
                    .append(csv(sanitizador.texto(r.getContenido()))).append(',')
                    .append(csv(sanitizador.texto(r.getPlanManana()))).append('\n');
        }
        return sb.toString();
    }

    // --- internos ---

    private Specification<ReporteDiario> spec(FiltroReportes f) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (f.dia() != null) {
                // Selector principal: un solo día.
                ps.add(cb.equal(root.get("fechaLaboral"), f.dia()));
            } else {
                // Modo periodo: rango desde..hasta (cualquiera de los dos opcional).
                if (f.desde() != null) {
                    ps.add(cb.greaterThanOrEqualTo(root.get("fechaLaboral"), f.desde()));
                }
                if (f.hasta() != null) {
                    ps.add(cb.lessThanOrEqualTo(root.get("fechaLaboral"), f.hasta()));
                }
            }
            if (f.departamentoId() != null) {
                ps.add(cb.equal(root.get("empleado").get("usuario").get("departamento").get("id"),
                        f.departamentoId()));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }

    private ReporteAdminVista fila(ReporteDiario r, int numRevisiones) {
        ZoneId zona = ZoneId.of(r.getEmpleado().getZonaHoraria());
        return new ReporteAdminVista(
                r.getId(),
                r.getEmpleado().getUsuario().getNombre(),
                FECHA.format(r.getFechaLaboral()),
                resumir(r.getContenido()),
                FECHA_HORA.format(r.getActualizadoEn().atZone(zona)),
                numRevisiones);
    }

    /** Resumen en texto plano (sin HTML), recortado. */
    private String resumir(String contenido) {
        String t = sanitizador.texto(contenido).strip();
        return t.length() <= RESUMEN_MAX ? t : t.substring(0, RESUMEN_MAX) + "…";
    }

    private static String csv(String valor) {
        // Neutraliza inyección de fórmulas (celda que empieza por = + - @) antes de
        // aplanar saltos de línea y escapar comillas. Ver NominaService.neutralizarFormula.
        String v = valor == null ? "" : NominaService.neutralizarFormula(valor);
        v = v.replace("\"", "\"\"").replaceAll("[\r\n]+", " ");
        return "\"" + v + "\"";
    }
}
