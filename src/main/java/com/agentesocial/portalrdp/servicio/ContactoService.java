package com.agentesocial.portalrdp.servicio;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.ContactoEmpleado;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.Cifrador;
import com.agentesocial.portalrdp.repositorio.ContactoEmpleadoRepository;
import com.agentesocial.portalrdp.repositorio.EmpleadoRepository;

/**
 * Apartado "Contactos": datos de contacto y pago de cada empleado (país, nombre
 * legal, apellido, número de cuenta —cifrado—, dirección, cumpleaños e info de
 * pago). Solo administración global.
 */
@Service
public class ContactoService {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final EmpleadoRepository empleadoRepository;
    private final ContactoEmpleadoRepository contactoRepository;
    private final Cifrador cifrador;

    public ContactoService(EmpleadoRepository empleadoRepository,
                           ContactoEmpleadoRepository contactoRepository,
                           Cifrador cifrador) {
        this.empleadoRepository = empleadoRepository;
        this.contactoRepository = contactoRepository;
        this.cifrador = cifrador;
    }

    /** Fila del listado de contactos. */
    public record ContactoFilaVista(Long empleadoId, String nombre, String departamento,
                                    String pais, String cumpleanosTexto, boolean tieneCuenta) {
    }

    /** Detalle para el formulario de edición (número de cuenta descifrado). */
    public record ContactoDetalleVista(Long empleadoId, String nombre, String departamento,
                                       String pais, String nombreLegal, String apellido,
                                       String numeroCuenta, String direccion,
                                       String cumpleanosIso, String infoPago) {
    }

    @Transactional(readOnly = true)
    public List<ContactoFilaVista> listar() {
        List<Empleado> empleados = empleadoRepository.listarConUsuario();
        Map<Long, ContactoEmpleado> porEmpleado = new HashMap<>();
        for (ContactoEmpleado c : contactoRepository.findByEmpleado_IdIn(empleados.stream().map(Empleado::getId).toList())) {
            porEmpleado.put(c.getEmpleado().getId(), c);
        }
        List<ContactoFilaVista> filas = new ArrayList<>();
        for (Empleado e : empleados) {
            ContactoEmpleado c = porEmpleado.get(e.getId());
            String depto = e.getUsuario().getDepartamento() != null ? e.getUsuario().getDepartamento().getNombre() : "—";
            filas.add(new ContactoFilaVista(
                    e.getId(), e.getUsuario().getNombre(), depto,
                    c != null && c.getPais() != null ? c.getPais() : "—",
                    c != null && c.getCumpleanos() != null ? FECHA.format(c.getCumpleanos()) : "—",
                    c != null && c.tieneCuenta()));
        }
        return filas;
    }

    @Transactional(readOnly = true)
    public ContactoDetalleVista detalle(Long empleadoId) {
        Empleado e = cargar(empleadoId);
        ContactoEmpleado c = contactoRepository.findByEmpleado_Id(empleadoId).orElse(null);
        String depto = e.getUsuario().getDepartamento() != null ? e.getUsuario().getDepartamento().getNombre() : "—";
        if (c == null) {
            return new ContactoDetalleVista(empleadoId, e.getUsuario().getNombre(), depto,
                    "", "", "", "", "", "", "");
        }
        String cuenta = c.tieneCuenta() ? cifrador.descifrar(c.getNumeroCuentaCifrado()) : "";
        return new ContactoDetalleVista(empleadoId, e.getUsuario().getNombre(), depto,
                n(c.getPais()), n(c.getNombreLegal()), n(c.getApellido()), cuenta, n(c.getDireccion()),
                c.getCumpleanos() != null ? c.getCumpleanos().toString() : "", n(c.getInfoPago()));
    }

    @Transactional
    public void guardar(Long empleadoId, String pais, String nombreLegal, String apellido,
                        String numeroCuenta, String direccion, LocalDate cumpleanos, String infoPago,
                        Long actorId) {
        Empleado e = cargar(empleadoId);
        ContactoEmpleado c = contactoRepository.findByEmpleado_Id(empleadoId)
                .orElseGet(() -> new ContactoEmpleado(e));
        c.setPais(limpiar(pais));
        c.setNombreLegal(limpiar(nombreLegal));
        c.setApellido(limpiar(apellido));
        c.setDireccion(limpiar(direccion));
        c.setCumpleanos(cumpleanos);
        c.setInfoPago(limpiar(infoPago));
        String cuenta = numeroCuenta != null ? numeroCuenta.strip() : "";
        c.setNumeroCuentaCifrado(cuenta.isEmpty() ? null : cifrador.cifrar(cuenta));
        c.setActualizadoPorId(actorId);
        contactoRepository.save(c);
    }

    private Empleado cargar(Long empleadoId) {
        return empleadoRepository.findById(empleadoId)
                .orElseThrow(() -> new ReglaNegocioException("Empleado no encontrado."));
    }

    private static String n(String s) {
        return s != null ? s : "";
    }

    private static String limpiar(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
