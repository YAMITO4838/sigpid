package pe.edu.utp.sigpid.dominio;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "despacho")
public class Despacho {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_despacho")
    private Integer id;
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_pedido")
    private Pedido pedido;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_transporte")
    private Transporte transporte;
    private String guiaRemision;
    private LocalDateTime fechaSalida;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;

    protected Despacho() {
    }

    public Despacho(Pedido pedido, Transporte transporte, String guiaRemision, LocalDateTime fechaSalida, Usuario usuario) {
        this.pedido = pedido;
        this.transporte = transporte;
        this.guiaRemision = guiaRemision;
        this.fechaSalida = fechaSalida;
        this.usuario = usuario;
    }

    public Transporte getTransporte() { return transporte; }
    public String getGuiaRemision() { return guiaRemision; }
    public LocalDateTime getFechaSalida() { return fechaSalida; }
}
