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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.agentesocial.portalrdp.dominio.Modulo;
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

    // Conectar / shadow / desconectar siguen POST-Redirect-GET: el POST deja la emisión u
    // orden en flash y redirige a una pantalla GET. Así la URL de la barra nunca es una ruta
    // solo-POST y una recarga ya no provoca un 405 (whitelabel).

    @PostMapping("/{id}/conectar")
    public String conectar(@PathVariable Long id, @AuthenticationPrincipal PrincipalPortal actor,
                           HttpServletRequest http, RedirectAttributes flash) {
        if (fueraDeAlcance(actor, id)) {
            flash.addFlashAttribute("emision", EmisionLanzamiento.rechazo("No puedes operar computadoras de otro departamento."));
        } else {
            flash.addFlashAttribute("emision", lanzamientoService.emitir(actor.getUsuarioId(), actor.getCorreo(),
                    false, id, TipoLanzamiento.CONECTAR, http.getRemoteAddr()));
        }
        return "redirect:/web/manager/computadoras/" + id + "/lanzar";
    }

    @PostMapping("/{id}/shadow")
    public String shadow(@PathVariable Long id, @AuthenticationPrincipal PrincipalPortal actor,
                         HttpServletRequest http, RedirectAttributes flash) {
        if (fueraDeAlcance(actor, id)) {
            flash.addFlashAttribute("emision", EmisionLanzamiento.rechazo("No puedes operar computadoras de otro departamento."));
        } else {
            flash.addFlashAttribute("emision", lanzamientoService.emitir(actor.getUsuarioId(), actor.getCorreo(),
                    false, id, TipoLanzamiento.SHADOW, http.getRemoteAddr()));
        }
        return "redirect:/web/manager/computadoras/" + id + "/lanzar";
    }

    @GetMapping("/{id}/lanzar")
    public String lanzar(Model model) {
        if (!model.containsAttribute("emision")) {
            return "redirect:/web/manager/computadoras";
        }
        return "web/lanzar";
    }

    @PostMapping("/{id}/desconectar")
    public String desconectar(@PathVariable Long id, @AuthenticationPrincipal PrincipalPortal actor, RedirectAttributes flash) {
        if (fueraDeAlcance(actor, id)) {
            flash.addFlashAttribute("error", "No puedes operar computadoras de otro departamento.");
        } else {
            try {
                flash.addFlashAttribute("orden",
                        ordenAgenteService.ordenarDesconectar(actor.getUsuarioId(), actor.getCorreo(), id));
            } catch (ReglaNegocioException e) {
                flash.addFlashAttribute("error", e.getMessage());
            }
        }
        return "redirect:/web/manager/computadoras/" + id + "/orden-enviada";
    }

    @GetMapping("/{id}/orden-enviada")
    public String ordenEnviada(Model model) {
        if (!model.containsAttribute("orden") && !model.containsAttribute("error")) {
            return "redirect:/web/manager/computadoras";
        }
        return "web/orden-enviada";
    }

    /** Departamento al que está acotado el actor, o null si ve todo (admin global de acceso remoto). */
    private String departamentoAcotado(PrincipalPortal actor) {
        return actor.soloDeptoEn(Modulo.ACCESO_REMOTO)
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
