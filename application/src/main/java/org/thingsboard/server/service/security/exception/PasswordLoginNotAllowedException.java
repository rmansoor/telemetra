// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.security.exception;

import org.springframework.security.core.AuthenticationException;

/** Password sign-in is refused for this user; the message tells them how to sign in instead. */
public class PasswordLoginNotAllowedException extends AuthenticationException {

    public PasswordLoginNotAllowedException(String message) {
        super(message);
    }
}
