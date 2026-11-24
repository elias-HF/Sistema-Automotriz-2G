package com.example.automotriz.security;

import com.example.automotriz.repository.EmpleadoRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class LoginFailureHandler implements AuthenticationFailureHandler {
    private final LoginAttemptService intentos;
    private final EmpleadoRepository empleadoRepository;

    public LoginFailureHandler(LoginAttemptService intentos, EmpleadoRepository empleadoRepository) {
        this.intentos = intentos;
        this.empleadoRepository = empleadoRepository;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest req, HttpServletResponse res,
                                        AuthenticationException ex) throws IOException {
        String base = req.getContextPath() + "/login";

        // Cuenta ya bloqueada (aunque la contraseña sea correcta)
        if (ex instanceof LockedException) {
            res.sendRedirect(base + "?bloqueado");
            return;
        }

        // Solo se cuentan las credenciales incorrectas de usuarios que existen
        if (ex instanceof BadCredentialsException) {
            String ingresado = req.getParameter("username");
            if (ingresado != null && !ingresado.isBlank()) {
                String texto = ingresado.trim();
                var empleado = empleadoRepository.findByUsuarioOrCorreo(texto, texto);

                if (empleado.isPresent() && empleado.get().isActivo()) {
                    int restantes = intentos.registrarFallo(empleado.get().getUsuario());
                    res.sendRedirect(base + (restantes == 0 ? "?bloqueado" : "?error&intentos=" + restantes));
                    return;
                }
            }
        }
        res.sendRedirect(base + "?error");
    }
}