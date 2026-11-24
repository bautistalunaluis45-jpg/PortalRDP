package com.agentesocial.portalrdp.web;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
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
import com.agentesocial.portalrdp.servicio.AsistenciaService;

/** Pantalla de asistencia del empleado: fichar entrada y salida (fase A). */
@Controller
@RequestMapping("/web/asistencia")
public class AsistenciaController {

    private final AsistenciaService asistenciaService;

    public AsistenciaController(AsistenciaService asistenciaService) {
        this.asistenciaService = asistenciaService;
    }

    @GetMapping
    public String asistencia(@AuthenticationPrincipal PrincipalPortal usuario,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodo,
                             Model model) {
        model.addAttribute("usuario", usuario);
        model.addAttribute("vista", asistenciaService.estado(usuario.getUsuarioId()));
        model.addAttribute("timesheet", asistenciaService.timesheet(usuario.getUsuarioId(), periodo));
        return "web/asistencia";
    }

    @PostMapping("/entrar")
    public String entrar(@AuthenticationPrincipal PrincipalPortal usuario, RedirectAttributes flash) {
        try {
            asistenciaService.entrar(usuario.getUsuarioId());
            flash.addFlashAttribute("exito", "Entrada registrada. ¡Buena jornada!");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/asistencia";
    }

    @PostMapping("/salir")
    public String salir(@AuthenticationPrincipal PrincipalPortal usuario, RedirectAttributes flash) {
        try {
            asistenciaService.salir(usuario.getUsuarioId());
            flash.addFlashAttribute("exito", "Salida registrada. ¡Hasta pronto!");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/asistencia";
    }
}
