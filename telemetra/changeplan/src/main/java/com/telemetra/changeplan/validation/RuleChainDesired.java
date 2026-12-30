// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.validation;

import lombok.Data;
import org.thingsboard.server.common.data.rule.RuleChain;
import org.thingsboard.server.common.data.rule.RuleChainMetaData;

/**
 * {@code desired} of a {@code RULE_CHAIN} operation: one operation covers the rule chain and its metadata,
 * which the platform saves through {@code /api/ruleChain} and {@code /api/ruleChain/metadata}.
 */
@Data
public class RuleChainDesired {

    private RuleChain ruleChain;
    private RuleChainMetaData metadata;

}
