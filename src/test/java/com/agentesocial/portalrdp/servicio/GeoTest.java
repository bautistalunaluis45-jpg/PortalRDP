package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GeoTest {

    @Test
    void distanciaEntrePuntoYSiMismoEsCero() {
        assertThat(Geo.distanciaMetros(19.4326, -99.1332, 19.4326, -99.1332)).isZero();
    }

    @Test
    void unGradoDeLongitudEnElEcuadorSonUnos111Km() {
        double d = Geo.distanciaMetros(0, 0, 0, 1);
        assertThat(d).isCloseTo(111_195, org.assertj.core.data.Offset.offset(200.0));
    }

    @Test
    void cienMetrosAproximados() {
        // ~0.0009 grados de latitud ≈ 100 m.
        double d = Geo.distanciaMetros(19.0, -99.0, 19.0009, -99.0);
        assertThat(d).isCloseTo(100, org.assertj.core.data.Offset.offset(5.0));
    }
}
