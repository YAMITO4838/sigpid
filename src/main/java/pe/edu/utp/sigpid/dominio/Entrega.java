package pe.edu.utp.sigpid.dominio;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "entrega")
public class Entrega {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_entrega")
    private Integer id;
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_pedido")
    private Pedido pedido;
    private LocalDateTime fechaEntrega;
    private String receptor;
    private String observacion;
    private Boolean aTiempo;
    private String evidenciaUrl;

    protected Entrega() {
    }

    public Entrega(Pedido pedido, LocalDateTime fechaEntrega, String receptor, String observacion, boolean aTiempo) {
        this.pedido = pedido;
        this.fechaEntrega = fechaEntrega;
        this.receptor = receptor;
        this.observacion = observacion;
        this.aTiempo = aTiempo;
    }

    public Pedido getPedido() { return pedido; }
    public LocalDateTime getFechaEntrega() { return fechaEntrega; }
    public String getReceptor() { return receptor; }
    public Boolean getATiempo() { return aTiempo; }
}
