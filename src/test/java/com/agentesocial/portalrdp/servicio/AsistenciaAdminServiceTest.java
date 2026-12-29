package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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

import com.agentesocial.portalrdp.dominio.CorreccionRegistro;
import com.agentesocial.portalrdp.dominio.Departamento;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.OrigenRegistro;
import com.agentesocial.portalrdp.dominio.RegistroTiempo;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.CorreccionRegistroRepository;
import com.agentesocial.portalrdp.repositorio.EmpleadoRepository;
import com.agentesocial.portalrdp.repositorio.RegistroTiempoRepository;

@ExtendWith(MockitoExtension.class)
class AsistenciaAdminServiceTest {

    private static final Instant AHORA = Instant.parse("2026-10-30T18:00:00Z");
    private static final String ZONA = "America/Mexico_City";
    private static final long ACTOR_ID = 99L;
    private static final String ACTOR = "admin@healthcarepi.com";

    @Mock
    private EmpleadoRepository empleadoRepository;
    @Mock
    private RegistroTiempoRepository registroRepository;
    @Mock
    private CorreccionRegistroRepository correccionRepository;
    @Mock
    private AuditoriaService auditoriaService;
    @Mock
    private RecompensaService recompensaService;

    private AsistenciaAdminService servicio;
    private Empleado empleado;

    @BeforeEach
    void preparar() {
        PropiedadesAsistencia propiedades = new PropiedadesAsistencia();
        propiedades.setZonaHorariaPorDefecto(ZONA);
        servicio = new AsistenciaAdminService(empleadoRepository, registroRepository, correccionRepository,
                auditoriaService, recompensaService, propiedades, Clock.fixed(AHORA, ZoneOffset.UTC));

        Departamento dep = new Departamento("Soporte", "SOP", null);
        ReflectionTestUtils.setField(dep, "id", 10L);
        Usuario usuario = new Usuario("Ana", "ana@healthcarepi.com", dep);
        ReflectionTestUtils.setField(usuario, "id", 1L);
        empleado = new Empleado(usuario, ZONA, LocalDate.of(2026, 1, 1));
        ReflectionTestUtils.setField(empleado, "id", 7L);
    }

    private RegistroTiempo registro(long id, Instant entrada, Instant salida) {
        RegistroTiempo r = new RegistroTiempo(empleado, entrada,
                LocalDate.of(2026, 10, 30), OrigenRegistro.EMPLEADO);
        if (salida != null) {
            r.setSalidaEn(salida);
        }
        ReflectionTestUtils.setField(r, "id", id);
        return r;
    }

    @Test
    void ficharEntradaCreaJornadaAdminYAudita() {
        when(empleadoRepository.findById(7L)).thenReturn(Optional.of(empleado));
        when(registroRepository.findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(7L))
                .thenReturn(Optional.empty());

        servicio.ficharEntradaEmpleado(7L, ACTOR_ID, ACTOR);

        ArgumentCaptor<RegistroTiempo> captor = ArgumentCaptor.forClass(RegistroTiempo.class);
        verify(registroRepository).save(captor.capture());
        assertThat(captor.getValue().getOrigen()).isEqualTo(OrigenRegistro.ADMIN);
        assertThat(captor.getValue().estaAbierto()).isTrue();
        verify(auditoriaService).asistenciaFichajeAdmin(eq(ACTOR_ID), eq(ACTOR), eq(1L), anyString());
    }

    @Test
    void ficharEntradaRechazaSiYaHayJornadaAbierta() {
        when(empleadoRepository.findById(7L)).thenReturn(Optional.of(empleado));
        when(registroRepository.findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(7L))
                .thenReturn(Optional.of(registro(1L, AHORA.minusSeconds(3600), null)));

        assertThatThrownBy(() -> servicio.ficharEntradaEmpleado(7L, ACTOR_ID, ACTOR))
                .isInstanceOf(ReglaNegocioException.class);
        verify(registroRepository, never()).save(any());
    }

    @Test
    void ficharSalidaCierraLaJornada() {
        RegistroTiempo abierto = registro(5L, AHORA.minusSeconds(3600), null);
        when(empleadoRepository.findById(7L)).thenReturn(Optional.of(empleado));
        when(registroRepository.findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(7L))
                .thenReturn(Optional.of(abierto));

        servicio.ficharSalidaEmpleado(7L, ACTOR_ID, ACTOR);

        assertThat(abierto.getSalidaEn()).isEqualTo(AHORA);
        verify(registroRepository).save(abierto);
        // Cerrar la jornada materializa horas: debe recalcular recompensas (como registroManual).
        verify(recompensaService).recalcular(empleado);
        verify(auditoriaService).asistenciaFichajeAdmin(eq(ACTOR_ID), eq(ACTOR), eq(1L), anyString());
    }

    @Test
    void registroManualValidaQueSalidaSeaPosterior() {
        when(empleadoRepository.findById(7L)).thenReturn(Optional.of(empleado));

        assertThatThrownBy(() -> servicio.registroManual(7L,
                "2026-10-30T12:00", "2026-10-30T11:00", "motivo", ACTOR_ID, ACTOR))
                .isInstanceOf(ReglaNegocioException.class);
        verify(registroRepository, never()).save(any());
    }

