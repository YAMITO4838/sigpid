package pe.edu.utp.sigpid.comun;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;

/**
 * Reloj del sistema (zona America/Lima). Solo la carga de datos de demostración lo fija en fechas pasadas
 * para generar un historial de pedidos; el resto del tiempo devuelve la hora real.
 */
@Component
public class RelojAjustable extends Clock {

    public static final ZoneId ZONA = ZoneId.of("America/Lima");
    private final AtomicReference<Instant> fijo = new AtomicReference<>();

    public void fijar(LocalDateTime momento) {
        fijo.set(momento.atZone(ZONA).toInstant());
    }

    public void liberar() {
        fijo.set(null);
    }

    @Override
    public ZoneId getZone() {
        return ZONA;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.fixed(instant(), zone);
    }

    @Override
    public Instant instant() {
        Instant f = fijo.get();
        return f != null ? f : Instant.now();
    }
}
