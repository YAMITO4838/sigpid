package pe.edu.utp.sigpid.comun;

/** Regla de negocio incumplida. El código identifica la regla y el mensaje se muestra al usuario. */
public class ErrorNegocio extends RuntimeException {

    private final String codigo;

    public ErrorNegocio(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}
