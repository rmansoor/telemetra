// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.mail;

import org.thingsboard.server.common.data.id.TenantId;

import java.util.Optional;

/**
 * Optional product hook that supplies a tenant's brand for account emails
 * (activation, password reset, lockout, two-factor codes). When no provider is
 * present, or it returns empty, emails use the deployment brand.
 */
public interface MailBrandingProvider {

    Optional<MailBranding> findBranding(TenantId tenantId);

    /**
     * @param name            organization name shown in subjects and text; blank means the deployment name
     * @param primaryColor    button and accent color as #RRGGBB; blank means the default color
     * @param foregroundColor text color on the primary color as #RRGGBB; blank means white
     */
    record MailBranding(String name, String primaryColor, String foregroundColor) {
    }
}
