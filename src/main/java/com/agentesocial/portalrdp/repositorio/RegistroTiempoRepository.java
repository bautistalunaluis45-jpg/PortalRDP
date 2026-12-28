package com.agentesocial.portalrdp.repositorio;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.agentesocial.portalrdp.dominio.RegistroTiempo;

public interface RegistroTiempoRepository
        extends JpaRepository<RegistroTiempo, Long>, JpaSpecificationExecutor<RegistroTiempo> {

    /** Jornada abierta (sin salida y no anulada) del empleado, si la hay. */
    Optional<RegistroTiempo> findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(Long empleadoId);

    /** Jornadas de un dia laboral concreto del empleado, en orden cronologico. */
    List<RegistroTiempo> findByEmpleado_IdAndFechaLaboralOrderByEntradaEnAsc(Long empleadoId, LocalDate fechaLaboral);

    /** Historial reciente del empleado (mas nuevas primero). */
    List<RegistroTiempo> findByEmpleado_IdOrderByEntradaEnDesc(Long empleadoId, Pageable pageable);

    /** Jornadas (no anuladas) del empleado dentro de un periodo, en orden cronologico (timesheet). */
    List<RegistroTiempo> findByEmpleado_IdAndFechaLaboralBetweenAndAnuladoEnIsNullOrderByEntradaEnAsc(
            Long empleadoId, LocalDate inicio, LocalDate fin);

    /** Todas las jornadas abiertas ahora mismo (no anuladas), para la vista "en vivo". */
    List<RegistroTiempo> findBySalidaEnIsNullAndAnuladoEnIsNullOrderByEntradaEnAsc();

    /** Jornadas de un dia (no anuladas), para el resumen del dia. */
    List<RegistroTiempo> findByFechaLaboralAndAnuladoEnIsNull(LocalDate fecha);

    /** Ultima entrada (no anulada) de cada empleado: filas {empleadoId, maxEntradaEn}. Evita N+1 en el roster. */
    @Query("select r.empleado.id, max(r.entradaEn) from RegistroTiempo r "
            + "where r.anuladoEn is null group by r.empleado.id")
    List<Object[]> ultimaEntradaPorEmpleado();

    /** Fechas laborales en las que el empleado trabajo (jornadas no anuladas) desde una fecha. */
    @Query("select distinct r.fechaLaboral from RegistroTiempo r "
            + "where r.empleado.id = :empleadoId and r.anuladoEn is null and r.fechaLaboral >= :desde "
            + "order by r.fechaLaboral desc")
    List<LocalDate> fechasTrabajadas(@Param("empleadoId") Long empleadoId, @Param("desde") LocalDate desde);

    /** Jornadas cerradas y no anuladas de un periodo (para la nomina). */
    List<RegistroTiempo> findByFechaLaboralBetweenAndSalidaEnIsNotNullAndAnuladoEnIsNull(
            LocalDate inicio, LocalDate fin);

    /** Todas las jornadas cerradas y no anuladas del empleado (para acumular recompensas). */
    List<RegistroTiempo> findByEmpleado_IdAndSalidaEnIsNotNullAndAnuladoEnIsNull(Long empleadoId);

    /** Fecha laboral más antigua registrada (no anulada), para el selector de años de la analítica. */
    @Query("select min(r.fechaLaboral) from RegistroTiempo r where r.anuladoEn is null")
    LocalDate primeraFechaLaboral();

    /** Jornadas abiertas (no anuladas) en un periodo: impiden cerrar la nomina. */
    long countByFechaLaboralBetweenAndSalidaEnIsNullAndAnuladoEnIsNull(LocalDate inicio, LocalDate fin);
}
