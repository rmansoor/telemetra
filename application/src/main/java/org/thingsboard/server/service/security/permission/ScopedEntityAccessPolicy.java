// SPDX-FileCopyrightText: Copyright The Thingsboard Authors
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.security.permission;

import org.thingsboard.server.common.data.id.EntityId;
import org.thingsboard.server.service.security.model.SecurityUser;

/** Optional product hook for a narrower entity scope than the platform authority grants. */
public interface ScopedEntityAccessPolicy {

    boolean isRestricted(SecurityUser user);

    boolean canReadDevice(SecurityUser user, EntityId deviceId);
}
