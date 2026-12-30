package com.agentesocial.portalrdp.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agentesocial.portalrdp.dominio.ContactoEmpleado;

public interface ContactoEmpleadoRepository extends JpaRepository<ContactoEmpleado, Long> {

    Optional<ContactoEmpleado> findByEmpleado_Id(Long empleadoId);

    List<ContactoEmpleado> findByEmpleado_IdIn(List<Long> empleadoIds);
}
