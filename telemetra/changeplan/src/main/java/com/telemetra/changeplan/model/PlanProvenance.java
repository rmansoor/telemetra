// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.model;

import java.util.UUID;

/**
 * Who or what proposes a plan, as established by the server for the calling channel. Channels build it from what
 * they authenticated, never from the request body: the REST controller from the request path, User-Agent and API key;
 * the MCP endpoint (A1) from its route, the agent key and MCP {@code clientInfo}; the assistant (A3) from its
 * conversation.
 *
 * @param origin           calling channel
 * @param clientName       MCP {@code clientInfo.name} or CLI User-Agent product
 * @param clientVersion    MCP {@code clientInfo.version} or CLI version
 * @param agentKeyId       API key the request was authenticated with, if any
 * @param aiModelId        AI model that generated the plan, if any
 * @param conversationId   assistant conversation or MCP session, if any
 * @param approvalRequired set for proposal kinds that a person must always approve (decision A3-6)
 */
public record PlanProvenance(PlanOrigin origin, String clientName, String clientVersion, UUID agentKeyId,
                             String aiModelId, String conversationId, boolean approvalRequired) {

    public PlanProvenance {
        if (origin == null) {
            throw new IllegalArgumentException("origin is required");
        }
    }

    public static PlanProvenance of(PlanOrigin origin) {
        return new PlanProvenance(origin, null, null, null, null, null, false);
    }

    public PlanProvenance withClient(String name, String version) {
        return new PlanProvenance(origin, name, version, agentKeyId, aiModelId, conversationId, approvalRequired);
    }

    public PlanProvenance withAgentKeyId(UUID keyId) {
        return new PlanProvenance(origin, clientName, clientVersion, keyId, aiModelId, conversationId, approvalRequired);
    }

    public PlanProvenance withAi(String modelId, String conversation) {
        return new PlanProvenance(origin, clientName, clientVersion, agentKeyId, modelId, conversation, approvalRequired);
    }

    public PlanProvenance withApprovalRequired(boolean required) {
        return new PlanProvenance(origin, clientName, clientVersion, agentKeyId, aiModelId, conversationId, required);
    }

}
