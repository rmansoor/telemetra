// SPDX-FileCopyrightText: Copyright The Thingsboard Authors
// SPDX-License-Identifier: Apache-2.0

// SPDX-FileContributor: Modified by Telemetra, see MODIFICATIONS.md
package org.thingsboard.server.service.security.permission;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.thingsboard.server.common.data.HasTenantId;
import org.thingsboard.server.common.data.exception.ThingsboardErrorCode;
import org.thingsboard.server.common.data.exception.ThingsboardException;
import org.thingsboard.server.common.data.id.EntityId;
import org.thingsboard.server.common.data.security.Authority;
import org.thingsboard.server.service.security.model.SecurityUser;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
@Slf4j
public class DefaultAccessControlService implements AccessControlService {

    private static final String YOU_DON_T_HAVE_PERMISSION_TO_PERFORM_THIS_OPERATION = "You don't have permission to perform this operation!";

    private final Map<Authority, Permissions> authorityPermissions = new HashMap<>();
    private ScopedEntityAccessPolicy scopedEntityAccessPolicy;

    public DefaultAccessControlService(SysAdminPermissions sysAdminPermissions,
                                       TenantAdminPermissions tenantAdminPermissions,
                                       CustomerUserPermissions customerUserPermissions,
                                       MfaConfigurationPermissions mfaConfigurationPermissions) {
        authorityPermissions.put(Authority.SYS_ADMIN, sysAdminPermissions);
        authorityPermissions.put(Authority.TENANT_ADMIN, tenantAdminPermissions);
        authorityPermissions.put(Authority.CUSTOMER_USER, customerUserPermissions);
        authorityPermissions.put(Authority.MFA_CONFIGURATION_TOKEN, mfaConfigurationPermissions);
    }

    @Autowired(required = false)
    public void setScopedEntityAccessPolicy(ScopedEntityAccessPolicy scopedEntityAccessPolicy) {
        this.scopedEntityAccessPolicy = scopedEntityAccessPolicy;
    }

    @Override
    public void checkPermission(SecurityUser user, Resource resource, Operation operation) throws ThingsboardException {
        if (isRestricted(user)) {
            permissionDenied();
        }
        PermissionChecker permissionChecker = getPermissionChecker(user.getAuthority(), resource);
        if (!permissionChecker.hasPermission(user, operation)) {
            permissionDenied();
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean hasPermission(SecurityUser user, Resource resource, Operation operation) throws ThingsboardException {
        if (isRestricted(user)) {
            return false;
        }
        var permissionChecker = getPermissionChecker(user.getAuthority(), resource);
        return permissionChecker.hasPermission(user, operation);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <I extends EntityId, T extends HasTenantId> void checkPermission(SecurityUser user, Resource resource,
                                                                            Operation operation, I entityId, T entity) throws ThingsboardException {
        PermissionChecker permissionChecker = getPermissionChecker(user.getAuthority(), resource);
        if (!permissionChecker.hasPermission(user, operation, entityId, entity)) {
            permissionDenied();
        }
        if (isRestricted(user) && !hasScopedPermission(user, resource, operation, entityId)) {
            permissionDenied();
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <I extends EntityId, T extends HasTenantId> boolean hasPermission(SecurityUser user, Resource resource, Operation operation, I entityId, T entity) throws ThingsboardException {
        var permissionChecker = getPermissionChecker(user.getAuthority(), resource);
        if (!permissionChecker.hasPermission(user, operation, entityId, entity)) {
            return false;
        }
        return !isRestricted(user) || hasScopedPermission(user, resource, operation, entityId);
    }

    private PermissionChecker getPermissionChecker(Authority authority, Resource resource) throws ThingsboardException {
        Permissions permissions = authorityPermissions.get(authority);
        if (permissions == null) {
            permissionDenied();
        }
        Optional<PermissionChecker> permissionChecker = permissions.getPermissionChecker(resource);
        if (permissionChecker.isEmpty()) {
            permissionDenied();
        }
        return permissionChecker.get();
    }

    private void permissionDenied() throws ThingsboardException {
        throw new ThingsboardException(YOU_DON_T_HAVE_PERMISSION_TO_PERFORM_THIS_OPERATION,
                ThingsboardErrorCode.PERMISSION_DENIED);
    }

    private boolean isRestricted(SecurityUser user) {
        return scopedEntityAccessPolicy != null && user != null && scopedEntityAccessPolicy.isRestricted(user);
    }

    private boolean hasScopedPermission(SecurityUser user, Resource resource, Operation operation, EntityId entityId) {
        return resource == Resource.DEVICE && isReadOnlyOperation(operation) && entityId != null &&
                entityId.getEntityType() == org.thingsboard.server.common.data.EntityType.DEVICE &&
                scopedEntityAccessPolicy.canReadDevice(user, entityId);
    }

    private boolean isReadOnlyOperation(Operation operation) {
        return operation == Operation.READ || operation == Operation.READ_ATTRIBUTES ||
                operation == Operation.READ_TELEMETRY;
    }

}
