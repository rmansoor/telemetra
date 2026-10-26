// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

import java.util.Map;

/**
 * Records which module migrations have been applied and applies new ones.
 */
public interface ModuleMigrationStore {

    /**
     * Creates the bookkeeping table if it does not exist.
     */
    void init();

    /**
     * Checksums of the migrations applied so far.
     */
    Map<ModuleMigration.Key, String> findApplied();

    /**
     * Runs the migration and records it, atomically. Returns false, without running it, if another node
     * recorded it first.
     */
    boolean applyIfAbsent(ModuleMigration migration);

}
