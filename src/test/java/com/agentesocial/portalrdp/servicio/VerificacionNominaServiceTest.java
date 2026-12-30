package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.agentesocial.portalrdp.dominio.VerificacionNomina;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.VerificacionNominaRepository;

@ExtendWith(MockitoExtension.class)
class VerificacionNominaServiceTest {

    private static final Instant AHORA = Instant.parse("2026-12-30T12:00:00Z");
    private static final LocalDate PERIODO = LocalDate.of(2026, 12, 21);

    @Mock private VerificacionNominaRepository repository;
    private VerificacionNominaService servicio;

    @BeforeEach
    void preparar() {
        servicio = new VerificacionNominaService(repository, new PropiedadesAsistencia(),
                Clock.fixed(AHORA, ZoneOffset.UTC));
    }

    @Test
    void pagarSinVerificarSeRechaza() {
        VerificacionNomina v = new VerificacionNomina(7L, PERIODO);
        when(repository.findByEmpleadoIdAndPeriodoInicio(7L, PERIODO)).thenReturn(Optional.of(v));

        assertThatThrownBy(() -> servicio.pagar(7L, PERIODO, true, 1L))
                .isInstanceOf(ReglaNegocioException.class);
        assertThat(v.estaPagado()).isFalse();
    }

    @Test
    void verificarYLuegoPagarFunciona() {
        VerificacionNomina v = new VerificacionNomina(7L, PERIODO);
        when(repository.findByEmpleadoIdAndPeriodoInicio(7L, PERIODO)).thenReturn(Optional.of(v));

        servicio.verificar(7L, PERIODO, true, 1L);
        servicio.pagar(7L, PERIODO, true, 1L);

        assertThat(v.estaVerificado()).isTrue();
        assertThat(v.estaPagado()).isTrue();
    }

    @Test
    void quitarLaVerificacionCancelaElPago() {
        VerificacionNomina v = new VerificacionNomina(7L, PERIODO);
        v.verificar(AHORA, 1L);
        v.pagar(AHORA, 1L);
        when(repository.findByEmpleadoIdAndPeriodoInicio(7L, PERIODO)).thenReturn(Optional.of(v));

        servicio.verificar(7L, PERIODO, false, 1L);

        assertThat(v.estaVerificado()).isFalse();
        assertThat(v.estaPagado()).isFalse();
    }
}
