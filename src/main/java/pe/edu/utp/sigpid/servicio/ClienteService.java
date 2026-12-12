package pe.edu.utp.sigpid.servicio;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.utp.sigpid.comun.ErrorNegocio;
import pe.edu.utp.sigpid.comun.Reglas;
import pe.edu.utp.sigpid.comun.RelojAjustable;
import pe.edu.utp.sigpid.dominio.Cliente;
import pe.edu.utp.sigpid.dominio.Pedido;
import pe.edu.utp.sigpid.repositorio.ClienteRepository;
import pe.edu.utp.sigpid.repositorio.PedidoRepository;

@Service
@Transactional
public class ClienteService {

    public record DatosCliente(String ruc, String razonSocial, String contacto, String telefono, String correo, String direccion) {
    }

    private final ClienteRepository clientes;
    private final PedidoRepository pedidos;
    private final RelojAjustable reloj;

    public ClienteService(ClienteRepository clientes, PedidoRepository pedidos, RelojAjustable reloj) {
        this.clientes = clientes;
        this.pedidos = pedidos;
        this.reloj = reloj;
    }

    /** RF05. */
    public Cliente registrar(DatosCliente d) {
        String ruc = Reglas.texto(d.ruc());
        if (!Reglas.RUC.matcher(ruc).matches())
            throw new ErrorNegocio("RUC", "El RUC debe tener 11 dígitos y empezar con 10, 15, 17 o 20.");
        validar(d.razonSocial(), d.correo());
        if (clientes.existsByRuc(ruc)) throw new ErrorNegocio("DUPLICADO", "Ya existe un cliente con ese RUC.");
        Cliente c = new Cliente(ruc, Reglas.texto(d.razonSocial()), LocalDate.now(reloj));
        copiar(c, d);
        return clientes.save(c);
    }

    /** RF06. El RUC identifica al cliente y no se modifica. */
    public Cliente actualizar(Integer id, DatosCliente d) {
        Cliente c = obtener(id);
        validar(d.razonSocial(), d.correo());
        c.setRazonSocial(Reglas.texto(d.razonSocial()));
        copiar(c, d);
        return c;
    }

    /** RF07: búsqueda por RUC o razón social. */
    @Transactional(readOnly = true)
    public List<Cliente> buscar(String texto) {
        String t = Reglas.texto(texto).toLowerCase();
        return clientes.findAll().stream()
                .filter(c -> t.isEmpty() || c.getRuc().contains(t) || c.getRazonSocial().toLowerCase().contains(t))
                .toList();
    }

    /** RF08. */
    @Transactional(readOnly = true)
    public List<Pedido> historial(Integer clienteId) {
        obtener(clienteId);
        return pedidos.findByClienteIdOrderByFechaRegistroDesc(clienteId);
    }

    public Cliente obtener(Integer id) {
        return clientes.findById(id == null ? -1 : id).orElseThrow(() -> new ErrorNegocio("NO_EXISTE", "Cliente no encontrado."));
    }

    private void validar(String razonSocial, String correo) {
        if (Reglas.texto(razonSocial).isEmpty()) throw new ErrorNegocio("DATOS", "La razón social es obligatoria.");
        if (!Reglas.texto(correo).isEmpty() && !Reglas.CORREO.matcher(correo.trim()).matches())
            throw new ErrorNegocio("CORREO", "El correo no tiene un formato válido.");
    }

    private void copiar(Cliente c, DatosCliente d) {
        c.setContacto(Reglas.texto(d.contacto()));
        c.setTelefono(Reglas.texto(d.telefono()));
        c.setCorreo(Reglas.texto(d.correo()));
        c.setDireccion(Reglas.texto(d.direccion()));
    }
}
