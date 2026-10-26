// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

/**
 * One migration file of a module.
 *
 * @param module      module ID
 * @param order       the module's order, see {@link ModuleSchema#getOrder()}
 * @param version     version from the file name, unique within the module
 * @param description description from the file name
 * @param script      SQL text
 * @param checksum    SHA-256 of the SQL text with line endings normalised
 * @param source      where the file was found, for log and error messages
 */
public record ModuleMigration(String module, int order, int version, String description,
                              String script, String checksum, String source) {

    public Key key() {
        return new Key(module, version);
    }

    @Override
    public String toString() {
        return module + " V" + version + " (" + description + ")";
    }

    public record Key(String module, int version) {
    }

}
