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
import com.agentesocial.portalrdp.servicio.CheckinService;

/** Registros de llegada (check-ins) del empleado (fase D). */
@Controller
@RequestMapping("/web/llegadas")
public class LlegadasController {

    private final CheckinService checkinService;

    public LlegadasController(CheckinService checkinService) {
        this.checkinService = checkinService;
    }

    @GetMapping
    public String llegadas(@AuthenticationPrincipal PrincipalPortal usuario, Model model) {
        model.addAttribute("vista", checkinService.panel(usuario.getUsuarioId()));
        return "web/llegadas";
    }

    @PostMapping("/registrar")
    public String registrar(@AuthenticationPrincipal PrincipalPortal usuario,
                            @RequestParam(required = false) Double latitud,
                            @RequestParam(required = false) Double longitud,
                            @RequestParam(required = false) Integer precision,
                            @RequestParam(required = false) String nota,
                            RedirectAttributes flash) {
        try {
            checkinService.registrar(usuario.getUsuarioId(), latitud, longitud, precision, nota);
            flash.addFlashAttribute("exito", "Llegada registrada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/llegadas";
    }
}
