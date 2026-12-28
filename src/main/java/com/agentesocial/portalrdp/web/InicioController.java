package com.agentesocial.portalrdp.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import com.agentesocial.portalrdp.dominio.Modulo;
import com.agentesocial.portalrdp.seguridad.PrincipalPortal;

/** Entrada del portal. Aterriza en la primera pantalla según los accesos del usuario. */
@Controller
public class InicioController {

    @GetMapping({"/", "/web/"})
    public String raiz(@AuthenticationPrincipal PrincipalPortal usuario) {
        if (usuario == null) {
            return "redirect:/web/ayuda";
        }
        // Administración primero (la función más alta que tenga), luego uso de empleado.
        if (usuario.esAdminDe(Modulo.PORTAL)) {
            return "redirect:/web/admin/departamentos";
        }
        if (usuario.esAdminDe(Modulo.ACCESO_REMOTO)) {
            return "redirect:/web/manager/computadoras";
        }
        if (usuario.esAdminDe(Modulo.ONTHECLOCK)) {
            return "redirect:/web/admin/asistencia";
        }
        if (usuario.tieneModulo(Modulo.ACCESO_REMOTO)) {
            return "redirect:/web/mis-computadoras";
        }
        if (usuario.tieneModulo(Modulo.ONTHECLOCK)) {
            return "redirect:/web/asistencia";
        }
        // Sin módulos asignados: solo la ayuda.
        return "redirect:/web/ayuda";
    }
}
