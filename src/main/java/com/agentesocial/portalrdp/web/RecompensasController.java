package com.agentesocial.portalrdp.web;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.seguridad.PrincipalPortal;
import com.agentesocial.portalrdp.servicio.RecompensaService;

/**
 * Banco de vacaciones del empleado: ver saldo y progreso, canjear horas en el dia
 * que quiera (fraccionable) y cancelar un canje para recuperarlas (fase recompensas).
 */
@Controller
@RequestMapping("/web/recompensas")
public class RecompensasController {

    private final RecompensaService recompensaService;

    public RecompensasController(RecompensaService recompensaService) {
        this.recompensaService = recompensaService;
    }

    @GetMapping
    public String recompensas(@AuthenticationPrincipal PrincipalPortal usuario, Model model) {
        model.addAttribute("usuario", usuario);
        model.addAttribute("vista", recompensaService.saldo(usuario.getUsuarioId()));
        return "web/recompensas";
    }

    @PostMapping("/canjear")
    public String canjear(@AuthenticationPrincipal PrincipalPortal usuario,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                          @RequestParam(required = false) String horas,
                          @RequestParam(required = false) String nota,
                          RedirectAttributes flash) {
        try {
            recompensaService.canjear(usuario.getUsuarioId(), fecha, horas, nota);
            flash.addFlashAttribute("exito", "Vacaciones agregadas. El saldo se actualizo.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/recompensas";
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@AuthenticationPrincipal PrincipalPortal usuario,
                           @PathVariable Long id, RedirectAttributes flash) {
        try {
            recompensaService.anularCanje(usuario.getUsuarioId(), id);
            flash.addFlashAttribute("exito", "Canje cancelado. Recuperaste las horas en tu saldo.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/recompensas";
    }
}
