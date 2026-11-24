package com.example.automotriz.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptService {
    private record Estado(int fallos, Instant ultimoFallo, Instant bloqueadoHasta) {}

    private final Map<String, Estado> intentos = new ConcurrentHashMap<>();
    private final int maxIntentos;
    private final Duration duracion;

    public LoginAttemptService(@Value("${app.login.max-intentos:5}") int maxIntentos,
                               @Value("${app.login.bloqueo-minutos:15}") long minutos) {
        this.maxIntentos = maxIntentos;
        this.duracion = Duration.ofMinutes(minutos);
    }

    public boolean estaBloqueado(String usuario) {
        String clave = clave(usuario);
        Estado e = intentos.get(clave);
        if (e == null || e.bloqueadoHasta() == null) return false;
        if (Instant.now().isBefore(e.bloqueadoHasta())) return true;
        intentos.remove(clave, e);   // el bloqueo ya venció
        return false;
    }

    /** Registra un fallo y devuelve los intentos restantes (0 = cuenta recién bloqueada). */
    public int registrarFallo(String usuario) {
        Estado nuevo = intentos.compute(clave(usuario), (k, actual) -> {
            Instant ahora = Instant.now();

            if (actual != null && actual.bloqueadoHasta() != null) {
                if (ahora.isBefore(actual.bloqueadoHasta())) return actual;   // sigue bloqueada
                actual = null;                                                // bloqueo vencido
            }
            // Los fallos viejos no se acumulan para siempre
            if (actual != null && actual.ultimoFallo().plus(duracion).isBefore(ahora)) {
                actual = null;
            }

            int fallos = (actual == null ? 0 : actual.fallos()) + 1;
            return fallos >= maxIntentos
                    ? new Estado(fallos, ahora, ahora.plus(duracion))
                    : new Estado(fallos, ahora, null);
        });
        return nuevo.bloqueadoHasta() != null ? 0 : maxIntentos - nuevo.fallos();
    }

    public void limpiar(String usuario) {
        intentos.remove(clave(usuario));
    }

    private static String clave(String usuario) {
        return usuario == null ? "" : usuario.trim().toLowerCase(Locale.ROOT);
    }
}
