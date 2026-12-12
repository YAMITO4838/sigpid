package pe.edu.utp.sigpid.comun;

import java.util.regex.Pattern;

/** Validaciones compartidas por varios servicios. */
public final class Reglas {

    public static final Pattern CORREO = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[a-zA-Z]{2,}$");
    public static final Pattern RUC = Pattern.compile("^(10|15|17|20)\\d{9}$");
    public static final Pattern CODIGO_PRODUCTO = Pattern.compile("^[A-Z]{2}-\\d{3}$");

    private Reglas() {
    }

    public static void validarCantidad(Integer cantidad) {
        if (cantidad == null || cantidad <= 0) {
            throw new ErrorNegocio("CANTIDAD", "La cantidad debe ser un número entero mayor que cero.");
        }
    }

    public static String texto(String valor) {
        return valor == null ? "" : valor.trim();
    }
}
