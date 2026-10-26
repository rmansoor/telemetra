// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;

/**
 * Applies the SQL migrations of every {@link ModuleSchema} on the classpath.
 * <p>
 * Order: by module order, then module ID, then version. A migration already recorded is skipped, so running
 * this again is harmless; one whose file changed since it was applied stops the run, because the database no
 * longer matches what the module expects. Records of modules that are no longer on the classpath (for example
 * after removing {@code telemetra-ext}) are kept and ignored.
 * <p>
 * Called by the installer (fresh install and upgrade) and at startup by {@link ModuleSchemaStartupMigration}.
 */
public class ModuleSchemaMigrator {

    private static final Logger log = LoggerFactory.getLogger(ModuleSchemaMigrator.class);

    static final Comparator<ModuleMigration> ORDER = Comparator.comparingInt(ModuleMigration::order)
            .thenComparing(ModuleMigration::module)
            .thenComparingInt(ModuleMigration::version);

    private final List<ModuleSchema> schemas;
    private final ModuleMigrationLoader loader;
    private final ModuleMigrationStore store;

    public ModuleSchemaMigrator(List<ModuleSchema> schemas, ModuleMigrationLoader loader, ModuleMigrationStore store) {
        this.schemas = List.copyOf(schemas);
        this.loader = loader;
        this.store = store;
    }

    /**
     * Module schemas registered through {@link ServiceLoader}.
     */
    public static List<ModuleSchema> discover(ClassLoader classLoader) {
        List<ModuleSchema> result = new ArrayList<>();
        ServiceLoader.load(ModuleSchema.class, classLoader).forEach(result::add);
        return result;
    }

    /**
     * All migrations of all modules, in the order they are applied.
     */
    public List<ModuleMigration> plan() {
        Map<String, ModuleSchema> byModule = new HashMap<>();
        List<ModuleMigration> all = new ArrayList<>();
        for (ModuleSchema schema : schemas) {
            ModuleSchema previous = byModule.put(schema.getModule(), schema);
            if (previous != null) {
                throw new IllegalStateException("Module schema " + schema.getModule() + " is declared twice: "
                        + previous.getClass().getName() + " and " + schema.getClass().getName());
            }
            all.addAll(loader.load(schema));
        }
        all.sort(ORDER);
        return all;
    }

    /**
     * Applies the pending migrations and returns them. Does not touch the database if no module ships any.
     */
    public List<ModuleMigration> migrate() {
        List<ModuleMigration> all = plan();
        if (all.isEmpty()) {
            log.debug("No module schema migrations on the classpath");
            return List.of();
        }
        store.init();
        Map<ModuleMigration.Key, String> applied = store.findApplied();
        List<ModuleMigration> pending = new ArrayList<>();
        for (ModuleMigration m : all) {
            String checksum = applied.get(m.key());
            if (checksum == null) {
                pending.add(m);
            } else if (!checksum.equals(m.checksum())) {
                throw new IllegalStateException("Module migration " + m + " was changed after it was applied (" + m.source()
                        + "). Restore the released file and put the change in a new version.");
            }
        }
        List<ModuleMigration> done = new ArrayList<>();
        for (ModuleMigration m : pending) {
            if (store.applyIfAbsent(m)) {
                log.info("Applied module migration {}", m);
                done.add(m);
            }
        }
        log.info("Module schema migrations: {} applied, {} already up to date", done.size(), all.size() - done.size());
        return done;
    }

}
