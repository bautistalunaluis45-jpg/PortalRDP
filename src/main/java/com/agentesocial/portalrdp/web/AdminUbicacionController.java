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
import com.agentesocial.portalrdp.servicio.UbicacionAdminService;

/** Administracion de ubicacion (fase D): zonas de trabajo y llegadas. Requiere ROLE_ADMIN. */
@Controller
@RequestMapping("/web/admin/ubicacion")
public class AdminUbicacionController {

    private final UbicacionAdminService ubicacionService;
    private final AsistenciaAdminService asistenciaAdminService;

    public AdminUbicacionController(UbicacionAdminService ubicacionService,
                                    AsistenciaAdminService asistenciaAdminService) {
        this.ubicacionService = ubicacionService;
        this.asistenciaAdminService = asistenciaAdminService;
    }

    @GetMapping
    public String panel(@RequestParam(required = false) Long empleadoId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                        Model model) {
        model.addAttribute("sitios", ubicacionService.listarSitios());
        model.addAttribute("llegadas", ubicacionService.listarLlegadas(new FiltroRegistros(empleadoId, desde, hasta)));
        model.addAttribute("empleados", asistenciaAdminService.roster());
        model.addAttribute("filtroEmpleadoId", empleadoId);
        model.addAttribute("filtroDesde", desde);
        model.addAttribute("filtroHasta", hasta);
        return "web/admin/ubicacion";
    }

    @PostMapping("/sitios")
    public String crearSitio(@RequestParam(required = false) String nombre,
                             @RequestParam(required = false) Double latitud,
                             @RequestParam(required = false) Double longitud,
                             @RequestParam(required = false) Integer radioM,
                             RedirectAttributes flash) {
        try {
            ubicacionService.crearSitio(nombre, latitud, longitud, radioM);
            flash.addFlashAttribute("exito", "Zona creada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/ubicacion";
    }

    @PostMapping("/sitios/{id}")
    public String actualizarSitio(@PathVariable Long id,
                                  @RequestParam(required = false) String nombre,
                                  @RequestParam(required = false) Double latitud,
                                  @RequestParam(required = false) Double longitud,
                                  @RequestParam(required = false) Integer radioM,
                                  @RequestParam(defaultValue = "false") boolean activo,
                                  RedirectAttributes flash) {
        try {
            ubicacionService.actualizarSitio(id, nombre, latitud, longitud, radioM, activo);
            flash.addFlashAttribute("exito", "Zona actualizada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/ubicacion";
    }

    @PostMapping("/llegadas/{id}/anular")
    public String anularLlegada(@PathVariable Long id,
                                @RequestParam(required = false) String motivo,
                                @AuthenticationPrincipal PrincipalPortal actor,
                                RedirectAttributes flash) {
        try {
            ubicacionService.anularLlegada(id, motivo, actor.getUsuarioId(), actor.getCorreo());
            flash.addFlashAttribute("exito", "Llegada anulada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/ubicacion";
    }
}
