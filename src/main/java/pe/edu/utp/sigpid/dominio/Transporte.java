package pe.edu.utp.sigpid.dominio;

import jakarta.persistence.*;

@Entity
@Table(name = "transporte")
public class Transporte {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_transporte")
    private Integer id;
    private String empresa;
    private String rucEmpresa;
    private String placa;
    private String conductor;
    private String licencia;
    @Enumerated(EnumType.STRING)
    private EstadoTransporte estado = EstadoTransporte.DISPONIBLE;

    protected Transporte() {
    }

    public Transporte(String empresa, String placa, String conductor) {
        this.empresa = empresa;
        this.placa = placa;
        this.conductor = conductor;
    }

    public Integer getId() { return id; }
    public String getEmpresa() { return empresa; }
    public String getPlaca() { return placa; }
    public String getConductor() { return conductor; }
    public EstadoTransporte getEstado() { return estado; }
}
