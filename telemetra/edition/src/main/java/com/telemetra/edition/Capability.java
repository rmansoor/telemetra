// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.edition;

import java.util.Objects;

/**
 * A paid capability that an {@link EditionGate} may or may not include.
 *
 * @param id      stable identifier, e.g. {@code changeplan.autoApply} or {@code mcp.proposals}
 * @param edition the lowest edition that includes it
 * @param message sentence shown to the user when it is not included,
 *                e.g. "Auto-apply rules need Telemetra Standard or Enterprise"
 */
public record Capability(String id, Edition edition, String message) {

    public Capability {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(edition, "edition");
        if (message == null || message.isBlank()) {
            message = "This feature needs Telemetra " + edition.andHigher();
        }
    }

    public static Capability of(String id, Edition edition) {
        return new Capability(id, edition, null);
    }

    public static Capability of(String id, Edition edition, String message) {
        return new Capability(id, edition, message);
    }

}
