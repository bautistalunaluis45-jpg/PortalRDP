package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.agentesocial.portalrdp.dominio.AmbitoRegla;
import com.agentesocial.portalrdp.dominio.ConfiguracionRecompensa;
import com.agentesocial.portalrdp.dominio.Departamento;
import com.agentesocial.portalrdp.dominio.EsquemaVacaciones;
import com.agentesocial.portalrdp.dominio.ReglaVacaciones;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.MovimientoVacaciones;
import com.agentesocial.portalrdp.dominio.ProgresoRecompensa;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.repositorio.ConfiguracionRecompensaRepository;
import com.agentesocial.portalrdp.repositorio.EmpleadoRepository;
import com.agentesocial.portalrdp.repositorio.MovimientoVacacionesRepository;
import com.agentesocial.portalrdp.repositorio.ProgresoRecompensaRepository;
import com.agentesocial.portalrdp.repositorio.RegistroTiempoRepository;
import com.agentesocial.portalrdp.repositorio.ReglaVacacionesRepository;

@ExtendWith(MockitoExtension.class)
class RecompensaServiceTest {

    private static final Instant AHORA = Instant.parse("2026-12-28T12:00:00Z");
    private static final String ZONA = "America/Denver";

    @Mock private EmpleadoService empleadoService;
    @Mock private EmpleadoRepository empleadoRepository;
    @Mock private RegistroTiempoRepository registroRepository;
    @Mock private ConfiguracionRecompensaRepository configRepository;
    @Mock private ProgresoRecompensaRepository progresoRepository;
    @Mock private MovimientoVacacionesRepository movimientoRepository;
    @Mock private ReglaVacacionesRepository reglaRepository;

    private RecompensaService servicio;
    private Empleado empleado;

    @BeforeEach
    void preparar() {
        servicio = new RecompensaService(empleadoService, empleadoRepository, registroRepository,
                configRepository, progresoRepository, movimientoRepository, reglaRepository,
                Clock.fixed(AHORA, ZoneOffset.UTC));

        Departamento dep = new Departamento("Soporte", "SOP", null);
        ReflectionTestUtils.setField(dep, "id", 10L);
        Usuario usuario = new Usuario("Ana", "ana@healthcarepi.com", dep);
        ReflectionTestUtils.setField(usuario, "id", 1L);
        empleado = new Empleado(usuario, ZONA, LocalDate.of(2026, 1, 1));
        ReflectionTestUtils.setField(empleado, "id", 7L);
    }

    @Test
    void canjeConSaldoSuficienteGuardaYBloqueaElEmpleado() {
        when(empleadoService.obtener(1L)).thenReturn(empleado);
        when(movimientoRepository.saldoCentesimas(7L)).thenReturn(500L); // 5 h disponibles

        servicio.canjear(1L, LocalDate.of(2026, 12, 31), "2", "Puente");

        // El bloqueo pesimista por empleado debe tomarse para serializar el canje.
        verify(empleadoRepository).bloquearPorId(7L);
        verify(movimientoRepository).save(org.mockito.ArgumentMatchers.any(MovimientoVacaciones.class));
    }

