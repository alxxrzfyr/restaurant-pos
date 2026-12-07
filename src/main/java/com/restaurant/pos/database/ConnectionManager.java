package com.restaurant.pos.database;

import com.restaurant.pos.exception.PersistenceException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

public final class ConnectionManager {

    private final DataSource dataSource;

    public ConnectionManager(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public <T> T execute(ConnectionCallback<T> callback) {
        try (Connection connection = dataSource.getConnection()) {
            return callback.doWithConnection(connection);
        } catch (SQLException e) {
            throw new PersistenceException("Database operation failed", e);
        }
    }

    public <T> T inTransaction(ConnectionCallback<T> callback) {
        try (Connection connection = dataSource.getConnection()) {
            boolean originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                T result = callback.doWithConnection(connection);
                connection.commit();
                return result;
            } catch (Exception e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackEx) {
                    e.addSuppressed(rollbackEx);
                }
                throw e;
            } finally {
                try {
                    connection.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                }
            }
        } catch (SQLException e) {
            throw new PersistenceException("Transactional database operation failed", e);
        }
    }
}
