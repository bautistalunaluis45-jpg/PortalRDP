package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.agentesocial.portalrdp.dominio.CierrePeriodo;
import com.agentesocial.portalrdp.dominio.CierrePeriodoPago;
import com.agentesocial.portalrdp.dominio.Departamento;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.OrigenRegistro;
import com.agentesocial.portalrdp.dominio.RegistroTiempo;
import com.agentesocial.portalrdp.dominio.TarifaEmpleado;
import com.agentesocial.portalrdp.dominio.TipoTarifa;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.CierrePeriodoPagoRepository;
import com.agentesocial.portalrdp.repositorio.CierrePeriodoRepository;
import com.agentesocial.portalrdp.repositorio.EmpleadoRepository;
import com.agentesocial.portalrdp.repositorio.RegistroTiempoRepository;
import com.agentesocial.portalrdp.repositorio.TarifaEmpleadoRepository;

@ExtendWith(MockitoExtension.class)
class NominaServiceTest {

    // 2026-10-20: cae después del fin del periodo 2026-09-21..2026-10-04.
    private static final Instant AHORA = Instant.parse("2026-10-20T12:00:00Z");
    private static final LocalDate EN_PERIODO = LocalDate.of(2026, 10, 1); // periodo 09-21..10-04
    private static final LocalDate INICIO = LocalDate.of(2026, 9, 21);
    private static final LocalDate FIN = LocalDate.of(2026, 10, 4);

    @Mock
    private EmpleadoRepository empleadoRepository;
    @Mock
    private RegistroTiempoRepository registroRepository;
    @Mock
    private com.agentesocial.portalrdp.repositorio.MovimientoVacacionesRepository movimientoRepository;
    @Mock
    private TarifaEmpleadoRepository tarifaRepository;
    @Mock
    private CierrePeriodoRepository cierreRepository;
    @Mock
    private CierrePeriodoPagoRepository pagoRepository;
    @Mock
    private AuditoriaService auditoriaService;

    private NominaService servicio;
    private Empleado empleado;

    @BeforeEach
    void preparar() {
        PropiedadesAsistencia propiedades = new PropiedadesAsistencia();
        propiedades.setPeriodoInicio(INICIO);
        propiedades.setPeriodoDias(14);
        propiedades.setMonedaPorDefecto("MXN");
        propiedades.setZonaHorariaPorDefecto("America/Mexico_City");
        servicio = new NominaService(empleadoRepository, registroRepository, movimientoRepository, tarifaRepository,
                cierreRepository, pagoRepository, auditoriaService, propiedades,
                Clock.fixed(AHORA, ZoneOffset.UTC));
        Departamento dep = new Departamento("Soporte", "SOP", null);
        ReflectionTestUtils.setField(dep, "id", 10L);
        Usuario usuario = new Usuario("Ana", "ana@healthcarepi.com", dep);
        ReflectionTestUtils.setField(usuario, "id", 1L);
        empleado = new Empleado(usuario, "America/Mexico_City", LocalDate.of(2026, 1, 1));
        ReflectionTestUtils.setField(empleado, "id", 7L);
    }

    private RegistroTiempo jornada(Instant entrada, Instant salida) {
        RegistroTiempo r = new RegistroTiempo(empleado, entrada, EN_PERIODO, OrigenRegistro.EMPLEADO);
        r.setSalidaEn(salida);
        return r;
    }

    private TarifaEmpleado tarifa(TipoTarifa tipo, long centavos) {
        return new TarifaEmpleado(empleado, tipo, centavos, LocalDate.of(2026, 9, 1), 1L);
    }

    @Test
    void periodoResuelveLasFechasCorrectas() {
        assertThat(servicio.periodoDe(INICIO).inicio()).isEqualTo(INICIO);
        assertThat(servicio.periodoDe(INICIO).fin()).isEqualTo(FIN);
        assertThat(servicio.periodoDe(LocalDate.of(2026, 10, 5)).inicio()).isEqualTo(LocalDate.of(2026, 10, 5));
        assertThat(servicio.periodoDe(LocalDate.of(2026, 9, 20)).inicio()).isEqualTo(LocalDate.of(2026, 9, 7));
    }

