package com.agentesocial.portalrdp.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.agentesocial.portalrdp.dominio.Rol;
import com.agentesocial.portalrdp.dominio.TipoLanzamiento;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.seguridad.PrincipalPortal;
import com.agentesocial.portalrdp.servicio.ComputadoraAdminVista;
import com.agentesocial.portalrdp.servicio.ComputadoraService;
import com.agentesocial.portalrdp.servicio.EmisionLanzamiento;
import com.agentesocial.portalrdp.servicio.LanzamientoService;
import com.agentesocial.portalrdp.servicio.OrdenAgenteService;
import com.agentesocial.portalrdp.servicio.UsuarioService;
import com.agentesocial.portalrdp.servicio.VisibilidadService;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Vista operativa del manager. El manager GLOBAL ve y opera las PCs de todos los
 * departamentos; el manager de DEPARTAMENTO, solo las de su departamento. Operación
 * (conectar / shadow / desconectar), sin CRUD. Requiere ROLE_MANAGER/MANAGER_DEPTO/ADMIN.
 */
@Controller
@RequestMapping("/web/manager/computadoras")
public class ManagerComputadorasController {

    private final ComputadoraService computadoraService;
    private final LanzamientoService lanzamientoService;
    private final OrdenAgenteService ordenAgenteService;
    private final UsuarioService usuarioService;
    private final VisibilidadService visibilidadService;

    public ManagerComputadorasController(ComputadoraService computadoraService,
                                         LanzamientoService lanzamientoService,
                                         OrdenAgenteService ordenAgenteService,
                                         UsuarioService usuarioService,
                                         VisibilidadService visibilidadService) {
        this.computadoraService = computadoraService;
        this.lanzamientoService = lanzamientoService;
        this.ordenAgenteService = ordenAgenteService;
        this.usuarioService = usuarioService;
        this.visibilidadService = visibilidadService;
    }

    @GetMapping
    public String listar(@AuthenticationPrincipal PrincipalPortal actor, Model model) {
        String depto = departamentoAcotado(actor);
        Set<Long> temporales = depto == null ? Set.of()
                : visibilidadService.idsConAccesoTemporal(actor.getUsuarioId());
        List<ComputadoraAdminVista> activas = computadoraService.listar().stream()
                .filter(ComputadoraAdminVista::activa)
                .filter(c -> depto == null || depto.equals(c.departamentoNombre()) || temporales.contains(c.id()))
                .toList();

        Map<String, List<ComputadoraAdminVista>> grupos = new TreeMap<>();
        for (ComputadoraAdminVista c : activas) {
            grupos.computeIfAbsent(c.departamentoNombre(), k -> new ArrayList<>()).add(c);
        }

        model.addAttribute("grupos", grupos);
        model.addAttribute("total", activas.size());
        model.addAttribute("libres", activas.stream().filter(ComputadoraAdminVista::esLibre).count());
        model.addAttribute("ocupadas", activas.stream().filter(ComputadoraAdminVista::esOcupada).count());
        model.addAttribute("sinConexion", activas.stream().filter(ComputadoraAdminVista::esSinConexion).count());
        return "web/manager/computadoras";
    }

    @PostMapping("/{id}/conectar")
    public String conectar(@PathVariable Long id, @AuthenticationPrincipal PrincipalPortal actor,
                           HttpServletRequest http, Model model) {
        if (fueraDeAlcance(actor, id)) {
            model.addAttribute("emision", EmisionLanzamiento.rechazo("No puedes operar computadoras de otro departamento."));
            return "web/lanzar";
        }
        model.addAttribute("emision", lanzamientoService.emitir(actor.getUsuarioId(), actor.getCorreo(),
                actor.getRol(), id, TipoLanzamiento.CONECTAR, http.getRemoteAddr()));
        return "web/lanzar";
    }

    @PostMapping("/{id}/shadow")
    public String shadow(@PathVariable Long id, @AuthenticationPrincipal PrincipalPortal actor,
                         HttpServletRequest http, Model model) {
        if (fueraDeAlcance(actor, id)) {
            model.addAttribute("emision", EmisionLanzamiento.rechazo("No puedes operar computadoras de otro departamento."));
            return "web/lanzar";
        }
        model.addAttribute("emision", lanzamientoService.emitir(actor.getUsuarioId(), actor.getCorreo(),
                actor.getRol(), id, TipoLanzamiento.SHADOW, http.getRemoteAddr()));
        return "web/lanzar";
    }

    @PostMapping("/{id}/desconectar")
    public String desconectar(@PathVariable Long id, @AuthenticationPrincipal PrincipalPortal actor, Model model) {
        if (fueraDeAlcance(actor, id)) {
            model.addAttribute("error", "No puedes operar computadoras de otro departamento.");
            return "web/orden-enviada";
        }
        try {
            model.addAttribute("orden",
                    ordenAgenteService.ordenarDesconectar(actor.getUsuarioId(), actor.getCorreo(), id));
        } catch (ReglaNegocioException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "web/orden-enviada";
    }

    /** Departamento al que está acotado el actor, o null si ve todo (manager global / admin). */
    private String departamentoAcotado(PrincipalPortal actor) {
        return actor.getRol() == Rol.MANAGER_DEPTO
                ? usuarioService.departamentoNombreDe(actor.getUsuarioId())
                : null;
    }

    /**
     * True si el actor es manager de depto y la PC objetivo NO es de su departamento
     * NI tiene un acceso temporal vigente sobre ella.
     */
    private boolean fueraDeAlcance(PrincipalPortal actor, Long computadoraId) {
        String depto = departamentoAcotado(actor);
        if (depto == null) {
            return false;
        }
        if (visibilidadService.idsConAccesoTemporal(actor.getUsuarioId()).contains(computadoraId)) {
            return false;
        }
        return computadoraService.listar().stream()
                .filter(c -> c.id().equals(computadoraId))
                .findFirst()
                .map(c -> !depto.equals(c.departamentoNombre()))
                .orElse(true);
    }
}
