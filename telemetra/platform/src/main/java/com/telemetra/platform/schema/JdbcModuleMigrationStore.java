// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/**
 * PostgreSQL store. Every change runs in one transaction that first takes a transaction-scoped advisory lock,
 * so nodes of a cluster starting together apply each migration exactly once.
 */
public class JdbcModuleMigrationStore implements ModuleMigrationStore {

    static final String TABLE = "telemetra_module_migration";

    // Arbitrary constant, only needs to differ from other advisory locks in the database.
    private static final long LOCK_ID = 0x54454c4d4d4947L;

    private static final String CREATE_TABLE = "CREATE TABLE IF NOT EXISTS " + TABLE + " (" +
            "module varchar(255) NOT NULL, " +
            "version int NOT NULL, " +
            "description varchar(1024), " +
            "checksum varchar(64) NOT NULL, " +
            "applied_at bigint NOT NULL, " +
            "CONSTRAINT " + TABLE + "_pkey PRIMARY KEY (module, version))";

    private final DataSource dataSource;

    public JdbcModuleMigrationStore(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void init() {
        inTransaction("create " + TABLE, conn -> {
            try (Statement st = conn.createStatement()) {
                st.execute(CREATE_TABLE);
            }
            return null;
        });
    }

    @Override
    public Map<ModuleMigration.Key, String> findApplied() {
        try (Connection conn = dataSource.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT module, version, checksum FROM " + TABLE)) {
            Map<ModuleMigration.Key, String> result = new HashMap<>();
            while (rs.next()) {
                result.put(new ModuleMigration.Key(rs.getString(1), rs.getInt(2)), rs.getString(3));
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read " + TABLE, e);
        }
    }

    @Override
    public boolean applyIfAbsent(ModuleMigration migration) {
        return inTransaction("apply module migration " + migration + " from " + migration.source(), conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM " + TABLE + " WHERE module = ? AND version = ?")) {
                ps.setString(1, migration.module());
                ps.setInt(2, migration.version());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return false;
                    }
                }
            }
            try (Statement st = conn.createStatement()) {
                st.execute(migration.script()); //NOSONAR, the script is a migration file shipped in a module jar
            }
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO " + TABLE +
                    " (module, version, description, checksum, applied_at) VALUES (?, ?, ?, ?, ?)")) {
                ps.setString(1, migration.module());
                ps.setInt(2, migration.version());
                ps.setString(3, migration.description());
                ps.setString(4, migration.checksum());
                ps.setLong(5, System.currentTimeMillis());
                ps.executeUpdate();
            }
            return true;
        });
    }

    private <T> T inTransaction(String what, SqlWork<T> work) {
        try (Connection conn = dataSource.getConnection()) {
            boolean autoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement lock = conn.prepareStatement("SELECT pg_advisory_xact_lock(?)")) {
                    lock.setLong(1, LOCK_ID);
                    lock.execute();
                }
                T result = work.run(conn);
                conn.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to " + what + ": " + e.getMessage(), e);
        }
    }

    @FunctionalInterface
    private interface SqlWork<T> {
        T run(Connection conn) throws SQLException;
    }

}
