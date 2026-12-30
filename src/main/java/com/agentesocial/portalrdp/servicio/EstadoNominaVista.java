package com.agentesocial.portalrdp.servicio;

/** Estado de verificación/pago de la nómina de un empleado en un periodo. */
public record EstadoNominaVista(
        boolean verificado,
        String verificadoTexto,
        boolean pagado,
        String pagadoTexto) {

    static final EstadoNominaVista VACIO = new EstadoNominaVista(false, null, false, null);
}
