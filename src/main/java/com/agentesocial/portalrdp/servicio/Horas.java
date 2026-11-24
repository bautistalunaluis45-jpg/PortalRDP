package com.agentesocial.portalrdp.servicio;

import java.time.Duration;
import java.util.Locale;

/**
 * Unidad canónica de tiempo trabajado: CENTÉSIMAS DE HORA (0.01 h = 36 s). Cada
 * jornada se redondea a centésimas y luego se SUMAN las centésimas. Así los
 * renglones siempre suman el total mostrado (día y periodo) y la nómina usa lo mismo.
 */
final class Horas {

    private Horas() {
    }

    /** Centésimas de hora de una duración (redondeo a la centésima más cercana). */
    static long centesimas(Duration d) {
        return Math.max(0, Math.round(d.getSeconds() / 36.0));
    }

    /** Texto "X.XX h" a partir de centésimas de hora. */
    static String texto(long centesimas) {
        return String.format(Locale.US, "%.2f h", centesimas / 100.0);
    }
}
