package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Vista de la sección de Reglas de vacaciones: el esquema global por defecto, las
 * reglas por departamento y los overrides por persona, más las personas elegibles
 * para añadir un override.
 */
public record ReglasVacacionesVista(
        String globalTexto,
        List<ReglaDeptoVista> departamentos,
        List<ReglaUsuarioVista> overrides,
        List<PersonaRefVista> personas) {

    /** Una fila de la tabla "reglas por departamento" (con los valores para prefijar el form). */
    public record ReglaDeptoVista(
            Long departamentoId,
            String nombre,
            String esquema,        // "", "ACUMULACION" o "ASIGNACION_FIJA"
            String horasPorCredito, // para prefijar el campo de acumulación (p. ej. "40")
            Integer diasPorAnio,    // para prefijar el campo de asignación
            String reglaTexto) {    // texto legible de la regla efectiva de ese depto
    }

    /** Un override por persona. */
    public record ReglaUsuarioVista(Long reglaId, String nombre, String reglaTexto) {
    }

    /** Persona elegible para un override (clave = id de usuario). */
    public record PersonaRefVista(Long usuarioId, String nombre, String departamento) {
    }
}
