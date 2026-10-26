// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.telemetra.ai.egress.AllowlistEntry;
import com.telemetra.ai.egress.EgressException;
import com.telemetra.ai.egress.EndpointNotAllowedException;
import org.thingsboard.server.common.data.ai.model.AiModelConfig;

import java.util.List;

/**
 * Extension point that restricts every AI model endpoint to the system administrator's allowlist (A3-S17).
 * <p>
 * The platform calls it at three points: when an AI model is saved ({@link #checkConfig}), on the ad-hoc chat
 * endpoint ({@link #checkConfig}, when that endpoint is enabled at all), and before every outbound model request
 * ({@link #prepareRequest}), which also covers saved models after the list changed and the rule engine's AI node.
 * <p>
 * The Community default ({@link DefaultAiEndpointGuard}) reads the list from {@code thingsboard.yml}
 * through {@link AiEndpointAllowlistSource}. An edition module can replace the source (for a UI-managed list)
 * or this whole bean.
 */
public interface AiEndpointGuard {

    /**
     * Checks every URL field of the configuration against the allowlist without resolving names.
     *
     * @throws EndpointNotAllowedException when any field is not allowed
     */
    void checkConfig(AiModelConfig config);

    /**
     * Checks every URL field, resolves each host once, checks every address and pins the result. Model clients
     * built with {@link GuardedModelEgress#httpClientBuilder()} connect only to the pinned addresses and never
     * follow redirects.
     *
     * @throws EndpointNotAllowedException when any field or resolved address is not allowed
     * @throws EgressException             when a host cannot be resolved
     */
    GuardedModelEgress prepareRequest(AiModelConfig config);

    /**
     * The current allowlist. Entries never contain credentials.
     */
    List<AllowlistEntry> allowlist();

    /**
     * Whether {@code POST /api/ai/model/chat} with a caller-supplied configuration is enabled. Off by default.
     */
    boolean isAdHocChatEnabled();

}
