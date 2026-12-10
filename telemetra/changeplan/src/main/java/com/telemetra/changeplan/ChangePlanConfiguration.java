// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan;

import com.telemetra.changeplan.service.ChangePlanService;
import com.telemetra.changeplan.store.ChangePlanStore;
import com.telemetra.changeplan.store.JdbcChangePlanStore;
import com.telemetra.changeplan.validation.PlanValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.time.Clock;

/**
 * Change-plan beans for the core service. {@code telemetra.changeplan.max_ops_per_plan} (default 200) may be
 * raised to 1,000 (spec "Limits and errors").
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnExpression("'${service.type:null}'=='monolith' || '${service.type:null}'=='tb-core'")
public class ChangePlanConfiguration {

    public static final int DEFAULT_MAX_OPS_PER_PLAN = 200;
    public static final int MAX_OPS_PER_PLAN_CEILING = 1000;

    @Bean
    public ChangePlanStore changePlanStore(DataSource dataSource) {
        return new JdbcChangePlanStore(dataSource);
    }

    @Bean
    public ChangePlanService changePlanService(ChangePlanStore changePlanStore,
                                               @Value("${telemetra.changeplan.max_ops_per_plan:" + DEFAULT_MAX_OPS_PER_PLAN + "}") int maxOps) {
        return new ChangePlanService(changePlanStore, new PlanValidator(maxOpsPerPlan(maxOps)), Clock.systemUTC());
    }

    static int maxOpsPerPlan(int configured) {
        if (configured < 1 || configured > MAX_OPS_PER_PLAN_CEILING) {
            throw new IllegalStateException("telemetra.changeplan.max_ops_per_plan must be between 1 and " + MAX_OPS_PER_PLAN_CEILING
                    + ", was " + configured);
        }
        return configured;
    }

}
