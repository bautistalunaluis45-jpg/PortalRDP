package com.agentesocial.portalrdp.servicio;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.agentesocial.portalrdp.dominio.Modulo;
import com.agentesocial.portalrdp.dominio.NivelAcceso;

/** Datos de un usuario para las pantallas de administracion (lista y detalle). */
public record UsuarioVista(
        Long id,
        String nombre,
        String correo,
        Long departamentoId,
        String departamentoNombre,
        boolean activo,
        String ipTailscale,
        Set<String> accesos) {

    /** Iniciales para el avatar (1 o 2 letras). */
    public String iniciales() {
        if (nombre == null || nombre.isBlank()) {
            return "?";
        }
        String[] partes = nombre.trim().split("\\s+");
        String s = partes[0].substring(0, 1);
        if (partes.length > 1) {
            s += partes[partes.length - 1].substring(0, 1);
        }
        return s.toUpperCase();
    }

    /** ¿Tiene concedida esta autoridad "MODULO:NIVEL"? (lo usa la grilla de la vista). */
    public boolean tiene(String autoridad) {
        return accesos != null && accesos.contains(autoridad);
    }

    public boolean tiene(Modulo modulo, NivelAcceso nivel) {
        return tiene(modulo.autoridad(nivel));
    }

    /** Etiquetas legibles de cada concesión, p. ej. "OnTheClock · Admin de departamento". */
    public List<String> etiquetasAccesos() {
        List<String> salida = new ArrayList<>();
        for (Modulo m : Modulo.values()) {
            for (NivelAcceso n : m.niveles()) {
                if (tiene(m.autoridad(n))) {
                    salida.add(m.etiqueta() + " · " + n.etiqueta());
                }
            }
        }
        return salida;
    }

    public boolean sinAccesos() {
        return accesos == null || accesos.isEmpty();
    }
}
