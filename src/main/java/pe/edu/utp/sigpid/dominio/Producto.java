package pe.edu.utp.sigpid.dominio;

import java.math.BigDecimal;

import jakarta.persistence.*;

@Entity
@Table(name = "producto")
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_producto")
    private Integer id;
    private String codigo;
    private String descripcion;
    private String categoria;
    private String unidadMedida;
    private BigDecimal precioUnitario;
    @Enumerated(EnumType.STRING)
    private EstadoRegistro estado = EstadoRegistro.ACTIVO;

    protected Producto() {
    }

    public Producto(String codigo, String descripcion, String categoria, String unidadMedida, BigDecimal precioUnitario) {
        this.codigo = codigo;
        this.descripcion = descripcion;
        this.categoria = categoria;
        this.unidadMedida = unidadMedida;
        this.precioUnitario = precioUnitario;
    }

    public Integer getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getDescripcion() { return descripcion; }
    public String getCategoria() { return categoria; }
    public String getUnidadMedida() { return unidadMedida; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public EstadoRegistro getEstado() { return estado; }
}
