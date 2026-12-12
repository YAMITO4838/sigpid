package pe.edu.utp.sigpid.dominio;

import java.time.LocalDate;

import jakarta.persistence.*;

@Entity
@Table(name = "cliente")
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cliente")
    private Integer id;
    private String ruc;
    private String razonSocial;
    private String contacto;
    private String telefono;
    private String correo;
    private String direccion;
    @Enumerated(EnumType.STRING)
    private EstadoRegistro estado = EstadoRegistro.ACTIVO;
    private LocalDate fechaRegistro;

    protected Cliente() {
    }

    public Cliente(String ruc, String razonSocial, LocalDate fechaRegistro) {
        this.ruc = ruc;
        this.razonSocial = razonSocial;
        this.fechaRegistro = fechaRegistro;
    }

    public Integer getId() { return id; }
    public String getRuc() { return ruc; }
    public String getRazonSocial() { return razonSocial; }
    public void setRazonSocial(String v) { this.razonSocial = v; }
    public String getContacto() { return contacto; }
    public void setContacto(String v) { this.contacto = v; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String v) { this.telefono = v; }
    public String getCorreo() { return correo; }
    public void setCorreo(String v) { this.correo = v; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String v) { this.direccion = v; }
    public EstadoRegistro getEstado() { return estado; }
    public LocalDate getFechaRegistro() { return fechaRegistro; }
}