    @Test
    void calculaPagoPorHora() {
        when(cierreRepository.findByPeriodoInicio(INICIO)).thenReturn(Optional.empty());
        when(registroRepository.countByFechaLaboralBetweenAndSalidaEnIsNullAndAnuladoEnIsNull(INICIO, FIN)).thenReturn(0L);
        when(registroRepository.findByFechaLaboralBetweenAndSalidaEnIsNotNullAndAnuladoEnIsNull(INICIO, FIN))
                .thenReturn(List.of(jornada(Instant.parse("2026-10-01T15:00:00Z"), Instant.parse("2026-10-01T16:30:00Z"))));
        when(empleadoRepository.listarConUsuario()).thenReturn(List.of(empleado));
        when(tarifaRepository.findTopByEmpleado_IdAndVigenteDesdeLessThanEqualOrderByVigenteDesdeDesc(7L, FIN))
                .thenReturn(Optional.of(tarifa(TipoTarifa.HORA, 10000))); // $100.00/hora

        NominaVista v = servicio.calcular(EN_PERIODO);

        assertThat(v.filas()).hasSize(1);
        assertThat(v.filas().get(0).horasTexto()).isEqualTo("1.50 h");
        assertThat(v.filas().get(0).pagoTexto()).isEqualTo("$150.00 MXN"); // 1.5h * 100
        assertThat(v.totalPagoTexto()).isEqualTo("$150.00 MXN");
        assertThat(v.cerrado()).isFalse();
        assertThat(v.puedeCerrar()).isTrue();
    }

    @Test
    void redondeaCadaJornadaACentesimasYLasSuma() {
        // Dos jornadas de 90s cada una ≈ 0.025 h → 0.03 c/u → suman 0.06 h (cuadra con el timesheet).
        when(cierreRepository.findByPeriodoInicio(INICIO)).thenReturn(Optional.empty());
        when(registroRepository.countByFechaLaboralBetweenAndSalidaEnIsNullAndAnuladoEnIsNull(INICIO, FIN)).thenReturn(0L);
        when(registroRepository.findByFechaLaboralBetweenAndSalidaEnIsNotNullAndAnuladoEnIsNull(INICIO, FIN))
                .thenReturn(List.of(
                        jornada(Instant.parse("2026-10-01T15:00:00Z"), Instant.parse("2026-10-01T15:01:30Z")),
                        jornada(Instant.parse("2026-10-01T16:00:00Z"), Instant.parse("2026-10-01T16:01:30Z"))));
        when(empleadoRepository.listarConUsuario()).thenReturn(List.of(empleado));
        when(tarifaRepository.findTopByEmpleado_IdAndVigenteDesdeLessThanEqualOrderByVigenteDesdeDesc(7L, FIN))
                .thenReturn(Optional.of(tarifa(TipoTarifa.HORA, 6000))); // $60/h

        NominaVista v = servicio.calcular(EN_PERIODO);

        assertThat(v.filas().get(0).horasTexto()).isEqualTo("0.06 h"); // 0.03 + 0.03
        assertThat(v.filas().get(0).pagoTexto()).isEqualTo("$3.60 MXN"); // 0.06 * 60
    }

