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
import com.agentesocial.portalrdp.servicio.ContactoService;

/** Apartado "Contactos": datos de contacto y pago de cada empleado. Requiere ONTHECLOCK global. */
@Controller
@RequestMapping("/web/admin/contactos")
public class AdminContactosController {

    private final ContactoService contactoService;

    public AdminContactosController(ContactoService contactoService) {
        this.contactoService = contactoService;
    }

    @GetMapping
    public String panel(Model model) {
        model.addAttribute("filas", contactoService.listar());
        return "web/admin/contactos";
    }

    @GetMapping("/{empleadoId}")
    public String editar(@PathVariable Long empleadoId, Model model) {
        model.addAttribute("detalle", contactoService.detalle(empleadoId));
        return "web/admin/contacto-editar";
    }

    @PostMapping("/{empleadoId}")
    public String guardar(@PathVariable Long empleadoId,
                          @RequestParam(required = false) String pais,
                          @RequestParam(required = false) String nombreLegal,
                          @RequestParam(required = false) String apellido,
                          @RequestParam(required = false) String numeroCuenta,
                          @RequestParam(required = false) String direccion,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate cumpleanos,
                          @RequestParam(required = false) String infoPago,
                          @AuthenticationPrincipal PrincipalPortal actor,
                          RedirectAttributes flash) {
        try {
            contactoService.guardar(empleadoId, pais, nombreLegal, apellido, numeroCuenta,
                    direccion, cumpleanos, infoPago, actor.getUsuarioId());
            flash.addFlashAttribute("exito", "Datos de contacto guardados.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/contactos";
    }
}
