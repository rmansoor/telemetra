// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.edition;

import java.util.Set;

/**
 * Answers which Telemetra edition is running and which paid capabilities it includes.
 * <p>
 * The platform always has exactly one {@code EditionGate} bean. Without {@code telemetra-ext} it is
 * {@link CommunityEditionGate}; {@code telemetra-ext} supplies the licensed implementation as an ordinary
 * bean and the Community default backs off (see {@link EditionAutoConfiguration}).
 * <p>
 * Implementations must answer from local state only: an edition check never needs a network connection,
 * and never touches devices, telemetry, alarms or rule chains.
 */
public interface EditionGate {

    Edition getEdition();

    LicenceState getLicenceState();

    /**
     * IDs of the paid capabilities that are currently included. Empty in Community and when a licence lapsed.
     */
    Set<String> getCapabilities();

    default boolean isEnabled(String capabilityId) {
        return getCapabilities().contains(capabilityId);
    }

    default boolean isEnabled(Capability capability) {
        return isEnabled(capability.id());
    }

    /**
     * Throws {@link EditionRequiredException} (HTTP 403, {@code EDITION_REQUIRED}) when the capability is not
     * included. Call it before anything is stored, so a refused request changes nothing.
     */
    default void require(Capability capability) {
        if (!isEnabled(capability)) {
            throw new EditionRequiredException(capability);
        }
    }

}
