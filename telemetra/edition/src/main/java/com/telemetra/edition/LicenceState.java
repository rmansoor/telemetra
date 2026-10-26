// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.edition;

/**
 * State of the licence behind the current edition, as returned by {@code GET /api/telemetra/edition}.
 */
public enum LicenceState {

    /** No licence installed (always the case in Community). */
    NONE,
    /** A licence is installed and valid. */
    VALID,
    /** A licence was installed but is no longer valid; paid capabilities are off, Community keeps working. */
    LAPSED

}
