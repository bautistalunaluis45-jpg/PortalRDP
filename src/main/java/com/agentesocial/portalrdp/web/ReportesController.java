package com.agentesocial.portalrdp.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.seguridad.PrincipalPortal;
import com.agentesocial.portalrdp.servicio.ReporteService;

/** Reportes diarios del empleado: escribir/editar el reporte de HOY (dos campos en puntos). */
@Controller
@RequestMapping("/web/reportes")
public class ReportesController {

    private final ReporteService reporteService;

    public ReportesController(ReporteService reporteService) {
        this.reporteService = reporteService;
    }

    @GetMapping
    public String reportes(@AuthenticationPrincipal PrincipalPortal usuario, Model model) {
        model.addAttribute("vista", reporteService.panel(usuario.getUsuarioId()));
        return "web/reportes";
    }

    @PostMapping
    public String guardar(@AuthenticationPrincipal PrincipalPortal usuario,
                          @RequestParam(required = false) String contenido,
                          @RequestParam(required = false) String planManana,
                          RedirectAttributes flash) {
        try {
            reporteService.guardar(usuario.getUsuarioId(), contenido, planManana);
            flash.addFlashAttribute("exito", "Reporte guardado.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/reportes";
    }
}
