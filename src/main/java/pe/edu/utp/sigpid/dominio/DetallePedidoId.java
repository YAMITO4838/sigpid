package pe.edu.utp.sigpid.dominio;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Clave compuesta (id_pedido, id_producto): impide líneas duplicadas del mismo producto (RNF09). */
@Embeddable
public class DetallePedidoId implements Serializable {

    @Column(name = "id_pedido")
    private Integer idPedido;
    @Column(name = "id_producto")
    private Integer idProducto;

    protected DetallePedidoId() {
    }

    public DetallePedidoId(Integer idPedido, Integer idProducto) {
        this.idPedido = idPedido;
        this.idProducto = idProducto;
    }

    public Integer getIdPedido() { return idPedido; }
    public Integer getIdProducto() { return idProducto; }

    @Override
    public boolean equals(Object o) {
        return o instanceof DetallePedidoId d && Objects.equals(idPedido, d.idPedido) && Objects.equals(idProducto, d.idProducto);
    }

    @Override
    public int hashCode() {
        return Objects.hash(idPedido, idProducto);
    }
}
