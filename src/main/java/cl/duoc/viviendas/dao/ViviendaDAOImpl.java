package cl.duoc.viviendas.dao;

import cl.duoc.viviendas.conexion.ConexionBD;
import cl.duoc.viviendas.model.Casa;
import cl.duoc.viviendas.model.Departamento;
import cl.duoc.viviendas.model.Vivienda;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación JDBC del DAO para Oracle.
 * Todas las sentencias son parametrizadas y los recursos se cierran
 * automáticamente incluso cuando ocurre un error.
 */
public class ViviendaDAOImpl implements ViviendaDAO {

    private static final int ID_TIPO_DEPARTAMENTO = 1;
    private static final int ID_TIPO_CASA = 2;

    private static final String SQL_OBTENER_TODOS = """
            SELECT id, id_tipo, codigo, superficie, habitaciones,
                   piso, gasto_comun_al_dia, estacionamiento, patio
            FROM vivienda
            ORDER BY id
            """;

    private static final String SQL_INSERTAR = """
            INSERT INTO vivienda
                (id_tipo, codigo, superficie, habitaciones,
                 piso, gasto_comun_al_dia, estacionamiento, patio)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_ACTUALIZAR = """
            UPDATE vivienda
            SET id_tipo = ?, codigo = ?, superficie = ?, habitaciones = ?,
                piso = ?, gasto_comun_al_dia = ?, estacionamiento = ?, patio = ?
            WHERE id = ?
            """;

    private static final String SQL_ELIMINAR =
            "DELETE FROM vivienda WHERE id = ?";

    @Override
    public List<Vivienda> obtenerTodos() throws PersistenciaException {
        List<Vivienda> viviendas = new ArrayList<>();

        try (Connection conexion = ConexionBD.getConnection();
             PreparedStatement sentencia = conexion.prepareStatement(SQL_OBTENER_TODOS);
             ResultSet resultado = sentencia.executeQuery()) {

            while (resultado.next()) {
                int id = resultado.getInt("id");
                int idTipo = resultado.getInt("id_tipo");
                String codigo = resultado.getString("codigo");
                double superficie = resultado.getDouble("superficie");
                int habitaciones = resultado.getInt("habitaciones");

                Vivienda vivienda;
                if (idTipo == ID_TIPO_DEPARTAMENTO) {
                    vivienda = new Departamento(
                            codigo,
                            superficie,
                            habitaciones,
                            resultado.getInt("piso"),
                            resultado.getInt("gasto_comun_al_dia") == 1,
                            resultado.getInt("estacionamiento") == 1
                    );
                } else if (idTipo == ID_TIPO_CASA) {
                    vivienda = new Casa(
                            codigo,
                            superficie,
                            habitaciones,
                            resultado.getInt("patio") == 1
                    );
                } else {
                    throw new SQLException("Tipo de vivienda desconocido (ID " + idTipo + ").");
                }

                vivienda.setId(id);
                viviendas.add(vivienda);
            }
            return viviendas;
        } catch (SQLException | IllegalArgumentException e) {
            throw new PersistenciaException(
                    "No fue posible obtener las viviendas: " + e.getMessage(), e);
        }
    }

    @Override
    public void insertar(Vivienda vivienda) throws PersistenciaException {
        validarVivienda(vivienda);

        try (Connection conexion = ConexionBD.getConnection();
             PreparedStatement sentencia = conexion.prepareStatement(
                     SQL_INSERTAR, new String[]{"ID"})) {

            asignarParametros(sentencia, vivienda, 1);
            int filas = sentencia.executeUpdate();
            if (filas != 1) {
                throw new SQLException("Oracle no confirmó la inserción de la vivienda.");
            }

            try (ResultSet claves = sentencia.getGeneratedKeys()) {
                if (claves.next()) {
                    vivienda.setId(claves.getInt(1));
                } else {
                    throw new SQLException("Oracle no devolvió el identificador generado.");
                }
            }
        } catch (SQLException | IllegalArgumentException e) {
            throw new PersistenciaException(
                    "No fue posible insertar la vivienda: " + e.getMessage(), e);
        }
    }

    @Override
    public void actualizar(Vivienda vivienda) throws PersistenciaException {
        validarVivienda(vivienda);
        if (vivienda.getId() <= 0) {
            throw new PersistenciaException("No fue posible actualizar: el identificador no es válido.");
        }

        try (Connection conexion = ConexionBD.getConnection();
             PreparedStatement sentencia = conexion.prepareStatement(SQL_ACTUALIZAR)) {

            asignarParametros(sentencia, vivienda, 1);
            sentencia.setInt(9, vivienda.getId());

            int filas = sentencia.executeUpdate();
            if (filas != 1) {
                throw new SQLException("No existe una vivienda con ID " + vivienda.getId() + ".");
            }
        } catch (SQLException | IllegalArgumentException e) {
            throw new PersistenciaException(
                    "No fue posible actualizar la vivienda: " + e.getMessage(), e);
        }
    }

    @Override
    public void eliminar(int id) throws PersistenciaException {
        if (id <= 0) {
            throw new PersistenciaException("No fue posible eliminar: el identificador no es válido.");
        }

        try (Connection conexion = ConexionBD.getConnection();
             PreparedStatement sentencia = conexion.prepareStatement(SQL_ELIMINAR)) {

            sentencia.setInt(1, id);
            int filas = sentencia.executeUpdate();
            if (filas != 1) {
                throw new SQLException("No existe una vivienda con ID " + id + ".");
            }
        } catch (SQLException e) {
            throw new PersistenciaException(
                    "No fue posible eliminar la vivienda: " + e.getMessage(), e);
        }
    }

    /** Asigna los ocho valores de la vivienda y usa NULL en campos ajenos al subtipo. */
    private void asignarParametros(PreparedStatement sentencia,
                                   Vivienda vivienda,
                                   int indiceInicial) throws SQLException {
        sentencia.setInt(indiceInicial, obtenerIdTipo(vivienda));
        sentencia.setString(indiceInicial + 1, vivienda.getCodigo());
        sentencia.setDouble(indiceInicial + 2, vivienda.getSuperficie());
        sentencia.setInt(indiceInicial + 3, vivienda.getHabitaciones());

        if (vivienda instanceof Departamento departamento) {
            sentencia.setInt(indiceInicial + 4, departamento.getPiso());
            sentencia.setInt(indiceInicial + 5, departamento.isGastoComunAlDia() ? 1 : 0);
            sentencia.setInt(indiceInicial + 6, departamento.isEstacionamiento() ? 1 : 0);
            sentencia.setNull(indiceInicial + 7, Types.NUMERIC);
        } else if (vivienda instanceof Casa casa) {
            sentencia.setNull(indiceInicial + 4, Types.NUMERIC);
            sentencia.setNull(indiceInicial + 5, Types.NUMERIC);
            sentencia.setNull(indiceInicial + 6, Types.NUMERIC);
            sentencia.setInt(indiceInicial + 7, casa.isPatio() ? 1 : 0);
        } else {
            throw new SQLException("El tipo de vivienda no está soportado.");
        }
    }

    private int obtenerIdTipo(Vivienda vivienda) throws SQLException {
        if (vivienda instanceof Departamento) {
            return ID_TIPO_DEPARTAMENTO;
        }
        if (vivienda instanceof Casa) {
            return ID_TIPO_CASA;
        }
        throw new SQLException("El tipo de vivienda no está soportado.");
    }

    private void validarVivienda(Vivienda vivienda) throws PersistenciaException {
        if (vivienda == null) {
            throw new PersistenciaException("La vivienda no puede ser nula.");
        }
        if (!(vivienda instanceof Departamento) && !(vivienda instanceof Casa)) {
            throw new PersistenciaException("El tipo de vivienda no está soportado.");
        }
    }
}
