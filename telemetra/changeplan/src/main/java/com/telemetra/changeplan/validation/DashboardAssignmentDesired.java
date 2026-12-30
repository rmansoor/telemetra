// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.validation;

import lombok.Data;
import org.thingsboard.server.common.data.id.CustomerId;
import org.thingsboard.server.common.data.id.DashboardId;

/**
 * {@code desired} of a {@code DASHBOARD_ASSIGNMENT} operation: {@code CREATE} assigns the dashboard to the customer,
 * {@code DELETE} unassigns it.
 */
@Data
public class DashboardAssignmentDesired {

    private DashboardId dashboardId;
    private CustomerId customerId;

}
