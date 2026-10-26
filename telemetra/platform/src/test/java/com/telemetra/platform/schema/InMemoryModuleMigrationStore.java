// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class InMemoryModuleMigrationStore implements ModuleMigrationStore {

    final Map<ModuleMigration.Key, String> applied = new LinkedHashMap<>();
    final List<ModuleMigration> executed = new ArrayList<>();
    int initCalls;

    @Override
    public void init() {
        initCalls++;
    }

    @Override
    public Map<ModuleMigration.Key, String> findApplied() {
        return Map.copyOf(applied);
    }

    @Override
    public boolean applyIfAbsent(ModuleMigration migration) {
        if (applied.containsKey(migration.key())) {
            return false;
        }
        executed.add(migration);
        applied.put(migration.key(), migration.checksum());
        return true;
    }

}
