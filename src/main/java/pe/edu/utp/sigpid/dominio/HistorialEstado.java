package pe.edu.utp.sigpid.dominio;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "historial_estado_pedido")
public class HistorialEstado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_historial")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_pedido")
    private Pedido pedido;
    @Enumerated(EnumType.STRING)
    private EstadoPedido estado;
    private LocalDateTime fecha;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;
    private String observacion;

    protected HistorialEstado() {
    }

    public HistorialEstado(Pedido pedido, EstadoPedido estado, LocalDateTime fecha, Usuario usuario, String observacion) {
        this.pedido = pedido;
        this.estado = estado;
        this.fecha = fecha;
        this.usuario = usuario;
        this.observacion = observacion;
    }

    public EstadoPedido getEstado() { return estado; }
    public LocalDateTime getFecha() { return fecha; }
    public Usuario getUsuario() { return usuario; }
    public String getObservacion() { return observacion; }
}
