package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Pantalla de llegadas del empleado.
 *
 * @param permitido  si los check-ins estan habilitados
 * @param exigeSitio si hay que estar dentro de una zona para registrar la llegada
 * @param zonas      nombres de las zonas de trabajo activas (pista para el empleado)
 * @param mias       mis llegadas recientes
 */
public record LlegadasVista(
        boolean permitido,
        boolean exigeSitio,
        List<String> zonas,
        List<LlegadaVista> mias) {
}