    @Test
    void calculaPagoQuincenalFijoIndependienteDeLasHoras() {
        when(cierreRepository.findByPeriodoInicio(INICIO)).thenReturn(Optional.empty());
        when(registroRepository.countByFechaLaboralBetweenAndSalidaEnIsNullAndAnuladoEnIsNull(INICIO, FIN)).thenReturn(0L);
        when(registroRepository.findByFechaLaboralBetweenAndSalidaEnIsNotNullAndAnuladoEnIsNull(INICIO, FIN))
                .thenReturn(List.of());
        when(empleadoRepository.listarConUsuario()).thenReturn(List.of(empleado));
        when(tarifaRepository.findTopByEmpleado_IdAndVigenteDesdeLessThanEqualOrderByVigenteDesdeDesc(7L, FIN))
                .thenReturn(Optional.of(tarifa(TipoTarifa.QUINCENA, 500000))); // $5,000.00 fijo

        NominaVista v = servicio.calcular(EN_PERIODO);

        assertThat(v.filas().get(0).pagoTexto()).isEqualTo("$5,000.00 MXN");
    }

    @Test
    void cerrarGuardaCierreYPagosYAudita() {
        when(cierreRepository.findByPeriodoInicio(INICIO)).thenReturn(Optional.empty());
        when(registroRepository.countByFechaLaboralBetweenAndSalidaEnIsNullAndAnuladoEnIsNull(INICIO, FIN)).thenReturn(0L);
        when(registroRepository.findByFechaLaboralBetweenAndSalidaEnIsNotNullAndAnuladoEnIsNull(INICIO, FIN))
                .thenReturn(List.of(jornada(Instant.parse("2026-10-01T15:00:00Z"), Instant.parse("2026-10-01T17:00:00Z"))));
        when(empleadoRepository.listarConUsuario()).thenReturn(List.of(empleado));
        when(tarifaRepository.findTopByEmpleado_IdAndVigenteDesdeLessThanEqualOrderByVigenteDesdeDesc(7L, FIN))
                .thenReturn(Optional.of(tarifa(TipoTarifa.HORA, 10000)));
        when(cierreRepository.save(any(CierrePeriodo.class))).thenAnswer(inv -> inv.getArgument(0));

        servicio.cerrar(EN_PERIODO, 99L, "admin@x.com");

        verify(cierreRepository).save(any(CierrePeriodo.class));
        ArgumentCaptor<CierrePeriodoPago> captor = ArgumentCaptor.forClass(CierrePeriodoPago.class);
        verify(pagoRepository).save(captor.capture());
        assertThat(captor.getValue().getMontoCentavos()).isEqualTo(20000L); // 2h * $100
        verify(auditoriaService).nominaPeriodoCerrado(eq(99L), eq("admin@x.com"), anyString());
    }

    @Test
    void cerrarRechazaPeriodoYaCerrado() {
        when(cierreRepository.findByPeriodoInicio(INICIO))
                .thenReturn(Optional.of(new CierrePeriodo(INICIO, FIN, 0, "MXN", 1L)));

        assertThatThrownBy(() -> servicio.cerrar(EN_PERIODO, 99L, "a@x.com"))
                .isInstanceOf(ReglaNegocioException.class);
        verify(cierreRepository, never()).save(any());
    }

    @Test
    void cerrarRechazaPeriodoQueAunNoTermina() {
        // 2026-10-25 cae en el periodo 10-19..11-01, que termina después de AHORA (10-20).
        when(cierreRepository.findByPeriodoInicio(LocalDate.of(2026, 10, 19))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.cerrar(LocalDate.of(2026, 10, 25), 99L, "a@x.com"))
                .isInstanceOf(ReglaNegocioException.class);
        verify(cierreRepository, never()).save(any());
    }

    @Test
    void cerrarRechazaSiHayJornadasAbiertas() {
        when(cierreRepository.findByPeriodoInicio(INICIO)).thenReturn(Optional.empty());
        when(registroRepository.countByFechaLaboralBetweenAndSalidaEnIsNullAndAnuladoEnIsNull(INICIO, FIN)).thenReturn(2L);

        assertThatThrownBy(() -> servicio.cerrar(EN_PERIODO, 99L, "a@x.com"))
                .isInstanceOf(ReglaNegocioException.class);
        verify(cierreRepository, never()).save(any());
    }

