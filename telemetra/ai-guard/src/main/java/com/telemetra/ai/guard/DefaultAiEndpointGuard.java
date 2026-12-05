// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.telemetra.ai.egress.AllowlistEntry;
import com.telemetra.ai.egress.CheckedEndpoint;
import com.telemetra.ai.egress.EgressPolicy;
import com.telemetra.ai.egress.EndpointNotAllowedException;
import com.telemetra.ai.egress.HostResolver;
import com.telemetra.ai.egress.PinnedHttpClientBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.thingsboard.server.common.data.ai.model.AiModelConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Community {@link AiEndpointGuard}: allowlist from an {@link AiEndpointAllowlistSource}, resolve-and-pin through
 * {@code telemetra-ai-egress}.
 */
public class DefaultAiEndpointGuard implements AiEndpointGuard {

    private static final Logger log = LoggerFactory.getLogger(DefaultAiEndpointGuard.class);

    private final AiEndpointAllowlistSource source;
    private final HostResolver resolver;
    private final BooleanSupplier adHocChatEnabled;

    public DefaultAiEndpointGuard(AiEndpointAllowlistSource source, HostResolver resolver, BooleanSupplier adHocChatEnabled) {
        this.source = source;
        this.resolver = resolver;
        this.adHocChatEnabled = adHocChatEnabled;
    }

    @Override
    public void checkConfig(AiModelConfig config) {
        EgressPolicy policy = policy();
        String provider = provider(config);
        for (ModelEndpoints.ModelEndpoint endpoint : ModelEndpoints.of(config)) {
            try {
                policy.match(endpoint.url(), provider);
            } catch (EndpointNotAllowedException e) {
                throw refused(endpoint, provider, e);
            }
        }
    }

    @Override
    public GuardedModelEgress prepareRequest(AiModelConfig config) {
        EgressPolicy policy = policy();
        String provider = provider(config);
        List<CheckedEndpoint> checked = new ArrayList<>(2);
        for (ModelEndpoints.ModelEndpoint endpoint : ModelEndpoints.of(config)) {
            try {
                checked.add(policy.resolveAndCheck(endpoint.url(), provider));
            } catch (EndpointNotAllowedException e) {
                throw refused(endpoint, provider, e);
            }
        }
        return new GuardedModelEgress(checked, new PinnedHttpClientBuilder(policy, provider, checked));
    }

    @Override
    public List<AllowlistEntry> allowlist() {
        return source.getEntries();
    }

    @Override
    public boolean isAdHocChatEnabled() {
        return adHocChatEnabled.getAsBoolean();
    }

    private EgressPolicy policy() {
        return new EgressPolicy(source.getEntries(), resolver);
    }

    private static String provider(AiModelConfig config) {
        return config.provider() != null ? config.provider().name() : null;
    }

    private static EndpointNotAllowedException refused(ModelEndpoints.ModelEndpoint endpoint, String provider,
                                                       EndpointNotAllowedException cause) {
        log.info("AI model endpoint refused: provider {}, field {}: {}", provider, endpoint.field(), cause.getReason());
        return new EndpointNotAllowedException(
                "AI model endpoint not allowed by the system administrator (" + endpoint.field() + ")",
                endpoint.field() + ": " + cause.getReason());
    }

}
