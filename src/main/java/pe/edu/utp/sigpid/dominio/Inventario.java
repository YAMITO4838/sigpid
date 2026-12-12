package pe.edu.utp.sigpid.dominio;

import java.time.LocalDateTime;

import jakarta.persistence.*;

/** Stock de un producto. «Disponible» excluye lo reservado por pedidos aún no despachados. */
@Entity
@Table(name = "inventario")
public class Inventario {

    @Id
    @Column(name = "id_producto")
    private Integer idProducto;
    @OneToOne(fetch = FetchType.EAGER)
    @MapsId
    @JoinColumn(name = "id_producto")
    private Producto producto;
    private Integer stockDisponible = 0;
    private Integer stockReservado = 0;
    private Integer stockMinimo = 0;
    private LocalDateTime fechaActualizacion;

    protected Inventario() {
    }

    public Inventario(Producto producto, int stockMinimo) {
        this.producto = producto;
        this.stockMinimo = stockMinimo;
    }

    @PrePersist
    @PreUpdate
    void tocar() {
        fechaActualizacion = LocalDateTime.now();
    }

    public boolean bajoMinimo() {
        return stockDisponible <= stockMinimo;
    }

    public Integer getIdProducto() { return idProducto; }
    public Producto getProducto() { return producto; }
    public Integer getStockDisponible() { return stockDisponible; }
    public void setStockDisponible(Integer v) { this.stockDisponible = v; }
    public Integer getStockReservado() { return stockReservado; }
    public void setStockReservado(Integer v) { this.stockReservado = v; }
    public Integer getStockMinimo() { return stockMinimo; }
}
