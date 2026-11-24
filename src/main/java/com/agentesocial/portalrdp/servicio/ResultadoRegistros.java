package com.agentesocial.portalrdp.servicio;

import java.util.List;

/** Pagina de registros de asistencia para el panel admin (lista + paginacion). */
public record ResultadoRegistros(
        List<RegistroAdminVista> filas,
        int pagina,
        int totalPaginas,
        long total) {
}
