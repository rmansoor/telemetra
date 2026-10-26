// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.testfixture;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * An auto-configuration under com.telemetra; the scan must leave it to the auto-configuration phase.
 */
@AutoConfiguration
public class ProbeAutoConfiguration {

    @Bean
    public String probeFromAutoConfiguration() {
        return "auto";
    }

}
