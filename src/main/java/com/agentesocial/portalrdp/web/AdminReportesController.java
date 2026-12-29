package com.agentesocial.portalrdp.web;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.servicio.DepartamentoService;
import com.agentesocial.portalrdp.servicio.FiltroReportes;
import com.agentesocial.portalrdp.servicio.ReporteAdminService;

/** Panel de administracion de reportes diarios (fase C). Requiere ROLE_ADMIN. */
@Controller
@RequestMapping("/web/admin/reportes")
public class AdminReportesController {

    private final ReporteAdminService reporteAdminService;
    private final DepartamentoService departamentoService;
    private final PropiedadesAsistencia propiedades;
    private final Clock reloj;

    public AdminReportesController(ReporteAdminService reporteAdminService,
                                   DepartamentoService departamentoService,
                                   PropiedadesAsistencia propiedades,
                                   Clock reloj) {
        this.reporteAdminService = reporteAdminService;
        this.departamentoService = departamentoService;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @GetMapping
    public String panel(@RequestParam(defaultValue = "dia") String modo,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dia,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                        @RequestParam(required = false) Long departamentoId,
                        @RequestParam(defaultValue = "0") int pagina,
                        Model model) {
        boolean periodo = "periodo".equals(modo);
        LocalDate diaEfectivo = periodo ? null : (dia != null ? dia : hoy());
        FiltroReportes filtro = new FiltroReportes(diaEfectivo, desde, hasta, departamentoId);

        model.addAttribute("reportes", reporteAdminService.listar(filtro, pagina));
        model.addAttribute("departamentos", departamentoService.listar());
        model.addAttribute("modo", periodo ? "periodo" : "dia");
        model.addAttribute("filtroDia", diaEfectivo != null ? diaEfectivo : hoy());
        model.addAttribute("filtroDesde", desde);
        model.addAttribute("filtroHasta", hasta);
        model.addAttribute("filtroDepartamentoId", departamentoId);
        return "web/admin/reportes";
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        model.addAttribute("detalle", reporteAdminService.detalle(id));
        return "web/admin/reporte-detalle";
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportar(@RequestParam(defaultValue = "dia") String modo,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dia,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                           @RequestParam(required = false) Long departamentoId) {
        boolean periodo = "periodo".equals(modo);
        LocalDate diaEfectivo = periodo ? null : (dia != null ? dia : hoy());
        String csv = reporteAdminService.exportarCsv(new FiltroReportes(diaEfectivo, desde, hasta, departamentoId));
        byte[] cuerpo = csv.getBytes(StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentDispositionFormData("attachment", "reportes.csv");
        return ResponseEntity.ok().headers(headers).body(cuerpo);
    }

    private LocalDate hoy() {
        return LocalDate.ofInstant(reloj.instant(), ZoneId.of(propiedades.getZonaHorariaPorDefecto()));
    }
}
