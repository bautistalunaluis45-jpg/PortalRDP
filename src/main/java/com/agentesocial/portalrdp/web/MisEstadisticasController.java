package com.agentesocial.portalrdp.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.agentesocial.portalrdp.seguridad.PrincipalPortal;
import com.agentesocial.portalrdp.servicio.AnalisisPersonalService;

/**
 * Pantalla "Mis estadísticas" del empleado: sus horas e ingreso bruto estimado por
 * año/trimestre, el periodo de nómina en curso y su saldo de vacaciones. Versión
 * individual de la analítica de mano de obra. La autorización de ruta la impone
 * AutorizacionWeb (ONTHECLOCK:EMPLEADO).
 */
@Controller
@RequestMapping("/web/mis-estadisticas")
public class MisEstadisticasController {

    private final AnalisisPersonalService analisisPersonalService;

    public MisEstadisticasController(AnalisisPersonalService analisisPersonalService) {
        this.analisisPersonalService = analisisPersonalService;
    }

    @GetMapping
    public String misEstadisticas(@AuthenticationPrincipal PrincipalPortal usuario,
                                  @RequestParam(required = false) Integer anio,
                                  @RequestParam(required = false) Integer q,
                                  Model model) {
        model.addAttribute("usuario", usuario);
        model.addAttribute("vista", analisisPersonalService.miAnalisis(usuario.getUsuarioId(), anio, q));
        return "web/mis-estadisticas";
    }
}
