package com.agentesocial.portalrdp.web;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.agentesocial.portalrdp.dominio.TipoTarifa;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.seguridad.PrincipalPortal;
import com.agentesocial.portalrdp.servicio.NominaService;

/** Nómina (fase E): periodos, cálculo, cierre y tarifas. Requiere ROLE_ADMIN. */
@Controller
@RequestMapping("/web/admin/nomina")
public class AdminNominaController {

    private final NominaService nominaService;
    private final Clock reloj;

    public AdminNominaController(NominaService nominaService, Clock reloj) {
        this.nominaService = nominaService;
        this.reloj = reloj;
    }

    @GetMapping
    public String nomina(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                         Model model) {
        LocalDate f = fecha != null ? fecha : LocalDate.now(reloj);
        model.addAttribute("nomina", nominaService.calcular(f));
        return "web/admin/nomina";
    }

    @PostMapping("/cerrar")
    public String cerrar(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                         @AuthenticationPrincipal PrincipalPortal actor,
                         RedirectAttributes flash) {
        try {
            nominaService.cerrar(fecha, actor.getUsuarioId(), actor.getCorreo());
            flash.addFlashAttribute("exito", "Periodo cerrado.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/nomina?fecha=" + fecha;
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        LocalDate f = fecha != null ? fecha : LocalDate.now(reloj);
        byte[] cuerpo = nominaService.exportarCsv(f).getBytes(StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentDispositionFormData("attachment", "nomina.csv");
        return ResponseEntity.ok().headers(headers).body(cuerpo);
    }

    // --- Tarifas ---

    /** Acceso directo desde el menú: lista de empleados para elegir a quién editarle la tarifa. */
    @GetMapping("/tarifas")
    public String rosterTarifas(Model model) {
        model.addAttribute("filas", nominaService.rosterTarifas());
        return "web/admin/tarifas-lista";
    }

    @GetMapping("/empleado/{id}")
    public String tarifas(@PathVariable Long id,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                          Model model) {
        model.addAttribute("vista", nominaService.tarifas(id));
        // Si se llegó desde un periodo de Nómina, el enlace "Volver" regresa a ese periodo.
        model.addAttribute("volverFecha", fecha);
        return "web/admin/tarifas";
    }

    @PostMapping("/empleado/{id}/tarifas")
    public String agregarTarifa(@PathVariable Long id,
                                @RequestParam(required = false) TipoTarifa tipo,
                                @RequestParam(required = false) String monto,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate vigenteDesde,
                                @AuthenticationPrincipal PrincipalPortal actor,
                                RedirectAttributes flash) {
        try {
            nominaService.agregarTarifa(id, tipo, monto, vigenteDesde, actor.getUsuarioId());
            flash.addFlashAttribute("exito", "Tarifa agregada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/nomina/empleado/" + id;
    }

    @PostMapping("/tarifas/{tarifaId}/eliminar")
    public String eliminarTarifa(@PathVariable Long tarifaId,
                                 @RequestParam Long empleadoId,
                                 RedirectAttributes flash) {
        try {
            nominaService.eliminarTarifa(tarifaId);
            flash.addFlashAttribute("exito", "Tarifa eliminada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/nomina/empleado/" + empleadoId;
    }
}
