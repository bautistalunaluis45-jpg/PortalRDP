package com.agentesocial.portalrdp.infraestructura;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.agentesocial.portalrdp.servicio.EmpleadoService;

/**
 * Al arrancar garantiza que todo usuario del portal tenga perfil de empleado
 * (todos los usuarios son empleados, incluidos admin y managers), de modo que
 * aparezcan en Supervisión aunque nunca hayan fichado. Idempotente. En el perfil
 * "dev" se ordena despues del seed para cubrir tambien los usuarios semilla.
 */
@Component
@Order(100)
public class PerfilesEmpleadoRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PerfilesEmpleadoRunner.class);

    private final EmpleadoService empleadoService;

    public PerfilesEmpleadoRunner(EmpleadoService empleadoService) {
        this.empleadoService = empleadoService;
    }

    @Override
    public void run(ApplicationArguments args) {
        int creados = empleadoService.asegurarPerfilDeTodos();
        if (creados > 0) {
            log.info("Perfiles de empleado creados para usuarios sin perfil: {}", creados);
        }
    }
}
