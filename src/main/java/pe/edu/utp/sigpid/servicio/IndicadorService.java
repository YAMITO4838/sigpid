package pe.edu.utp.sigpid.servicio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.utp.sigpid.comun.RelojAjustable;
import pe.edu.utp.sigpid.dominio.Entrega;
import pe.edu.utp.sigpid.dominio.EstadoPedido;
import pe.edu.utp.sigpid.dominio.Pedido;
import pe.edu.utp.sigpid.repositorio.EntregaRepository;
import pe.edu.utp.sigpid.repositorio.PedidoRepository;

/** Épica 6 (RF30–RF31): indicadores del dashboard gerencial. */
@Service
@Transactional(readOnly = true)
public class IndicadorService {

    private final PedidoRepository pedidos;
    private final EntregaRepository entregas;
    private final RelojAjustable reloj;

    public IndicadorService(PedidoRepository pedidos, EntregaRepository entregas, RelojAjustable reloj) {
        this.pedidos = pedidos;
        this.entregas = entregas;
        this.reloj = reloj;
    }

    /** ICE = entregados a tiempo / pedidos entregados × 100. */
    public BigDecimal ice() {
        List<Entrega> todas = entregas.findAll();
        return porcentaje(todas.stream().filter(Entrega::getATiempo).count(), todas.size());
    }

    /** NPP = pedidos pendientes / pedidos vigentes (no anulados) × 100. */
    public BigDecimal npp() {
        List<Pedido> vigentes = vigentes();
        return porcentaje(vigentes.stream().filter(p -> p.getEstado() != EstadoPedido.ENTREGADO).count(), vigentes.size());
    }

    /** TPA = días promedio entre el registro y la entrega. */
    public BigDecimal tpa() {
        List<Entrega> todas = entregas.findAll();
        if (todas.isEmpty()) return BigDecimal.ZERO;
        double dias = todas.stream()
                .mapToDouble(e -> Duration.between(e.getPedido().getFechaRegistro(), e.getFechaEntrega()).toMinutes() / 1440.0)
                .average().orElse(0);
        return BigDecimal.valueOf(dias).setScale(2, RoundingMode.HALF_UP);
    }

    /** Pedidos vigentes registrados en cada uno de los últimos seis meses. */
    public Map<String, Long> porMes() {
        YearMonth actual = YearMonth.now(reloj);
        Map<String, Long> m = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) m.put(actual.minusMonths(i).toString(), 0L);
        for (Pedido p : vigentes()) m.computeIfPresent(YearMonth.from(p.getFechaRegistro()).toString(), (k, v) -> v + 1);
        return m;
    }

    public Map<EstadoPedido, Long> porEstado() {
        Map<EstadoPedido, Long> m = new TreeMap<>();
        for (Pedido p : pedidos.findAll()) m.merge(p.getEstado(), 1L, Long::sum);
        return m;
    }

    public long pendientes() {
        return vigentes().stream().filter(p -> p.getEstado() != EstadoPedido.ENTREGADO).count();
    }

    private List<Pedido> vigentes() {
        return pedidos.findAll().stream().filter(p -> p.getEstado() != EstadoPedido.ANULADO).toList();
    }

    private static BigDecimal porcentaje(long parte, long total) {
        return total == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(parte * 100.0 / total).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
    }
}
