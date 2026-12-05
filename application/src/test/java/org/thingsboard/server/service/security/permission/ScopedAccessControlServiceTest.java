// SPDX-FileCopyrightText: Copyright The Thingsboard Authors
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.security.permission;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.thingsboard.server.common.data.Device;
import org.thingsboard.server.common.data.exception.ThingsboardException;
import org.thingsboard.server.common.data.id.CustomerId;
import org.thingsboard.server.common.data.id.DeviceId;
import org.thingsboard.server.common.data.id.TenantId;
import org.thingsboard.server.common.data.security.Authority;
import org.thingsboard.server.service.security.model.SecurityUser;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ScopedAccessControlServiceTest {
    private DefaultAccessControlService service;
    private ScopedEntityAccessPolicy policy;
    private SecurityUser user;
    private Device device;

    @BeforeEach
    void setUp() {
        service = new DefaultAccessControlService(new SysAdminPermissions(), new TenantAdminPermissions(),
                new CustomerUserPermissions(), new MfaConfigurationPermissions());
        policy = mock(ScopedEntityAccessPolicy.class);
        user = new SecurityUser();
        user.setAuthority(Authority.CUSTOMER_USER);
        user.setTenantId(new TenantId(UUID.randomUUID()));
        user.setCustomerId(new CustomerId(UUID.randomUUID()));
        device = new Device();
        device.setId(new DeviceId(UUID.randomUUID()));
        device.setTenantId(user.getTenantId());
        device.setCustomerId(user.getCustomerId());
    }

    @Test
    void optionalPolicyPreservesBaselineAndUnmarkedUsers() throws Exception {
        assertTrue(allowed(Operation.WRITE));
        service.setScopedEntityAccessPolicy(policy);
        assertTrue(allowed(Operation.WRITE));
        verify(policy, never()).canReadDevice(any(), any());
    }

    @Test
    void restrictedUserCanOnlyReadCurrentGroupDevices() throws Exception {
        restrict();
        when(policy.canReadDevice(user, device.getId())).thenReturn(true);
        for (Operation operation : Operation.values()) {
            boolean expected = operation == Operation.READ || operation == Operation.READ_ATTRIBUTES ||
                    operation == Operation.READ_TELEMETRY;
            assertEquals(expected, allowed(operation), operation.name());
            if (expected) {
                service.checkPermission(user, Resource.DEVICE, operation, device.getId(), device);
            } else {
                assertThrows(ThingsboardException.class, () ->
                        service.checkPermission(user, Resource.DEVICE, operation, device.getId(), device));
            }
        }
        when(policy.canReadDevice(user, device.getId())).thenReturn(false);
        assertFalse(allowed(Operation.READ));
        assertThrows(ThingsboardException.class, () ->
                service.checkPermission(user, Resource.DEVICE, Operation.READ, device.getId(), device));
    }

    @Test
    void groupPolicyCannotBroadenTenantOrCustomerBoundary() throws Exception {
        restrict();
        when(policy.canReadDevice(user, device.getId())).thenReturn(true);
        device.setCustomerId(new CustomerId(UUID.randomUUID()));
        assertFalse(allowed(Operation.READ));
        device.setCustomerId(user.getCustomerId());
        device.setTenantId(new TenantId(UUID.randomUUID()));
        assertFalse(allowed(Operation.READ));
        verify(policy, never()).canReadDevice(any(), any());
    }

    @Test
    void restrictedUserCannotUseUnscopedOrOtherResourceChecks() throws Exception {
        restrict();
        for (Resource resource : Resource.values()) {
            assertFalse(service.hasPermission(user, resource, Operation.READ));
            assertThrows(ThingsboardException.class, () -> service.checkPermission(user, resource, Operation.READ));
        }
        assertFalse(service.hasPermission(user, Resource.ASSET, Operation.READ, device.getId(), device));
        verify(policy, never()).canReadDevice(any(), any());
    }

    private void restrict() {
        service.setScopedEntityAccessPolicy(policy);
        when(policy.isRestricted(user)).thenReturn(true);
    }

    private boolean allowed(Operation operation) throws ThingsboardException {
        return service.hasPermission(user, Resource.DEVICE, operation, device.getId(), device);
    }
}
