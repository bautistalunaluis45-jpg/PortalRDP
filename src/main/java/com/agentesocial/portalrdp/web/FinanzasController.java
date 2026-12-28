package com.agentesocial.portalrdp.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.agentesocial.portalrdp.seguridad.PrincipalPortal;
import com.agentesocial.portalrdp.servicio.AnalisisService;
import com.agentesocial.portalrdp.servicio.FinanzasService;

/**
 * Módulo Finanzas (solo administración global): resumen del gasto de la empresa y
 * analítica de mano de obra. Lee de OnTheClock y de Suscripciones. La autorización
 * de ruta la impone AutorizacionWeb.
 */
@Controller
@RequestMapping("/web/finanzas")
public class FinanzasController {

    private final FinanzasService finanzasService;
    private final AnalisisService analisisService;

    public FinanzasController(FinanzasService finanzasService, AnalisisService analisisService) {
        this.finanzasService = finanzasService;
        this.analisisService = analisisService;
    }

    @GetMapping
    public String inicio() {
        return "redirect:/web/finanzas/resumen";
    }

    @GetMapping("/resumen")
    public String resumen(@AuthenticationPrincipal PrincipalPortal usuario, Model model) {
        model.addAttribute("usuario", usuario);
        model.addAttribute("vista", finanzasService.resumen());
        return "web/finanzas/resumen";
    }

    @GetMapping("/mano-obra")
    public String manoObra(@AuthenticationPrincipal PrincipalPortal usuario,
                           @RequestParam(required = false) Integer anio,
                           @RequestParam(required = false) Integer q,
                           Model model) {
        model.addAttribute("usuario", usuario);
        model.addAttribute("vista", analisisService.analizar(anio, q));
        return "web/finanzas/mano-obra";
    }
}
