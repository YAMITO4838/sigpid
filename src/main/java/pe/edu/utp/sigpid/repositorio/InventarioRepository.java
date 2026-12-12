package pe.edu.utp.sigpid.repositorio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import pe.edu.utp.sigpid.dominio.Inventario;

public interface InventarioRepository extends JpaRepository<Inventario, Integer> {
    /** Bloquea la fila mientras se valida y reserva stock, para que dos pedidos simultáneos no reserven lo mismo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inventario i where i.idProducto = ?1")
    Optional<Inventario> bloquear(Integer idProducto);
}

