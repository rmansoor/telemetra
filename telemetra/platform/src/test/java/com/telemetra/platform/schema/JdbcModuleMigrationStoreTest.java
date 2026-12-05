// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module SQL migrations against PostgreSQL: run once, in order, atomically, also with nodes starting together.
 */
@Testcontainers(disabledWithoutDocker = true)
class JdbcModuleMigrationStoreTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");

    private PGSimpleDataSource dataSource;
    private final ModuleMigrationLoader loader = new ModuleMigrationLoader(getClass().getClassLoader());

    @BeforeEach
    void cleanDatabase() throws SQLException {
        dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        execute("DROP TABLE IF EXISTS tm_test_alpha, tm_test_beta, tm_test_failing, " + JdbcModuleMigrationStore.TABLE);
    }

    private ModuleSchemaMigrator migrator(ModuleSchema... schemas) {
        return new ModuleSchemaMigrator(List.of(schemas), loader, new JdbcModuleMigrationStore(dataSource));
    }

    @Test
    void installThenUpgradeRunsEachMigrationOnce() throws SQLException {
        assertThat(migrator(TestModuleSchema.of("beta", 100)).migrate()).hasSize(1);
        // Upgrade: module alpha arrives; its V10 reads beta's data, so beta's lower order matters.
        assertThat(migrator(TestModuleSchema.of("alpha", 200), TestModuleSchema.of("beta", 100)).migrate()).hasSize(3);
        assertThat(migrator(TestModuleSchema.of("alpha", 200), TestModuleSchema.of("beta", 100)).migrate()).isEmpty();

        assertThat(queryString("SELECT name FROM tm_test_alpha WHERE id = 1")).isEqualTo("from beta");
        assertThat(queryString("SELECT string_agg(module || ':' || version, ',' ORDER BY applied_at, module, version) FROM "
                + JdbcModuleMigrationStore.TABLE)).isEqualTo("beta:1,alpha:1,alpha:2,alpha:10");
    }

    @Test
    void aFailingMigrationLeavesNothingBehind() throws SQLException {
        assertThatThrownBy(() -> migrator(TestModuleSchema.of("failing", 100)).migrate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("failing V1 (half_broken)");

        assertThat(queryString("SELECT to_regclass('tm_test_failing')::text")).isNull();
        assertThat(queryString("SELECT count(*)::text FROM " + JdbcModuleMigrationStore.TABLE)).isEqualTo("0");
    }

    @Test
    void nodesStartingTogetherApplyEachMigrationOnce() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Callable<Integer>> nodes = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                nodes.add(() -> migrator(TestModuleSchema.of("alpha", 200), TestModuleSchema.of("beta", 100)).migrate().size());
            }
            int total = 0;
            for (Future<Integer> f : pool.invokeAll(nodes)) {
                total += f.get();
            }
            assertThat(total).isEqualTo(4);
        } finally {
            pool.shutdownNow();
        }
        assertThat(queryString("SELECT count(*)::text FROM " + JdbcModuleMigrationStore.TABLE)).isEqualTo("4");
    }

    private void execute(String sql) throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            st.execute(sql);
        }
    }

    private String queryString(String sql) throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }

}
