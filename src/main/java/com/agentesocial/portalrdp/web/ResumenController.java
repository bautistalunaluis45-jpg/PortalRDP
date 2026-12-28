package com.agentesocial.portalrdp.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.agentesocial.portalrdp.dominio.Modulo;
import com.agentesocial.portalrdp.seguridad.PrincipalPortal;
import com.agentesocial.portalrdp.servicio.ResumenService;
import com.agentesocial.portalrdp.servicio.UsuarioService;

/** Panel "Resumen en vivo". Admin y manager global ven todo; el manager de departamento, solo su depto. */
@Controller
public class ResumenController {

    private final ResumenService resumenService;
    private final UsuarioService usuarioService;

    public ResumenController(ResumenService resumenService, UsuarioService usuarioService) {
        this.resumenService = resumenService;
        this.usuarioService = usuarioService;
    }

    @GetMapping("/web/resumen")
    public String resumen(@AuthenticationPrincipal PrincipalPortal usuario, Model model) {
        String departamento = usuario.soloDeptoEn(Modulo.ACCESO_REMOTO)
                ? usuarioService.departamentoNombreDe(usuario.getUsuarioId())
                : null;
        model.addAttribute("r", resumenService.enVivo(departamento));
        return "web/resumen";
    }
}
