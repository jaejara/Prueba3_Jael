package cl.duoc.viviendas.conexion;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Centraliza los datos de conexión a Oracle y entrega conexiones JDBC.
 * Ninguna otra clase debe contener URL, usuario ni contraseña.
 */
public class ConexionBD {

    // Configuración según la conexión mostrada en Oracle SQL Developer.
    private static final String URL = "jdbc:oracle:thin:@//localhost:1521/XEPDB1";
    private static final String USUARIO = "VIVIENDAS_APP";
    private static final String CLAVE = "PASSWORD";

    private ConexionBD() {
    }

    /**
     * @return una conexión abierta a Oracle. Quien la utiliza debe cerrarla.
     * @throws SQLException si no es posible conectarse.
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USUARIO, CLAVE);
    }
}
