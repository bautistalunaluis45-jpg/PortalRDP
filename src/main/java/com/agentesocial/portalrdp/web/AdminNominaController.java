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
import com.agentesocial.portalrdp.servicio.AsistenciaAdminService;
import com.agentesocial.portalrdp.servicio.DepartamentoService;
import com.agentesocial.portalrdp.servicio.FilaNominaVista;
import com.agentesocial.portalrdp.servicio.NominaService;
import com.agentesocial.portalrdp.servicio.PeriodoNomina;
import com.agentesocial.portalrdp.servicio.VerificacionNominaService;

/** Nómina (fase E): periodos, cálculo, cierre y tarifas. Requiere ROLE_ADMIN. */
@Controller
@RequestMapping("/web/admin/nomina")
public class AdminNominaController {

    private final NominaService nominaService;
    private final AsistenciaAdminService asistenciaAdminService;
    private final VerificacionNominaService verificacionService;
    private final DepartamentoService departamentoService;
    private final Clock reloj;

    public AdminNominaController(NominaService nominaService,
                                 AsistenciaAdminService asistenciaAdminService,
                                 VerificacionNominaService verificacionService,
                                 DepartamentoService departamentoService,
                                 Clock reloj) {
        this.nominaService = nominaService;
        this.asistenciaAdminService = asistenciaAdminService;
        this.verificacionService = verificacionService;
        this.departamentoService = departamentoService;
        this.reloj = reloj;
    }

    @GetMapping
    public String nomina(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                         @RequestParam(required = false) Long departamentoId,
                         Model model) {
        LocalDate f = fecha != null ? fecha : LocalDate.now(reloj);
        PeriodoNomina periodo = nominaService.periodoDe(f);
        model.addAttribute("nomina", nominaService.calcular(f, departamentoId));
        model.addAttribute("estados", verificacionService.estadosDePeriodo(periodo.inicio()));
        model.addAttribute("departamentos", departamentoService.listar());
        model.addAttribute("filtroDepartamentoId", departamentoId);
        return "web/admin/nomina";
    }

    /** Detalle de nómina de un empleado en un periodo: pago, jornadas y checks de verificado/pagado. */
    @GetMapping("/empleado/{id}/periodo")
    public String detallePeriodo(@PathVariable Long id,
                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                                 Model model) {
        PeriodoNomina periodo = nominaService.periodoDe(fecha);
        FilaNominaVista pago = null;
        for (FilaNominaVista f : nominaService.calcular(fecha).filas()) {
            if (f.empleadoId().equals(id)) {
                pago = f;
                break;
            }
        }
        model.addAttribute("pago", pago);
        model.addAttribute("vista", asistenciaAdminService.empleadoAsistencia(id, fecha));
        model.addAttribute("estado", verificacionService.estado(id, periodo.inicio()));
        model.addAttribute("periodoInicioIso", periodo.inicio().toString());
        model.addAttribute("cerrado", nominaService.calcular(fecha).cerrado());
        return "web/admin/nomina-empleado";
    }

    @PostMapping("/empleado/{id}/verificar")
    public String verificar(@PathVariable Long id,
                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                            @RequestParam(defaultValue = "true") boolean marcar,
                            @AuthenticationPrincipal PrincipalPortal actor,
                            RedirectAttributes flash) {
        PeriodoNomina periodo = nominaService.periodoDe(fecha);
        try {
            verificacionService.verificar(id, periodo.inicio(), marcar, actor.getUsuarioId());
            flash.addFlashAttribute("exito", marcar ? "Nómina verificada." : "Verificación retirada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/nomina/empleado/" + id + "/periodo?fecha=" + periodo.inicio();
    }

    @PostMapping("/empleado/{id}/pagar")
    public String pagar(@PathVariable Long id,
                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                        @RequestParam(defaultValue = "true") boolean marcar,
                        @AuthenticationPrincipal PrincipalPortal actor,
                        RedirectAttributes flash) {
        PeriodoNomina periodo = nominaService.periodoDe(fecha);
        try {
            verificacionService.pagar(id, periodo.inicio(), marcar, actor.getUsuarioId());
            flash.addFlashAttribute("exito", marcar ? "Marcada como pagada." : "Marca de pago retirada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/admin/nomina/empleado/" + id + "/periodo?fecha=" + periodo.inicio();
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
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) Long departamentoId) {
        LocalDate f = fecha != null ? fecha : LocalDate.now(reloj);
        byte[] cuerpo = nominaService.exportarCsv(f, departamentoId).getBytes(StandardCharsets.UTF_8);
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
