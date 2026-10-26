// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code telemetra.ai.*} settings of the model endpoint guard, see {@code thingsboard.yml}.
 */
@ConfigurationProperties(prefix = "telemetra.ai")
public class AiEndpointGuardProperties {

    /**
     * JSON array of {@code {"urlPrefix": "...", "kind": "local|cloud", "providers": ["OLLAMA", ...]}}.
     * Empty means no endpoint is allowed except {@link #localEndpoint}.
     */
    private String endpointAllowlist = "";

    /**
     * Optional URL of the default local model server (for example {@code http://ollama:11434}). When set it is
     * allowed as a {@code local} endpoint for the OLLAMA and OPENAI (OpenAI-compatible) providers.
     */
    private String localEndpoint = "";

    private final AdHocChat adHocChat = new AdHocChat();

    public String getEndpointAllowlist() {
        return endpointAllowlist;
    }

    public void setEndpointAllowlist(String endpointAllowlist) {
        this.endpointAllowlist = endpointAllowlist;
    }

    public String getLocalEndpoint() {
        return localEndpoint;
    }

    public void setLocalEndpoint(String localEndpoint) {
        this.localEndpoint = localEndpoint;
    }

    public AdHocChat getAdHocChat() {
        return adHocChat;
    }

    public static class AdHocChat {

        /** {@code POST /api/ai/model/chat} with a caller-supplied configuration; off by default. */
        private boolean enabled = false;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

    }

}
