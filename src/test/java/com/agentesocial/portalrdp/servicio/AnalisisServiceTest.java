package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AnalisisServiceTest {

    // Normalización del parámetro público "anio" (evita el bucle gigante de aniosDisponibles).

    @Test
    void anioNuloTomaElAnioActual() {
        assertThat(AnalisisService.anioValido(null, 2026)).isEqualTo(2026);
    }

    @Test
    void anioDentroDeRangoSeRespeta() {
        assertThat(AnalisisService.anioValido(2025, 2026)).isEqualTo(2025);
        assertThat(AnalisisService.anioValido(2000, 2026)).isEqualTo(2000); // límite inferior
        assertThat(AnalisisService.anioValido(2026, 2026)).isEqualTo(2026); // año actual
    }

    @Test
    void anioAbsurdoSeAcotaAlActual() {
        // Este es el caso del DoS: ?anio=999000000 generaría ~mil millones de iteraciones.
        assertThat(AnalisisService.anioValido(999_000_000, 2026)).isEqualTo(2026);
        assertThat(AnalisisService.anioValido(-5, 2026)).isEqualTo(2026);
        assertThat(AnalisisService.anioValido(1999, 2026)).isEqualTo(2026);   // anterior al mínimo
        assertThat(AnalisisService.anioValido(2027, 2026)).isEqualTo(2026);   // futuro
    }
}
