package com.agentesocial.portalrdp.servicio;

import java.util.List;

/** Pagina de reportes diarios para el panel admin (lista + paginacion). */
public record ResultadoReportes(
        List<ReporteAdminVista> filas,
        int pagina,
        int totalPaginas,
        long total) {
}
