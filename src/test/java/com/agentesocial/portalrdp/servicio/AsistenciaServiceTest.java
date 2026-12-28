package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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

import com.agentesocial.portalrdp.dominio.Departamento;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.OrigenRegistro;
import com.agentesocial.portalrdp.dominio.RegistroTiempo;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.RegistroTiempoRepository;

@ExtendWith(MockitoExtension.class)
class AsistenciaServiceTest {

    private static final Instant AHORA = Instant.parse("2026-10-30T12:00:00Z");
    private static final String ZONA = "America/Mexico_City";

    @Mock
    private EmpleadoService empleadoService;
    @Mock
    private RegistroTiempoRepository registroRepository;
    @Mock
    private com.agentesocial.portalrdp.repositorio.MovimientoVacacionesRepository movimientoRepository;
    @Mock
    private NominaService nominaService;
    @Mock
    private RecompensaService recompensaService;

    private AsistenciaService servicio;
    private Empleado empleado;

    @BeforeEach
    void preparar() {
        PropiedadesAsistencia propiedades = new PropiedadesAsistencia();
        propiedades.setPeriodoInicio(LocalDate.of(2026, 9, 21));
        propiedades.setPeriodoDias(14);
        servicio = new AsistenciaService(empleadoService, registroRepository, movimientoRepository, nominaService,
                recompensaService, propiedades, Clock.fixed(AHORA, ZoneOffset.UTC));

        Departamento dep = new Departamento("Soporte", "SOP", null);
        ReflectionTestUtils.setField(dep, "id", 10L);
        Usuario usuario = new Usuario("Ana", "ana@healthcarepi.com", dep);
        ReflectionTestUtils.setField(usuario, "id", 1L);
        empleado = new Empleado(usuario, ZONA, LocalDate.of(2026, 1, 1));
        ReflectionTestUtils.setField(empleado, "id", 7L);
        when(empleadoService.obtener(1L)).thenReturn(empleado);
    }

    @Test
    void entrarCreaJornadaAbiertaConFechaLocal() {
        when(registroRepository.findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(7L)).thenReturn(Optional.empty());

        servicio.entrar(1L);

        ArgumentCaptor<RegistroTiempo> captor = ArgumentCaptor.forClass(RegistroTiempo.class);
        verify(registroRepository).save(captor.capture());
        RegistroTiempo guardado = captor.getValue();
        assertThat(guardado.getEntradaEn()).isEqualTo(AHORA);
        assertThat(guardado.estaAbierto()).isTrue();
        assertThat(guardado.getOrigen()).isEqualTo(OrigenRegistro.EMPLEADO);
        assertThat(guardado.getFechaLaboral())
                .isEqualTo(LocalDate.ofInstant(AHORA, ZoneId.of(ZONA)));
    }

    @Test
    void entrarRechazaSiYaHayJornadaAbierta() {
        RegistroTiempo abierto = new RegistroTiempo(empleado, AHORA.minusSeconds(3600),
                LocalDate.of(2026, 10, 30), OrigenRegistro.EMPLEADO);
        when(registroRepository.findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(7L)).thenReturn(Optional.of(abierto));

        assertThatThrownBy(() -> servicio.entrar(1L)).isInstanceOf(ReglaNegocioException.class);
        verify(registroRepository, never()).save(any());
    }

    @Test
    void salirCierraLaJornadaAbierta() {
        RegistroTiempo abierto = new RegistroTiempo(empleado, AHORA.minusSeconds(3600),
                LocalDate.of(2026, 10, 30), OrigenRegistro.EMPLEADO);
        when(registroRepository.findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(7L)).thenReturn(Optional.of(abierto));

        servicio.salir(1L);

        assertThat(abierto.getSalidaEn()).isEqualTo(AHORA);
        assertThat(abierto.estaAbierto()).isFalse();
        verify(registroRepository).save(abierto);
    }

    @Test
    void salirRechazaSiNoHayJornadaAbierta() {
        when(registroRepository.findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.salir(1L)).isInstanceOf(ReglaNegocioException.class);
        verify(registroRepository, never()).save(any());
    }

