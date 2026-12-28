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
import com.agentesocial.portalrdp.servicio.RecompensaService;

/**
 * Administracion de recompensas (OnTheClock): configurar la regla (horas trabajadas
 * por cada hora de vacaciones), ver el saldo de cada empleado y aplicar ajustes.
 */
@Controller
@RequestMapping("/web/admin/recompensas")
public class AdminRecompensasController {

    private final RecompensaService recompensaService;

    public AdminRecompensasController(RecompensaService recompensaService) {
        this.recompensaService = recompensaService;
    }

    @GetMapping
    public String recompensas(@AuthenticationPrincipal PrincipalPortal usuario, Model model) {
        model.addAttribute("usuario", usuario);
        model.addAttribute("config", recompensaService.configVista());
        model.addAttribute("saldos", recompensaService.saldos());
        return "web/admin/recompensas";
    }

    @PostMapping("/config")
    public String config(@AuthenticationPrincipal PrincipalPortal usuario,
                         @RequestParam(required = false) String horas,
                         @RequestParam(required = false, defaultValue = "false") boolean activo,
                         RedirectAttributes flash) {
        try {
            recompensaService.actualizarConfig(horas, activo, usuario.getUsuarioId());
            flash.addFlashAttribute("exito", "Regla de recompensas actualizada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/recompensas";
    }

    @PostMapping("/ajuste")
    public String ajuste(@AuthenticationPrincipal PrincipalPortal usuario,
                         @RequestParam Long empleadoId,
                         @RequestParam(required = false) String horas,
                         @RequestParam(required = false) String nota,
                         RedirectAttributes flash) {
        try {
            recompensaService.ajuste(empleadoId, horas, nota, usuario.getUsuarioId());
            flash.addFlashAttribute("exito", "Ajuste aplicado al saldo del empleado.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/recompensas";
    }
}
