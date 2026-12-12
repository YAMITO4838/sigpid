package pe.edu.utp.sigpid.comun;

import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Convierte los errores en respuestas JSON {codigo, mensaje} que la interfaz muestra tal cual. */
@RestControllerAdvice
public class ManejadorErrores {

    private static final Set<String> AUTENTICACION = Set.of("CREDENCIALES", "BLOQUEADO", "INACTIVO");
    private static final Set<String> CONFLICTO = Set.of("STOCK", "DUPLICADO", "TRANSICION", "ESTADO");

    @ExceptionHandler(ErrorNegocio.class)
    public ResponseEntity<Map<String, String>> negocio(ErrorNegocio e) {
        HttpStatus estado = AUTENTICACION.contains(e.getCodigo()) ? HttpStatus.UNAUTHORIZED
                : "NO_EXISTE".equals(e.getCodigo()) ? HttpStatus.NOT_FOUND
                : CONFLICTO.contains(e.getCodigo()) ? HttpStatus.CONFLICT
                : HttpStatus.UNPROCESSABLE_ENTITY;
        return ResponseEntity.status(estado).body(Map.of("codigo", e.getCodigo(), "mensaje", e.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> sinPermiso(AccessDeniedException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("codigo", "PERMISO", "mensaje", "No tiene permisos para acceder a este módulo."));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> datosIlegibles(HttpMessageNotReadableException e) {
        return ResponseEntity.unprocessableEntity()
                .body(Map.of("codigo", "DATOS", "mensaje", "Revise los datos ingresados: hay valores con formato inválido."));
    }
}
