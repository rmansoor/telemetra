// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.security.auth.oauth2;

import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.thingsboard.server.common.data.oauth2.OAuth2Client;
import org.thingsboard.server.service.security.model.SecurityUser;

/** Optional named policy for clients that require explicit external identity resolution. */
public interface OAuth2IdentityPolicy {
    String getId();
    SecurityUser resolve(OAuth2AuthenticationToken authentication, OAuth2Client client);
}
