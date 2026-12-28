package com.agentesocial.portalrdp.web;

import java.net.URI;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Manejo transversal de errores de las pantallas /web/**. Convierte los choques de
 * integridad de datos (índices únicos, p. ej. dos jornadas abiertas por doble clic o
 * dos cierres de nómina del mismo periodo a la vez) en un mensaje amable con
 * redirección, en lugar de un HTTP 500 crudo. La integridad la garantiza la base de
 * datos; aquí solo se traduce la excepción a una experiencia aceptable.
 */
@ControllerAdvice(basePackages = "com.agentesocial.portalrdp.web")
public class ErroresWebAdvice {

    @ExceptionHandler(DataIntegrityViolationException.class)
    public String conflictoDeDatos(HttpServletRequest peticion, RedirectAttributes flash) {
        flash.addFlashAttribute("error",
                "La operación chocó con otra en curso. Revisa el estado actual y vuelve a intentarlo.");
        return "redirect:" + destinoSeguro(peticion);
    }

    /**
     * Devuelve únicamente la ruta (path + query) del Referer para volver a la misma
     * pantalla. Se descartan esquema y host, de modo que nunca se redirige a un sitio
     * externo (evita redirección abierta); si no hay Referer utilizable, va al inicio.
     */
    private static String destinoSeguro(HttpServletRequest peticion) {
        String referer = peticion.getHeader("Referer");
        if (referer != null && !referer.isBlank()) {
            try {
                URI uri = URI.create(referer);
                String path = uri.getPath();
                if (path != null && path.startsWith("/")) {
                    return uri.getRawQuery() != null ? path + "?" + uri.getRawQuery() : path;
                }
            } catch (IllegalArgumentException refererMalformado) {
                // Cae al inicio.
            }
        }
        return "/";
    }
}
