package pe.edu.utp.sigpid.dominio;

import java.util.Set;

/** Estados del pedido y transiciones permitidas (máquina de estados del Sprint 3). */
public enum EstadoPedido {
    REGISTRADO, VALIDADO, PREPARACION, DESPACHADO, EN_TRANSITO, ENTREGADO, ANULADO;

    public Set<EstadoPedido> siguientes() {
        return switch (this) {
            case REGISTRADO -> Set.of(VALIDADO, ANULADO);
            case VALIDADO -> Set.of(PREPARACION, ANULADO);
            case PREPARACION -> Set.of(DESPACHADO);
            case DESPACHADO -> Set.of(EN_TRANSITO);
            case EN_TRANSITO -> Set.of(ENTREGADO);
            case ENTREGADO, ANULADO -> Set.of();
        };
    }

    public boolean pendiente() {
        return this != ENTREGADO && this != ANULADO;
    }
}
