package com.agentesocial.portalrdp.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.agentesocial.portalrdp.dominio.Empleado;

public interface EmpleadoRepository extends JpaRepository<Empleado, Long> {

    /** Perfil de empleado de un usuario del portal (si ya fue provisionado). */
    Optional<Empleado> findByUsuario_Id(Long usuarioId);

    /** Todos los empleados con su usuario y departamento, ordenados por nombre (roster). */
    @Query("select e from Empleado e join fetch e.usuario u join fetch u.departamento order by u.nombre")
    List<Empleado> listarConUsuario();
}
