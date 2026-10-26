// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.edition;

/**
 * Telemetra editions, lowest first. Community is the Apache 2.0 platform and works with no licence;
 * Standard and Enterprise come from {@code telemetra-ext} and its licence key.
 */
public enum Edition {

    COMMUNITY("Community"),
    STANDARD("Standard"),
    ENTERPRISE("Enterprise");

    private final String displayName;

    Edition(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * Whether this edition includes everything in {@code other}.
     */
    public boolean includes(Edition other) {
        return compareTo(other) >= 0;
    }

    /**
     * Human-readable list of the editions that include this one, e.g. "Standard or Enterprise".
     */
    public String andHigher() {
        StringBuilder sb = new StringBuilder();
        Edition[] all = values();
        for (int i = ordinal(); i < all.length; i++) {
            if (sb.length() > 0) {
                sb.append(i == all.length - 1 ? " or " : ", ");
            }
            sb.append(all[i].displayName);
        }
        return sb.toString();
    }

}
