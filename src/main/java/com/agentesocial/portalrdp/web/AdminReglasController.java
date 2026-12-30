package com.agentesocial.portalrdp.web;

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
import com.agentesocial.portalrdp.servicio.ReglaVacacionesService;

/** Sección de Reglas de vacaciones (por departamento y por persona). Requiere ONTHECLOCK global. */
@Controller
@RequestMapping("/web/admin/reglas")
public class AdminReglasController {

    private final ReglaVacacionesService reglaService;

    public AdminReglasController(ReglaVacacionesService reglaService) {
        this.reglaService = reglaService;
    }

    @GetMapping
    public String panel(Model model) {
        model.addAttribute("vista", reglaService.vista());
        return "web/admin/reglas";
    }

    @PostMapping("/departamento")
    public String departamento(@RequestParam(required = false) Long departamentoId,
                               @RequestParam(required = false) String esquema,
                               @RequestParam(required = false) String horas,
                               @RequestParam(required = false) String dias,
                               @AuthenticationPrincipal PrincipalPortal actor,
                               RedirectAttributes flash) {
        try {
            reglaService.guardarDepartamento(departamentoId, esquema, horas, dias, actor.getUsuarioId());
            flash.addFlashAttribute("exito", "Regla del departamento guardada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/reglas";
    }

    @PostMapping("/usuario")
    public String usuario(@RequestParam(required = false) Long usuarioId,
                          @RequestParam(required = false) String esquema,
                          @RequestParam(required = false) String horas,
                          @RequestParam(required = false) String dias,
                          @AuthenticationPrincipal PrincipalPortal actor,
                          RedirectAttributes flash) {
        try {
            reglaService.guardarUsuario(usuarioId, esquema, horas, dias, actor.getUsuarioId());
            flash.addFlashAttribute("exito", "Regla de la persona guardada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/reglas";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, RedirectAttributes flash) {
        reglaService.eliminar(id);
        flash.addFlashAttribute("exito", "Regla eliminada.");
        return "redirect:/web/admin/reglas";
    }
}
