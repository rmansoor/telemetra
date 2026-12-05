// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.security.auth;

import org.springframework.security.core.AuthenticationException;
import org.thingsboard.server.common.data.User;

/**
 * Optional product hook consulted after a user's password has been verified, before
 * the session is issued. Implementations throw to refuse password sign-in, for
 * example when the user must sign in through their organization's identity provider.
 * Other sign-in methods (single sign-on, public IDs, token refresh) are not affected.
 */
public interface PasswordLoginPolicy {

    void checkPasswordLogin(User user) throws AuthenticationException;
}
