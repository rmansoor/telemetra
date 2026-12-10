// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.model;

import org.thingsboard.server.common.data.EntityType;

import java.util.EnumSet;
import java.util.Set;

/**
 * Configuration entity types a change plan may touch (spec "Supported entity types in v1"). Anything else, such as
 * users, credentials, tenants, API keys or AI models, is refused when the plan is created.
 * <p>
 * Versioned types address their target by {@code entityId} for {@code UPDATE}/{@code DELETE}. {@link #RELATION},
 * {@link #ATTRIBUTES} and {@link #DASHBOARD_ASSIGNMENT} have no ID of their own: their target is described in
 * {@code desired} and {@code entityId} stays empty.
 */
public enum PlanEntityType {

    DEVICE_PROFILE(EntityType.DEVICE_PROFILE, true),
    ASSET_PROFILE(EntityType.ASSET_PROFILE, true),
    RULE_CHAIN(EntityType.RULE_CHAIN, true),
    CALCULATED_FIELD(EntityType.CALCULATED_FIELD, true),
    /** Alarm rules are calculated fields of type ALARM in the platform; their ID is a calculated-field ID. */
    ALARM_RULE(EntityType.CALCULATED_FIELD, true),
    DASHBOARD(EntityType.DASHBOARD, true),
    DEVICE(EntityType.DEVICE, true),
    ASSET(EntityType.ASSET, true),
    CUSTOMER(EntityType.CUSTOMER, true),
    RELATION(null, false, EnumSet.of(OpAction.CREATE, OpAction.DELETE)),
    ATTRIBUTES(null, false, EnumSet.of(OpAction.UPDATE, OpAction.DELETE)),
    DASHBOARD_ASSIGNMENT(null, false, EnumSet.of(OpAction.CREATE, OpAction.DELETE));

    private final EntityType platformType;
    private final boolean addressedById;
    private final Set<OpAction> actions;

    PlanEntityType(EntityType platformType, boolean addressedById) {
        this(platformType, addressedById, EnumSet.allOf(OpAction.class));
    }

    PlanEntityType(EntityType platformType, boolean addressedById, Set<OpAction> actions) {
        this.platformType = platformType;
        this.addressedById = addressedById;
        this.actions = actions;
    }

    /** Platform entity type of the target ID, or null for types without an ID of their own. */
    public EntityType getPlatformType() {
        return platformType;
    }

    /** Whether {@code UPDATE}/{@code DELETE} name their target with {@code entityId}. */
    public boolean isAddressedById() {
        return addressedById;
    }

    public boolean supports(OpAction action) {
        return actions.contains(action);
    }

    public Set<OpAction> getActions() {
        return actions;
    }

    /** Null when the name is not a supported type. */
    public static PlanEntityType parse(String name) {
        if (name == null) {
            return null;
        }
        for (PlanEntityType t : values()) {
            if (t.name().equals(name)) {
                return t;
            }
        }
        return null;
    }

}
