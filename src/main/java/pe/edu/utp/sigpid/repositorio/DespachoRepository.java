package pe.edu.utp.sigpid.repositorio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.utp.sigpid.dominio.Despacho;

public interface DespachoRepository extends JpaRepository<Despacho, Integer> {
    boolean existsByGuiaRemision(String guia);
    Optional<Despacho> findByPedidoId(Integer pedidoId);
}

