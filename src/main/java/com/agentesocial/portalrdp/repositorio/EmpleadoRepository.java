package com.agentesocial.portalrdp.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.agentesocial.portalrdp.dominio.Empleado;

import jakarta.persistence.LockModeType;

public interface EmpleadoRepository extends JpaRepository<Empleado, Long> {

    /** Perfil de empleado de un usuario del portal (si ya fue provisionado). */
    Optional<Empleado> findByUsuario_Id(Long usuarioId);

    /** Todos los empleados con su usuario y departamento, ordenados por nombre (roster). */
    @Query("select e from Empleado e join fetch e.usuario u join fetch u.departamento order by u.nombre")
    List<Empleado> listarConUsuario();

    /**
     * Toma un bloqueo de escritura (SELECT ... FOR UPDATE) sobre la fila del empleado.
     * Se usa como mutex por empleado para serializar las operaciones del banco de
     * vacaciones (acumular/canjear/ajustar), que leen el saldo y luego escriben: sin
     * este bloqueo dos transacciones concurrentes pueden leer el mismo saldo y dejarlo
     * en negativo o duplicar una acumulación. Debe invocarse dentro de una transacción.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Empleado e where e.id = :id")
    Optional<Empleado> bloquearPorId(@Param("id") Long id);
}
