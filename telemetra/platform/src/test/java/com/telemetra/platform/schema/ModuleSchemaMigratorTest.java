// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module SQL migrations: order and idempotency (a-track-decisions.md, overview decision 4 and A0 decision 1:
 * module tables are created by migrations run through the shared hook).
 */
class ModuleSchemaMigratorTest {

    private final ModuleMigrationLoader loader = new ModuleMigrationLoader(getClass().getClassLoader());
    private final InMemoryModuleMigrationStore store = new InMemoryModuleMigrationStore();

    private ModuleSchemaMigrator migrator(ModuleSchema... schemas) {
        return new ModuleSchemaMigrator(List.of(schemas), loader, store);
    }

    @Test
    void appliesByModuleOrderThenNumericVersion() {
        List<ModuleMigration> applied = migrator(TestModuleSchema.of("alpha", 200), TestModuleSchema.of("beta", 100)).migrate();

        assertThat(applied).extracting(ModuleMigration::toString).containsExactly(
                "beta V1 (create_beta)",
                "alpha V1 (create_alpha)",
                "alpha V2 (add_name)",
                "alpha V10 (seed_from_beta)");
        assertThat(store.initCalls).isEqualTo(1);
    }

    @Test
    void sameOrderIsBrokenByModuleId() {
        List<ModuleMigration> plan = migrator(TestModuleSchema.of("beta", 100), TestModuleSchema.of("alpha", 100)).plan();
        assertThat(plan).extracting(ModuleMigration::module).containsExactly("alpha", "alpha", "alpha", "beta");
    }

    @Test
    void secondRunAppliesNothing() {
        ModuleSchemaMigrator migrator = migrator(TestModuleSchema.of("alpha", 200), TestModuleSchema.of("beta", 100));
        assertThat(migrator.migrate()).hasSize(4);

        assertThat(migrator.migrate()).isEmpty();
        assertThat(store.executed).hasSize(4);
    }

    @Test
    void onlyNewVersionsRunAfterAnUpgrade() {
        // An older release applied alpha V1 and V2; the new release adds alpha V10 and module beta.
        for (ModuleMigration m : migrator(TestModuleSchema.of("alpha", 200)).plan()) {
            if (m.version() <= 2) {
                store.applied.put(m.key(), m.checksum());
            }
        }

        List<ModuleMigration> applied = migrator(TestModuleSchema.of("alpha", 200), TestModuleSchema.of("beta", 100)).migrate();

        assertThat(applied).extracting(ModuleMigration::toString)
                .containsExactly("beta V1 (create_beta)", "alpha V10 (seed_from_beta)");
    }

    @Test
    void aChangedReleasedMigrationStopsTheRunBeforeAnythingIsApplied() {
        store.applied.put(new ModuleMigration.Key("alpha", 2), "not-the-released-checksum");

        assertThatThrownBy(() -> migrator(TestModuleSchema.of("alpha", 200), TestModuleSchema.of("beta", 100)).migrate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("alpha V2 (add_name) was changed after it was applied");
        assertThat(store.executed).isEmpty();
    }

    @Test
    void migrationsOfARemovedModuleAreIgnored() {
        // telemetra-ext was installed once and then removed: its records stay, nothing fails.
        store.applied.put(new ModuleMigration.Key("ext-module", 1), "whatever");
        assertThat(migrator(TestModuleSchema.of("beta", 100)).migrate()).hasSize(1);
    }

    @Test
    void migrationAppliedMeanwhileByAnotherNodeIsNotReported() {
        ModuleMigrationStore racing = new InMemoryModuleMigrationStore() {
            @Override
            public boolean applyIfAbsent(ModuleMigration migration) {
                return false;
            }
        };
        assertThat(new ModuleSchemaMigrator(List.of(TestModuleSchema.of("beta", 100)), loader, racing).migrate()).isEmpty();
    }

    @Test
    void withoutModuleMigrationsTheDatabaseIsNotTouched() {
        assertThat(migrator().migrate()).isEmpty();
        assertThat(migrator(TestModuleSchema.of("nothing-here", 100)).migrate()).isEmpty();
        assertThat(store.initCalls).isZero();
    }

    @Test
    void checksumIgnoresLineEndings() {
        assertThat(ModuleMigrationLoader.checksum("SELECT 1;\r\nSELECT 2;\r\n"))
                .isEqualTo(ModuleMigrationLoader.checksum("SELECT 1;\nSELECT 2;\n"))
                .hasSize(64);
    }

    @Test
    void invalidDeclarationsFail() {
        assertThatThrownBy(() -> migrator(TestModuleSchema.of("alpha", 1), TestModuleSchema.of("alpha", 2)).plan())
                .hasMessageContaining("declared twice");
        assertThatThrownBy(() -> migrator(TestModuleSchema.of("misnamed", 1)).plan())
                .hasMessageContaining("must be named V<version>__<description>.sql");
        assertThatThrownBy(() -> migrator(TestModuleSchema.of("duplicate", 1)).plan())
                .hasMessageContaining("two migrations with version 1");
    }

    @Test
    void schemasAreDiscoveredWithServiceLoader(@TempDir Path dir) throws Exception {
        Path services = dir.resolve("META-INF/services");
        Files.createDirectories(services);
        Files.writeString(services.resolve(ModuleSchema.class.getName()), ServiceLoadedTestSchema.class.getName() + "\n");

        try (URLClassLoader cl = new URLClassLoader(new URL[]{dir.toUri().toURL()}, getClass().getClassLoader())) {
            List<ModuleSchema> schemas = ModuleSchemaMigrator.discover(cl);
            assertThat(schemas).extracting(ModuleSchema::getModule).containsExactly("serviceloaded");
            assertThat(schemas.get(0).getOrder()).isEqualTo(ModuleSchema.DEFAULT_ORDER);
            assertThat(schemas.get(0).getLocation()).isEqualTo("telemetra/schema/serviceloaded");
        }
        assertThat(ModuleSchemaMigrator.discover(getClass().getClassLoader())).isEmpty();
    }

}
