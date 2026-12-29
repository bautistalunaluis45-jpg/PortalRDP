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
import com.agentesocial.portalrdp.servicio.AsistenciaAdminService;
import com.agentesocial.portalrdp.servicio.FiltroRegistros;

/** Panel de administracion de asistencia (fase B). Requiere ROLE_ADMIN. */
@Controller
@RequestMapping("/web/admin/asistencia")
public class AdminAsistenciaController {

    private final AsistenciaAdminService servicio;

    public AdminAsistenciaController(AsistenciaAdminService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public String panel(@RequestParam(required = false) Long empleadoId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                        @RequestParam(defaultValue = "0") int pagina,
                        Model model) {
        var roster = servicio.roster();
        model.addAttribute("resumen", servicio.resumen());
        model.addAttribute("enVivo", servicio.enVivo());
        model.addAttribute("roster", roster);
        model.addAttribute("empleados", roster);
        model.addAttribute("registros", servicio.listar(new FiltroRegistros(empleadoId, desde, hasta), pagina));
        model.addAttribute("filtroEmpleadoId", empleadoId);
        model.addAttribute("filtroDesde", desde);
        model.addAttribute("filtroHasta", hasta);
        return "web/admin/asistencia";
    }

    /** Gestión de asistencia de un empleado (nivel 2 del flujo). */
    @GetMapping("/empleado/{id}")
    public String empleado(@PathVariable Long id,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodo,
                           Model model) {
        model.addAttribute("vista", servicio.empleadoAsistencia(id, periodo));
        return "web/admin/asistencia-empleado";
    }

    @GetMapping("/registro/{id}")
    public String registro(@PathVariable Long id, Model model) {
        model.addAttribute("detalle", servicio.detalle(id));
        return "web/admin/asistencia-registro";
    }

    @PostMapping("/empleado/{id}/entrar")
    public String entrar(@PathVariable Long id,
                         @RequestParam(required = false) boolean volver,
                         @AuthenticationPrincipal PrincipalPortal actor,
                         RedirectAttributes flash) {
        try {
            servicio.ficharEntradaEmpleado(id, actor.getUsuarioId(), actor.getCorreo());
            flash.addFlashAttribute("exito", "Entrada registrada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return volver ? "redirect:/web/admin/asistencia/empleado/" + id : "redirect:/web/admin/asistencia";
    }

    @PostMapping("/empleado/{id}/salir")
    public String salir(@PathVariable Long id,
                        @RequestParam(required = false) boolean volver,
                        @AuthenticationPrincipal PrincipalPortal actor,
                        RedirectAttributes flash) {
        try {
            servicio.ficharSalidaEmpleado(id, actor.getUsuarioId(), actor.getCorreo());
            flash.addFlashAttribute("exito", "Salida registrada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return volver ? "redirect:/web/admin/asistencia/empleado/" + id : "redirect:/web/admin/asistencia";
    }

    @PostMapping("/registro-manual")
    public String registroManual(@RequestParam(required = false) Long empleadoId,
                                 @RequestParam(required = false) String entrada,
                                 @RequestParam(required = false) String salida,
                                 @RequestParam(required = false) String motivo,
                                 @AuthenticationPrincipal PrincipalPortal actor,
                                 RedirectAttributes flash) {
        try {
            if (empleadoId == null) {
                throw new ReglaNegocioException("Selecciona un empleado.");
            }
            servicio.registroManual(empleadoId, entrada, salida, motivo, actor.getUsuarioId(), actor.getCorreo());
            flash.addFlashAttribute("exito", "Jornada añadida.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return empleadoId != null
                ? "redirect:/web/admin/asistencia/empleado/" + empleadoId
                : "redirect:/web/admin/asistencia";
    }

    @PostMapping("/registro/{id}/corregir")
    public String corregir(@PathVariable Long id,
                           @RequestParam(required = false) String entrada,
                           @RequestParam(required = false) String salida,
                           @RequestParam(required = false) String motivo,
                           @AuthenticationPrincipal PrincipalPortal actor,
                           RedirectAttributes flash) {
        try {
            servicio.corregir(id, entrada, salida, motivo, actor.getUsuarioId(), actor.getCorreo());
            flash.addFlashAttribute("exito", "Jornada corregida.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/asistencia/registro/" + id;
    }

    @PostMapping("/registro/{id}/ajustar")
    public String ajustar(@PathVariable Long id,
                          @RequestParam(required = false) Double horas,
                          @RequestParam(required = false) String motivo,
                          @AuthenticationPrincipal PrincipalPortal actor,
                          RedirectAttributes flash) {
        try {
            if (horas == null) {
                throw new ReglaNegocioException("Indica cuántas horas sumar o restar.");
            }
            servicio.ajustarHoras(id, horas, motivo, actor.getUsuarioId(), actor.getCorreo());
            flash.addFlashAttribute("exito", "Horas ajustadas.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/asistencia/registro/" + id;
    }

    @PostMapping("/registro/{id}/anular")
    public String anular(@PathVariable Long id,
                         @RequestParam(required = false) String motivo,
                         @AuthenticationPrincipal PrincipalPortal actor,
                         RedirectAttributes flash) {
        try {
            servicio.anular(id, motivo, actor.getUsuarioId(), actor.getCorreo());
            flash.addFlashAttribute("exito", "Jornada anulada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/asistencia/registro/" + id;
    }
}
