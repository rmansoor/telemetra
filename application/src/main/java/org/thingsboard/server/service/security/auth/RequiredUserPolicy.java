// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.security.auth;
import org.thingsboard.server.service.security.model.SecurityUser;
/** Optional named policy required by persisted user metadata. Missing policies deny authentication. */
public interface RequiredUserPolicy {
    String getId();
    void validate(SecurityUser principal);
}
