// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.service;

import org.thingsboard.server.common.data.security.Authority;

import java.util.UUID;

/**
 * The authenticated user a channel acts for. Built from the platform's security context, never from a request body.
 *
 * @param tenantId   the user's tenant; null for a system administrator
 * @param customerId the user's customer for customer users, otherwise null
 * @param userId     the user
 * @param authority  the user's authority
 */
public record ChangePlanCaller(UUID tenantId, UUID customerId, UUID userId, Authority authority) {

    public boolean isTenantAdmin() {
        return authority == Authority.TENANT_ADMIN;
    }

    public boolean isCustomerUser() {
        return authority == Authority.CUSTOMER_USER;
    }

}
