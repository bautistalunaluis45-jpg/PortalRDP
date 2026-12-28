package com.agentesocial.portalrdp.servicio;

import java.time.LocalDate;
import java.util.List;

import com.agentesocial.portalrdp.dominio.CicloFacturacion;
import com.agentesocial.portalrdp.dominio.ModeloCostoSuscripcion;

/**
 * Datos de alta/edición de una suscripción (desde el formulario). La moneda siempre
 * es USD. La contraseña es de solo escritura: si viene vacía en una edición, se
 * conserva la ya guardada.
 */
public record SuscripcionDatos(
        String nombre,
        String proveedor,
        String categoria,
        ModeloCostoSuscripcion modelo,
        CicloFacturacion ciclo,
        String monto,
        String precioAsiento,
        int asientosComprados,
        int asientosUsados,
        LocalDate fechaInicio,
        LocalDate fechaRenovacion,
        boolean activa,
        boolean renovacionAutomatica,
        String correo,
        String password,
        String nota,
        List<Long> accesos) {
}
