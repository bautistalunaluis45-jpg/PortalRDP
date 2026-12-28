package com.agentesocial.portalrdp.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ModuloTest {

    @Test
    void onTheClockNoAdmiteNivelDepartamento() {
        // La administración de OnTheClock no está acotada por departamento (roster y
        // nómina son de toda la empresa), así que el nivel de departamento no debe
        // concederse ni ofrecerse en la grilla de accesos.
        assertThat(Modulo.ONTHECLOCK.admite(NivelAcceso.ADMIN_DEPTO)).isFalse();
        assertThat(Modulo.ONTHECLOCK.niveles()).doesNotContain(NivelAcceso.ADMIN_DEPTO);
    }

    @Test
    void onTheClockAdmiteEmpleadoYGlobal() {
        assertThat(Modulo.ONTHECLOCK.admite(NivelAcceso.EMPLEADO)).isTrue();
        assertThat(Modulo.ONTHECLOCK.admite(NivelAcceso.ADMIN_GLOBAL)).isTrue();
    }
}
