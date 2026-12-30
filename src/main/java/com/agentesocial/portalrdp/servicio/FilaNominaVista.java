package com.agentesocial.portalrdp.servicio;

/** Una fila de la nómina de un periodo: horas, tarifa y pago de un empleado. */
public record FilaNominaVista(
        Long empleadoId,
        String nombre,
        Long departamentoId,
        String departamento,
        String horasTexto,
        String tipoTarifaTexto,
        String tarifaTexto,
        String pagoTexto,
        int dias,
        boolean sinTarifa) {
}
