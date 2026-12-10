// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan;

import com.telemetra.changeplan.canonical.PlanHasher;
import com.telemetra.changeplan.model.ChangePlan;
import com.telemetra.changeplan.model.ChangePlanEventType;
import com.telemetra.changeplan.model.ChangePlanState;
import com.telemetra.changeplan.model.PlanOrigin;
import com.telemetra.changeplan.model.PlanProvenance;
import com.telemetra.changeplan.service.ChangePlanCaller;
import com.telemetra.changeplan.service.ChangePlanService;
import com.telemetra.changeplan.store.JdbcChangePlanStore;
import com.telemetra.changeplan.validation.PlanValidator;
import com.telemetra.platform.schema.JdbcModuleMigrationStore;
import com.telemetra.platform.schema.ModuleMigrationLoader;
import com.telemetra.platform.schema.ModuleSchemaMigrator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.thingsboard.server.common.data.exception.ThingsboardException;
import org.thingsboard.server.common.data.security.Authority;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The shipped migration and the JDBC store against PostgreSQL.
 */
@Testcontainers(disabledWithoutDocker = true)
class JdbcChangePlanStoreTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");

    private static PGSimpleDataSource dataSource;
    private static JdbcChangePlanStore store;
    private static ChangePlanService service;
    private final ChangePlanCaller t1a = new ChangePlanCaller(UUID.randomUUID(), null, UUID.randomUUID(), Authority.TENANT_ADMIN);

    @BeforeAll
    static void migrate() {
        dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        ClassLoader cl = JdbcChangePlanStoreTest.class.getClassLoader();
        // Discovered through META-INF/services, as at platform startup; a second run is a no-op.
        assertThat(ModuleSchemaMigrator.discover(cl)).extracting(s -> s.getModule()).contains(ChangePlanSchema.MODULE);
        ModuleSchemaMigrator migrator = new ModuleSchemaMigrator(List.of(new ChangePlanSchema()), new ModuleMigrationLoader(cl),
                new JdbcModuleMigrationStore(dataSource));
        assertThat(migrator.migrate()).hasSize(1);
        assertThat(migrator.migrate()).isEmpty();
        store = new JdbcChangePlanStore(dataSource);
        service = new ChangePlanService(store, new PlanValidator(200), Clock.systemUTC());
    }

    @Test
    void roundTripsAPlanAndItsHash() throws Exception {
        ChangePlan created = service.create(t1a, PlanProvenance.of(PlanOrigin.CLI).withClient("telemetra-cli", "0.1.0"),
                Fixtures.pumpPlan(), false);
        ChangePlan read = store.find(t1a.tenantId(), created.getId()).orElseThrow();
        assertThat(read.getState()).isEqualTo(ChangePlanState.DRAFT);
        assertThat(read.getOrigin()).isEqualTo(PlanOrigin.CLI);
        assertThat(read.getClientVersion()).isEqualTo("0.1.0");
        assertThat(read.getOps()).hasSize(3);
        assertThat(read.getOps().get(1).getRefBindings()).containsEntry("/entityId/id", "pump-profile");
        // jsonb normalises the stored documents; the canonical hash does not change.
        assertThat(PlanHasher.hash(read)).isEqualTo(PlanHasher.hash(created));

        service.submit(t1a, created.getId());
        ChangePlan proposed = store.find(t1a.tenantId(), created.getId()).orElseThrow();
        assertThat(proposed.getState()).isEqualTo(ChangePlanState.PROPOSED);
        assertThat(proposed.getPlanHash()).isEqualTo(PlanHasher.hash(proposed));
        assertThat(proposed.getVersion()).isEqualTo(2);
        assertThat(store.findEvents(t1a.tenantId(), created.getId())).extracting(e -> e.getType())
                .containsExactly(ChangePlanEventType.CREATED, ChangePlanEventType.SUBMITTED);
        assertThat(store.find(UUID.randomUUID(), created.getId())).isEmpty();
    }

    @Test
    void concurrentSubmitsHaveOneWinner() throws Exception {
        ChangePlan draft = service.create(t1a, PlanProvenance.of(PlanOrigin.REST), Fixtures.pumpPlan(), false);
        ExecutorService pool = Executors.newFixedThreadPool(4);
        int ok = 0;
        int conflicts = 0;
        try {
            List<Callable<Boolean>> calls = java.util.stream.IntStream.range(0, 4).<Callable<Boolean>>mapToObj(i -> () -> {
                try {
                    service.submit(t1a, draft.getId());
                    return true;
                } catch (ThingsboardException e) {
                    return false;
                }
            }).toList();
            for (Future<Boolean> f : pool.invokeAll(calls)) {
                if (f.get()) {
                    ok++;
                } else {
                    conflicts++;
                }
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(ok).isEqualTo(1);
        assertThat(conflicts).isEqualTo(3);
        assertThat(store.findEvents(t1a.tenantId(), draft.getId())).filteredOn(e -> e.getType() == ChangePlanEventType.SUBMITTED).hasSize(1);
    }

    @Test
    void historyIsAppendOnly() throws Exception {
        ChangePlan draft = service.create(t1a, PlanProvenance.of(PlanOrigin.REST), Fixtures.pumpPlan(), false);
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        assertThatThrownBy(() -> jdbc.update("UPDATE telemetra_change_plan_event SET type = 'APPROVED' WHERE plan_id = ?", draft.getId()))
                .hasMessageContaining("append-only");
    }

    @Test
    void submittedPlansAlwaysCarryAHash() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO telemetra_change_plan (id, tenant_id, title, origin, proposed_by, state, "
                        + "created_time, updated_time, version) VALUES (?, ?, 't', 'REST', ?, 'PROPOSED', 0, 0, 1)",
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID())).hasMessageContaining("telemetra_change_plan_hash_when_submitted");
    }

}