    @Test
    void canjeSinSaldoSuficienteSeRechazaYNoGuarda() {
        when(empleadoService.obtener(1L)).thenReturn(empleado);
        when(movimientoRepository.saldoCentesimas(7L)).thenReturn(100L); // 1 h, insuficiente para 2 h

        assertThatThrownBy(() -> servicio.canjear(1L, LocalDate.of(2026, 12, 31), "2", null))
                .isInstanceOf(ReglaNegocioException.class);

        verify(empleadoRepository).bloquearPorId(7L); // se bloquea antes de leer el saldo
        verify(movimientoRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void canjeConFechaNoPosteriorAHoySeRechaza() {
        when(empleadoService.obtener(1L)).thenReturn(empleado);
        assertThatThrownBy(() -> servicio.canjear(1L, LocalDate.of(2026, 12, 28), "1", null))
                .isInstanceOf(ReglaNegocioException.class);
        verify(movimientoRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void ajusteNegativoQueDejariaSaldoNegativoSeRechaza() {
        when(empleadoRepository.findById(7L)).thenReturn(Optional.of(empleado));
        when(movimientoRepository.saldoCentesimas(7L)).thenReturn(100L); // 1 h

        assertThatThrownBy(() -> servicio.ajuste(7L, "-2", "Corrección", 99L))
                .isInstanceOf(ReglaNegocioException.class);

        verify(empleadoRepository).bloquearPorId(7L);
        verify(movimientoRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void recalcularRetiraElCreditoNoGastadoCuandoBajanLasHoras() {
        // Config: 1 crédito por cada 4000 centésimas trabajadas. Sin horas trabajadas ahora
        // (todas anuladas) → 0 créditos debidos, pero ya se habían otorgado 2.
        when(registroRepository.findByEmpleado_IdAndSalidaEnIsNotNullAndAnuladoEnIsNull(7L))
                .thenReturn(java.util.List.of());
        when(reglaRepository.findByAmbitoAndReferenciaId(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any())).thenReturn(Optional.empty());
        when(configRepository.findById(ConfiguracionRecompensa.ID))
                .thenReturn(Optional.of(new ConfiguracionRecompensa(4000)));
        ProgresoRecompensa progreso = new ProgresoRecompensa(empleado);
        progreso.setCreditosOtorgados(2);
        when(progresoRepository.findByEmpleado_Id(7L)).thenReturn(Optional.of(progreso));
        when(movimientoRepository.saldoCentesimas(7L)).thenReturn(100L); // solo 1 h disponible (1 ya canjeada)

        servicio.recalcular(empleado);

        verify(empleadoRepository).bloquearPorId(7L);
        ArgumentCaptor<MovimientoVacaciones> captor = ArgumentCaptor.forClass(MovimientoVacaciones.class);
        verify(movimientoRepository).save(captor.capture());
        // Solo se retira 1 h (la no canjeada); la otra queda como desfase.
        assertThat(captor.getValue().getCentesimas()).isEqualTo(-100);
        assertThat(progreso.getCreditosOtorgados()).isEqualTo(1);
    }

    @Test
    void recalcularNoRetiraSiElCreditoYaSeGasto() {
        when(registroRepository.findByEmpleado_IdAndSalidaEnIsNotNullAndAnuladoEnIsNull(7L))
                .thenReturn(java.util.List.of());
        when(reglaRepository.findByAmbitoAndReferenciaId(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any())).thenReturn(Optional.empty());
        when(configRepository.findById(ConfiguracionRecompensa.ID))
                .thenReturn(Optional.of(new ConfiguracionRecompensa(4000)));
        ProgresoRecompensa progreso = new ProgresoRecompensa(empleado);
        progreso.setCreditosOtorgados(2);
        when(progresoRepository.findByEmpleado_Id(7L)).thenReturn(Optional.of(progreso));
        when(movimientoRepository.saldoCentesimas(7L)).thenReturn(0L); // todo canjeado: nada que retirar

        servicio.recalcular(empleado);

        verify(movimientoRepository, never()).save(org.mockito.ArgumentMatchers.any());
        assertThat(progreso.getCreditosOtorgados()).isEqualTo(2); // la marca de agua no baja
    }

    // --- Reglas de vacaciones (resolución y asignación fija) ---

    @Test
    void reglaEfectivaUsuarioGanaSobreDeptoYGlobal() {
        ReglaVacaciones rUsuario = new ReglaVacaciones(AmbitoRegla.USUARIO, 1L);
        rUsuario.comoAsignacionFija(6, 99L);
        when(reglaRepository.findByAmbitoAndReferenciaId(AmbitoRegla.USUARIO, 1L)).thenReturn(Optional.of(rUsuario));

        RecompensaService.ReglaEfectiva e = servicio.reglaEfectiva(empleado);

        assertThat(e.esquema()).isEqualTo(EsquemaVacaciones.ASIGNACION_FIJA);
        assertThat(e.diasPorAnio()).isEqualTo(6);
    }

    @Test
    void reglaEfectivaCaeAlDepartamentoSiNoHayOverrideDeUsuario() {
        when(reglaRepository.findByAmbitoAndReferenciaId(AmbitoRegla.USUARIO, 1L)).thenReturn(Optional.empty());
        ReglaVacaciones rDepto = new ReglaVacaciones(AmbitoRegla.DEPARTAMENTO, 10L);
        rDepto.comoAcumulacion(2000, 99L);
        when(reglaRepository.findByAmbitoAndReferenciaId(AmbitoRegla.DEPARTAMENTO, 10L)).thenReturn(Optional.of(rDepto));

        RecompensaService.ReglaEfectiva e = servicio.reglaEfectiva(empleado);

        assertThat(e.esquema()).isEqualTo(EsquemaVacaciones.ACUMULACION);
        assertThat(e.centesimasPorCredito()).isEqualTo(2000);
    }

    @Test
    void asignacionFijaOtorgaLaBolsaDelAnioYMarcaElAnio() {
        ReglaVacaciones rUsuario = new ReglaVacaciones(AmbitoRegla.USUARIO, 1L);
        rUsuario.comoAsignacionFija(6, 99L);
        when(reglaRepository.findByAmbitoAndReferenciaId(AmbitoRegla.USUARIO, 1L)).thenReturn(Optional.of(rUsuario));
        ProgresoRecompensa progreso = new ProgresoRecompensa(empleado); // ultimoAnioAsignado null
        when(progresoRepository.findByEmpleado_Id(7L)).thenReturn(Optional.of(progreso));
        when(movimientoRepository.saldoCentesimas(7L)).thenReturn(0L);

        servicio.recalcular(empleado);

        ArgumentCaptor<MovimientoVacaciones> captor = ArgumentCaptor.forClass(MovimientoVacaciones.class);
        verify(movimientoRepository).save(captor.capture());
        // 6 días × 8 h × 100 centésimas = 4800.
        assertThat(captor.getValue().getCentesimas()).isEqualTo(4800);
        assertThat(progreso.getUltimoAnioAsignado()).isEqualTo(2026);
    }

    @Test
    void asignacionFijaNoVuelveAOtorgarEnElMismoAnio() {
        ReglaVacaciones rUsuario = new ReglaVacaciones(AmbitoRegla.USUARIO, 1L);
        rUsuario.comoAsignacionFija(6, 99L);
        when(reglaRepository.findByAmbitoAndReferenciaId(AmbitoRegla.USUARIO, 1L)).thenReturn(Optional.of(rUsuario));
        ProgresoRecompensa progreso = new ProgresoRecompensa(empleado);
        progreso.setUltimoAnioAsignado(2026); // ya otorgado este año
        when(progresoRepository.findByEmpleado_Id(7L)).thenReturn(Optional.of(progreso));

        servicio.recalcular(empleado);

        verify(movimientoRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }
}
