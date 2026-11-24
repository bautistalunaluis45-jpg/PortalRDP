package com.agentesocial.portalrdp.web;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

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

import com.agentesocial.portalrdp.servicio.AsistenciaAdminService;
import com.agentesocial.portalrdp.servicio.FiltroRegistros;
import com.agentesocial.portalrdp.servicio.ReporteAdminService;

/** Panel de administracion de reportes diarios (fase C). Requiere ROLE_ADMIN. */
@Controller
@RequestMapping("/web/admin/reportes")
public class AdminReportesController {

    private final ReporteAdminService reporteAdminService;
    private final AsistenciaAdminService asistenciaAdminService;

    public AdminReportesController(ReporteAdminService reporteAdminService,
                                   AsistenciaAdminService asistenciaAdminService) {
        this.reporteAdminService = reporteAdminService;
        this.asistenciaAdminService = asistenciaAdminService;
    }

    @GetMapping
    public String panel(@RequestParam(required = false) Long empleadoId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                        @RequestParam(defaultValue = "0") int pagina,
                        Model model) {
        model.addAttribute("reportes", reporteAdminService.listar(new FiltroRegistros(empleadoId, desde, hasta), pagina));
        model.addAttribute("empleados", asistenciaAdminService.roster());
        model.addAttribute("filtroEmpleadoId", empleadoId);
        model.addAttribute("filtroDesde", desde);
        model.addAttribute("filtroHasta", hasta);
        return "web/admin/reportes";
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        model.addAttribute("detalle", reporteAdminService.detalle(id));
        return "web/admin/reporte-detalle";
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportar(@RequestParam(required = false) Long empleadoId,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        String csv = reporteAdminService.exportarCsv(new FiltroRegistros(empleadoId, desde, hasta));
        byte[] cuerpo = csv.getBytes(StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentDispositionFormData("attachment", "reportes.csv");
        return ResponseEntity.ok().headers(headers).body(cuerpo);
    }
}
