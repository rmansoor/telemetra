// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.api;

import com.telemetra.changeplan.model.PlanOrigin;
import com.telemetra.changeplan.model.PlanProvenance;

/**
 * Provenance of a plan posted to the REST API, derived only from what the request itself shows. A body that claims
 * an origin ({@code "origin": "ASSISTANT"}) is ignored (A0-S1-C5).
 * <p>
 * The solution builder CLI (A2) identifies itself with a {@code telemetra-cli/<version>} User-Agent and is recorded
 * as {@link PlanOrigin#CLI}; anything else is {@link PlanOrigin#REST}. In-process channels (the MCP proposal tools of
 * A1-S11 and the assistant of A3) call {@code ChangePlanService} with the provenance they authenticated themselves.
 * Agent keys ({@code agentKeyId}) are recorded once A0-S10 marks API keys as agent keys.
 */
public final class ChannelProvenance {

    static final String CLI_PRODUCT = "telemetra-cli";
    private static final int MAX_VERSION_LENGTH = 64;

    private ChannelProvenance() {
    }

    public static PlanProvenance fromUserAgent(String userAgent) {
        if (userAgent != null && userAgent.startsWith(CLI_PRODUCT + "/")) {
            String rest = userAgent.substring(CLI_PRODUCT.length() + 1);
            int end = rest.indexOf(' ');
            String version = end >= 0 ? rest.substring(0, end) : rest;
            if (version.length() > MAX_VERSION_LENGTH) {
                version = version.substring(0, MAX_VERSION_LENGTH);
            }
            return PlanProvenance.of(PlanOrigin.CLI).withClient(CLI_PRODUCT, version.isEmpty() ? null : version);
        }
        return PlanProvenance.of(PlanOrigin.REST);
    }

}
