package com.agentesocial.portalrdp.web;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.agentesocial.portalrdp.dominio.CicloFacturacion;
import com.agentesocial.portalrdp.dominio.ModeloCostoSuscripcion;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.seguridad.PrincipalPortal;
import com.agentesocial.portalrdp.servicio.SuscripcionDatos;
import com.agentesocial.portalrdp.servicio.SuscripcionService;

/**
 * Módulo Suscripciones: catálogo de licencias (admin global) y «mis accesos» del
 * empleado para las credenciales que se le conceden. La autorización de ruta la
 * impone AutorizacionWeb; el revelado de contraseña valida la concesión en el servicio.
 */
@Controller
@RequestMapping("/web/suscripciones")
public class SuscripcionesController {

    private final SuscripcionService suscripcionService;

    public SuscripcionesController(SuscripcionService suscripcionService) {
        this.suscripcionService = suscripcionService;
    }

    @GetMapping
    public String catalogo(@AuthenticationPrincipal PrincipalPortal usuario, Model model) {
        model.addAttribute("usuario", usuario);
        model.addAttribute("vista", suscripcionService.panel());
        return "web/suscripciones/catalogo";
    }

    @PostMapping
    public String crear(@AuthenticationPrincipal PrincipalPortal usuario, DatosForm form, RedirectAttributes flash) {
        try {
            suscripcionService.crear(form.aDatos(), usuario.getUsuarioId());
            flash.addFlashAttribute("exito", "Suscripción agregada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/suscripciones";
    }

    @PostMapping("/{id}")
    public String editar(@PathVariable Long id, DatosForm form, RedirectAttributes flash) {
        try {
            suscripcionService.editar(id, form.aDatos());
            flash.addFlashAttribute("exito", "Suscripción actualizada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/suscripciones";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, RedirectAttributes flash) {
        try {
            suscripcionService.eliminar(id);
            flash.addFlashAttribute("exito", "Suscripción eliminada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/web/suscripciones";
    }

    @GetMapping("/mis-accesos")
    public String misAccesos(@AuthenticationPrincipal PrincipalPortal usuario, Model model) {
        model.addAttribute("usuario", usuario);
        model.addAttribute("credenciales", suscripcionService.misCredenciales(usuario.getUsuarioId()));
        return "web/suscripciones/mis-accesos";
    }

    /** Devuelve la contraseña en claro (texto) si el usuario tiene acceso; 403 si no. */
    @GetMapping(value = "/{id}/credencial", produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
    @ResponseBody
    public ResponseEntity<String> credencial(@PathVariable Long id, @AuthenticationPrincipal PrincipalPortal usuario) {
        try {
            return ResponseEntity.ok(
                    suscripcionService.revelar(id, usuario.getUsuarioId(), usuario.puedeSuscripcionesAdmin()));
        } catch (ReglaNegocioException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        }
    }

    /** Bean de enlace del formulario (Spring lo rellena desde los parámetros). */
    public static class DatosForm {
        public String nombre;
        public String proveedor;
        public String categoria;
        public ModeloCostoSuscripcion modelo;
        public CicloFacturacion ciclo;
        public String monto;
        public String precioAsiento;
        public Integer asientosComprados;
        public Integer asientosUsados;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        public LocalDate fechaInicio;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        public LocalDate fechaRenovacion;
        public boolean activa;
        public boolean renovacionAutomatica;
        public String correo;
        public String password;
        public String nota;
        public List<Long> accesos;

        public void setNombre(String v) { this.nombre = v; }
        public void setProveedor(String v) { this.proveedor = v; }
        public void setCategoria(String v) { this.categoria = v; }
        public void setModelo(ModeloCostoSuscripcion v) { this.modelo = v; }
        public void setCiclo(CicloFacturacion v) { this.ciclo = v; }
        public void setMonto(String v) { this.monto = v; }
        public void setPrecioAsiento(String v) { this.precioAsiento = v; }
        public void setAsientosComprados(Integer v) { this.asientosComprados = v; }
        public void setAsientosUsados(Integer v) { this.asientosUsados = v; }
        public void setFechaInicio(LocalDate v) { this.fechaInicio = v; }
        public void setFechaRenovacion(LocalDate v) { this.fechaRenovacion = v; }
        public void setActiva(boolean v) { this.activa = v; }
        public void setRenovacionAutomatica(boolean v) { this.renovacionAutomatica = v; }
        public void setCorreo(String v) { this.correo = v; }
        public void setPassword(String v) { this.password = v; }
        public void setNota(String v) { this.nota = v; }
        public void setAccesos(List<Long> v) { this.accesos = v; }

        SuscripcionDatos aDatos() {
            return new SuscripcionDatos(nombre, proveedor, categoria, modelo, ciclo, monto, precioAsiento,
                    asientosComprados != null ? asientosComprados : 0,
                    asientosUsados != null ? asientosUsados : 0,
                    fechaInicio, fechaRenovacion, activa, renovacionAutomatica, correo, password, nota, accesos);
        }
    }
}
