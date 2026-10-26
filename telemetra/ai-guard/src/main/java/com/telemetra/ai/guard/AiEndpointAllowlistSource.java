// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.telemetra.ai.egress.AllowlistEntry;

import java.util.List;

/**
 * Where the model endpoint allowlist comes from. The Community default is
 * {@link ConfiguredAiEndpointAllowlistSource} ({@code telemetra.ai.endpointAllowlist} in {@code thingsboard.yml}).
 * A UI-managed list (Enterprise) provides its own bean of this type; it is read on every check, so changes apply
 * to the next model request without a restart.
 */
public interface AiEndpointAllowlistSource {

    List<AllowlistEntry> getEntries();

}
