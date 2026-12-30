package com.agentesocial.portalrdp.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.agentesocial.portalrdp.dominio.ContactoEmpleado;
import com.agentesocial.portalrdp.dominio.Departamento;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.infraestructura.Cifrador;
import com.agentesocial.portalrdp.repositorio.ContactoEmpleadoRepository;
import com.agentesocial.portalrdp.repositorio.EmpleadoRepository;

@ExtendWith(MockitoExtension.class)
class ContactoServiceTest {

    @Mock private EmpleadoRepository empleadoRepository;
    @Mock private ContactoEmpleadoRepository contactoRepository;
    @Mock private Cifrador cifrador;

    private ContactoService servicio;
    private Empleado empleado;

    @BeforeEach
    void preparar() {
        servicio = new ContactoService(empleadoRepository, contactoRepository, cifrador);
        Departamento dep = new Departamento("Soporte", "SOP", null);
        Usuario usuario = new Usuario("Ana", "ana@healthcarepi.com", dep);
        empleado = new Empleado(usuario, "America/Denver", LocalDate.of(2026, 1, 1));
        ReflectionTestUtils.setField(empleado, "id", 7L);
        when(empleadoRepository.findById(7L)).thenReturn(Optional.of(empleado));
        when(contactoRepository.findByEmpleado_Id(7L)).thenReturn(Optional.empty());
    }

    @Test
    void guardarCifraElNumeroDeCuenta() {
        when(cifrador.cifrar("ES1234")).thenReturn(new byte[]{1, 2, 3});

        servicio.guardar(7L, "México", "Ana", "Ruiz", "ES1234", "Calle 1",
                LocalDate.of(1990, 5, 1), "BBVA", 99L);

        ArgumentCaptor<ContactoEmpleado> captor = ArgumentCaptor.forClass(ContactoEmpleado.class);
        verify(contactoRepository).save(captor.capture());
        verify(cifrador).cifrar("ES1234");
        assertThat(captor.getValue().tieneCuenta()).isTrue();
        assertThat(captor.getValue().getPais()).isEqualTo("México");
        assertThat(captor.getValue().getApellido()).isEqualTo("Ruiz");
    }

    @Test
    void numeroDeCuentaVacioNoSeCifraYQuedaNulo() {
        servicio.guardar(7L, "México", null, null, "   ", null, null, null, 99L);

        ArgumentCaptor<ContactoEmpleado> captor = ArgumentCaptor.forClass(ContactoEmpleado.class);
        verify(contactoRepository).save(captor.capture());
        verify(cifrador, never()).cifrar(any());
        assertThat(captor.getValue().tieneCuenta()).isFalse();
    }
}