    @Test
    void registroManualGuardaJornadaCerradaYAudita() {
        when(empleadoRepository.findById(7L)).thenReturn(Optional.of(empleado));

        servicio.registroManual(7L, "2026-10-30T08:00", "2026-10-30T12:00", "olvido", ACTOR_ID, ACTOR);

        ArgumentCaptor<RegistroTiempo> captor = ArgumentCaptor.forClass(RegistroTiempo.class);
        verify(registroRepository).save(captor.capture());
        assertThat(captor.getValue().getOrigen()).isEqualTo(OrigenRegistro.ADMIN);
        assertThat(captor.getValue().estaAbierto()).isFalse();
        verify(auditoriaService).asistenciaRegistroManual(eq(ACTOR_ID), eq(ACTOR), eq(1L), anyString());
    }

    @Test
    void corregirGuardaHistorialConValoresAnterioresYActualiza() {
        RegistroTiempo r = registro(50L, AHORA.minusSeconds(5 * 3600), AHORA.minusSeconds(3600));
        Instant entradaOriginal = r.getEntradaEn();
        Instant salidaOriginal = r.getSalidaEn();
        when(registroRepository.findById(50L)).thenReturn(Optional.of(r));

        servicio.corregir(50L, "2026-10-30T08:30", "2026-10-30T12:30", "ajuste", ACTOR_ID, ACTOR);

        ArgumentCaptor<CorreccionRegistro> captor = ArgumentCaptor.forClass(CorreccionRegistro.class);
        verify(correccionRepository).save(captor.capture());
        assertThat(captor.getValue().getEntradaAnterior()).isEqualTo(entradaOriginal);
        assertThat(captor.getValue().getSalidaAnterior()).isEqualTo(salidaOriginal);
        assertThat(captor.getValue().getMotivo()).isEqualTo("ajuste");
        // El registro quedo con la nueva entrada.
        assertThat(r.getEntradaEn()).isNotEqualTo(entradaOriginal);
        verify(auditoriaService).asistenciaCorreccion(eq(ACTOR_ID), eq(ACTOR), eq(1L), anyString());
    }

    @Test
    void ajustarHorasSumaDesplazandoLaSalida() {
        // Jornada de 1 h (entrada hace 1h, salida ahora).
        RegistroTiempo r = registro(50L, AHORA.minusSeconds(3600), AHORA);
        Instant salidaOriginal = r.getSalidaEn();
        when(registroRepository.findById(50L)).thenReturn(Optional.of(r));

        servicio.ajustarHoras(50L, 2.0, "faltaban 2 h", ACTOR_ID, ACTOR);

        // La salida se movió +2 h; la entrada no cambió.
        assertThat(r.getSalidaEn()).isEqualTo(salidaOriginal.plusSeconds(7200));
        verify(correccionRepository).save(any(CorreccionRegistro.class));
        verify(recompensaService).recalcular(empleado);
        verify(auditoriaService).asistenciaCorreccion(eq(ACTOR_ID), eq(ACTOR), eq(1L), anyString());
    }

    @Test
    void ajustarHorasRechazaSiDejaLaJornadaEnNegativo() {
        // Jornada de 1 h; restar 2 h la dejaría negativa.
        RegistroTiempo r = registro(50L, AHORA.minusSeconds(3600), AHORA);
        when(registroRepository.findById(50L)).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> servicio.ajustarHoras(50L, -2.0, "x", ACTOR_ID, ACTOR))
                .isInstanceOf(ReglaNegocioException.class);
        verify(correccionRepository, never()).save(any());
    }

    @Test
    void corregirRechazaJornadaAnulada() {
        RegistroTiempo r = registro(50L, AHORA.minusSeconds(5 * 3600), AHORA.minusSeconds(3600));
        r.anular(AHORA, ACTOR_ID, "anulada");
        when(registroRepository.findById(50L)).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> servicio.corregir(50L, "2026-10-30T08:30", "2026-10-30T12:30", "x", ACTOR_ID, ACTOR))
                .isInstanceOf(ReglaNegocioException.class);
        verify(correccionRepository, never()).save(any());
    }

    @Test
    void anularMarcaLaJornadaYAudita() {
        RegistroTiempo r = registro(60L, AHORA.minusSeconds(5 * 3600), AHORA.minusSeconds(3600));
        when(registroRepository.findById(60L)).thenReturn(Optional.of(r));

        servicio.anular(60L, "error de fichaje", ACTOR_ID, ACTOR);

        assertThat(r.estaAnulado()).isTrue();
        assertThat(r.getMotivoAnulacion()).isEqualTo("error de fichaje");
        assertThat(r.getAnuladoPorId()).isEqualTo(ACTOR_ID);
        verify(auditoriaService).asistenciaAnulacion(eq(ACTOR_ID), eq(ACTOR), eq(1L), anyString());
    }

    @Test
    void anularRechazaSiYaEstaAnulada() {
        RegistroTiempo r = registro(60L, AHORA.minusSeconds(5 * 3600), AHORA.minusSeconds(3600));
        r.anular(AHORA, ACTOR_ID, "ya");
        when(registroRepository.findById(60L)).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> servicio.anular(60L, "otra vez", ACTOR_ID, ACTOR))
                .isInstanceOf(ReglaNegocioException.class);
        verify(registroRepository, never()).save(any());
    }
}