    @Test
    void agregarTarifaParseaElMontoACentavos() {
        when(empleadoRepository.findById(7L)).thenReturn(Optional.of(empleado));

        servicio.agregarTarifa(7L, TipoTarifa.HORA, "150.50", LocalDate.of(2026, 9, 1), 1L);

        ArgumentCaptor<TarifaEmpleado> captor = ArgumentCaptor.forClass(TarifaEmpleado.class);
        verify(tarifaRepository).save(captor.capture());
        assertThat(captor.getValue().getMontoCentavos()).isEqualTo(15050L);
    }

    @Test
    void agregarTarifaRechazaMontoInvalido() {
        when(empleadoRepository.findById(7L)).thenReturn(Optional.of(empleado));

        assertThatThrownBy(() -> servicio.agregarTarifa(7L, TipoTarifa.HORA, "cero", LocalDate.of(2026, 9, 1), 1L))
                .isInstanceOf(ReglaNegocioException.class);
        verify(tarifaRepository, never()).save(any());
    }

    @Test
    void estimadoAbiertoConTarifaPorHora() {
        when(cierreRepository.findByPeriodoInicio(INICIO)).thenReturn(Optional.empty());
        when(tarifaRepository.findTopByEmpleado_IdAndVigenteDesdeLessThanEqualOrderByVigenteDesdeDesc(7L, FIN))
                .thenReturn(Optional.of(tarifa(TipoTarifa.HORA, 10000))); // $100/h

        EstimadoPeriodo e = servicio.estimadoEmpleado(7L, EN_PERIODO, 150); // 1.50 h en centésimas

        assertThat(e.cerrado()).isFalse();
        assertThat(e.generadoTexto()).isEqualTo("$150.00 MXN");
    }

    @Test
    void estimadoSinTarifaNoMuestraDinero() {
        when(cierreRepository.findByPeriodoInicio(INICIO)).thenReturn(Optional.empty());
        when(tarifaRepository.findTopByEmpleado_IdAndVigenteDesdeLessThanEqualOrderByVigenteDesdeDesc(7L, FIN))
                .thenReturn(Optional.empty());

        EstimadoPeriodo e = servicio.estimadoEmpleado(7L, EN_PERIODO, 600);

        assertThat(e.generadoTexto()).isNull();
        assertThat(e.cerrado()).isFalse();
    }

    @Test
    void estimadoEnPeriodoCerradoUsaMontoCongelado() {
        CierrePeriodo cierre = new CierrePeriodo(INICIO, FIN, 0, "MXN", 1L);
        ReflectionTestUtils.setField(cierre, "id", 50L);
        when(cierreRepository.findByPeriodoInicio(INICIO)).thenReturn(Optional.of(cierre));
        when(pagoRepository.findByCierre_IdAndEmpleado_Id(50L, 7L))
                .thenReturn(Optional.of(new CierrePeriodoPago(cierre, empleado, 20000L)));

        EstimadoPeriodo e = servicio.estimadoEmpleado(7L, EN_PERIODO, 999);

        assertThat(e.cerrado()).isTrue();
        assertThat(e.generadoTexto()).isEqualTo("$200.00 MXN");
    }

    @Test
    void neutralizaCeldasConFormulaEnElCsv() {
        // CSV injection: una celda que empieza por = + - @ (o tab/CR) se antepone con '.
        assertThat(NominaService.neutralizarFormula("=HYPERLINK(\"http://x\")")).startsWith("'=");
        assertThat(NominaService.neutralizarFormula("+1")).isEqualTo("'+1");
        assertThat(NominaService.neutralizarFormula("-5")).isEqualTo("'-5");
        assertThat(NominaService.neutralizarFormula("@foo")).isEqualTo("'@foo");
        assertThat(NominaService.neutralizarFormula("\tx")).isEqualTo("'\tx");
        // Texto normal no se toca.
        assertThat(NominaService.neutralizarFormula("Ana Pérez")).isEqualTo("Ana Pérez");
        assertThat(NominaService.neutralizarFormula("")).isEqualTo("");
    }
}