    @Test
    void estadoSumaSoloLasJornadasCerradasYNoMuestraDuracionAbierta() {
        // Una jornada cerrada de 2h y una abierta hace 1h (sigue corriendo).
        RegistroTiempo cerrada = new RegistroTiempo(empleado, AHORA.minusSeconds(5 * 3600),
                LocalDate.of(2026, 10, 30), OrigenRegistro.EMPLEADO);
        cerrada.setSalidaEn(AHORA.minusSeconds(3 * 3600));
        RegistroTiempo abierta = new RegistroTiempo(empleado, AHORA.minusSeconds(3600),
                LocalDate.of(2026, 10, 30), OrigenRegistro.EMPLEADO);
        when(registroRepository.findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(7L)).thenReturn(Optional.of(abierta));
        when(registroRepository.findByEmpleado_IdAndFechaLaboralOrderByEntradaEnAsc(anyLong(), any()))
                .thenReturn(List.of(cerrada, abierta));

        EstadoFichajeVista vista = servicio.estado(1L);

        assertThat(vista.fichado()).isTrue();
        // El total de hoy cuenta solo la jornada cerrada (2h); la abierta no corre.
        assertThat(vista.totalHoyTexto()).isEqualTo("2.00 h");
        assertThat(vista.hoy()).hasSize(2);
        RegistroTiempoVista abiertaVista = vista.hoy().stream().filter(RegistroTiempoVista::abierto).findFirst().orElseThrow();
        assertThat(abiertaVista.salidaTexto()).isEqualTo("—");
        assertThat(abiertaVista.duracionTexto()).isEqualTo("—");
    }

    @Test
    void timesheetAgrupaPorPeriodoYMuestraElDiaDeLaSemana() {
        // 2026-09-28 es lunes; periodo que contiene al 2026-10-01 es 21/09–04/10.
        RegistroTiempo jornada = new RegistroTiempo(empleado, Instant.parse("2026-09-28T14:00:00Z"),
                LocalDate.of(2026, 9, 28), OrigenRegistro.EMPLEADO);
        jornada.setSalidaEn(Instant.parse("2026-09-28T16:00:00Z")); // 2h
        when(registroRepository.findByEmpleado_IdAndFechaLaboralBetweenAndAnuladoEnIsNullOrderByEntradaEnAsc(
                7L, LocalDate.of(2026, 9, 21), LocalDate.of(2026, 10, 4)))
                .thenReturn(List.of(jornada));
        when(nominaService.estimadoEmpleado(eq(7L), eq(LocalDate.of(2026, 10, 1)), anyLong()))
                .thenReturn(new EstimadoPeriodo("$200.00 USD", false));

        TimesheetVista ts = servicio.timesheet(1L, LocalDate.of(2026, 10, 1));

        assertThat(ts.periodoTexto()).isEqualTo("21/09/2026 – 04/10/2026");
        assertThat(ts.anteriorIso()).isEqualTo("2026-09-07");
        assertThat(ts.siguienteIso()).isEqualTo("2026-10-05");
        assertThat(ts.totalTexto()).isEqualTo("2.00 h");
        assertThat(ts.generadoTexto()).isEqualTo("$200.00 USD");
        assertThat(ts.periodoCerrado()).isFalse();
        // Un solo día, con su subtotal, y la jornada agrupada dentro.
        assertThat(ts.dias()).hasSize(1);
        assertThat(ts.dias().get(0).diaSemana()).isEqualTo("Lunes");
        assertThat(ts.dias().get(0).totalTexto()).isEqualTo("2.00 h");
        assertThat(ts.dias().get(0).punches()).hasSize(1);
    }

    @Test
    void entrarRechazaSiElEmpleadoEstaInactivo() {
        empleado.setActivo(false);

        assertThatThrownBy(() -> servicio.entrar(1L)).isInstanceOf(ReglaNegocioException.class);
        verify(registroRepository, never()).save(any());
    }
}
