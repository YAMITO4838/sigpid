package pe.edu.utp.sigpid.repositorio;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.utp.sigpid.dominio.EstadoPedido;
import pe.edu.utp.sigpid.dominio.Pedido;

public interface PedidoRepository extends JpaRepository<Pedido, Integer> {
    List<Pedido> findAllByOrderByIdDesc();
    List<Pedido> findByEstadoInOrderByIdDesc(Collection<EstadoPedido> estados);
    List<Pedido> findByClienteIdOrderByFechaRegistroDesc(Integer clienteId);
    long countByClienteId(Integer clienteId);
}

