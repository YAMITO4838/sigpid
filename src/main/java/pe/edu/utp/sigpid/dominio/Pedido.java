package pe.edu.utp.sigpid.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;

@Entity
@Table(name = "pedido")
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pedido")
    private Integer id;
    private String numero;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_cliente")
    private Cliente cliente;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;
    private LocalDateTime fechaRegistro;
    @Column(name = "fecha_entrega_estimada")
    private LocalDate fechaEntrega;
    @Enumerated(EnumType.STRING)
    private EstadoPedido estado = EstadoPedido.REGISTRADO;
    private BigDecimal total = BigDecimal.ZERO;
    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id.idProducto")
    private List<DetallePedido> detalles = new ArrayList<>();
    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("fecha, id")
    private List<HistorialEstado> historial = new ArrayList<>();

    protected Pedido() {
    }

    public Pedido(String numeroTemporal, Cliente cliente, Usuario usuario, LocalDateTime fechaRegistro, LocalDate fechaEntrega) {
        this.numero = numeroTemporal;
        this.cliente = cliente;
        this.usuario = usuario;
        this.fechaRegistro = fechaRegistro;
        this.fechaEntrega = fechaEntrega;
    }

    public Integer getId() { return id; }
    public String getNumero() { return numero; }
    public void setNumero(String numero) { this.numero = numero; }
    public Cliente getCliente() { return cliente; }
    public Usuario getUsuario() { return usuario; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }
    public LocalDate getFechaEntrega() { return fechaEntrega; }
    public void setFechaEntrega(LocalDate f) { this.fechaEntrega = f; }
    public EstadoPedido getEstado() { return estado; }
    public void setEstado(EstadoPedido estado) { this.estado = estado; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public List<DetallePedido> getDetalles() { return detalles; }
    public List<HistorialEstado> getHistorial() { return historial; }
}
