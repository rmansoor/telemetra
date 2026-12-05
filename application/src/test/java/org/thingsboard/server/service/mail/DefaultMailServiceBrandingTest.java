// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.mail;

import freemarker.cache.ClassTemplateLoader;
import freemarker.template.Configuration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.thingsboard.server.cache.limits.RateLimitService;
import org.thingsboard.server.common.data.User;
import org.thingsboard.server.common.data.id.TenantId;
import org.thingsboard.server.common.stats.TbApiUsageReportClient;
import org.thingsboard.server.dao.settings.AdminSettingsService;
import org.thingsboard.server.dao.user.UserService;
import org.thingsboard.server.service.apiusage.TbApiUsageStateService;

import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DefaultMailServiceBrandingTest {

    private static final String TENANT_USER = "operator@acme.example";
    private static final String ADMIN = "sysadmin@example.test";

    private final TenantId tenantId = TenantId.fromUUID(UUID.randomUUID());
    private UserService userService;
    private MailBrandingProvider provider;
    private DefaultMailService service;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource messages = new ResourceBundleMessageSource();
        messages.setBasename("i18n/messages");
        messages.setDefaultEncoding("UTF-8");
        service = new DefaultMailService(messages, mock(Configuration.class), mock(AdminSettingsService.class),
                mock(TbApiUsageReportClient.class), mock(TbApiUsageStateService.class), mock(MailSenderInternalExecutorService.class),
                mock(PasswordResetExecutorService.class), mock(TbMailContextComponent.class), mock(RateLimitService.class));
        userService = mock(UserService.class);
        provider = mock(MailBrandingProvider.class);
        service.setUserService(userService);

        User tenantUser = new User();
        tenantUser.setTenantId(tenantId);
        when(userService.findUserByEmail(TenantId.SYS_TENANT_ID, TENANT_USER)).thenReturn(tenantUser);
        User admin = new User();
        admin.setTenantId(TenantId.SYS_TENANT_ID);
        when(userService.findUserByEmail(TenantId.SYS_TENANT_ID, ADMIN)).thenReturn(admin);
    }

    @Test
    void usesDeploymentBrandWithoutProvider() {
        Map<String, Object> brand = service.brandModel(TENANT_USER);

        assertThat(brand).containsEntry("brandName", "Telemetra")
                .containsEntry("brandColor", "#348eda")
                .containsEntry("brandForeground", "#ffffff");
        assertThat(service.brandedSubject("activation.subject", brand)).isEqualTo("Your account activation on Telemetra");
        verify(userService, never()).findUserByEmail(any(), any());
    }

    @Test
    void usesTenantBrandFromProvider() {
        service.setMailBrandingProvider(provider);
        when(provider.findBranding(tenantId)).thenReturn(Optional.of(new MailBrandingProvider.MailBranding("Acme Water", "#ffffff", "#000000")));

        Map<String, Object> brand = service.brandModel(TENANT_USER);

        assertThat(brand).containsEntry("brandName", "Acme Water")
                .containsEntry("brandColor", "#ffffff")
                .containsEntry("brandForeground", "#000000");
        assertThat(service.brandedSubject("reset.password.subject", brand)).isEqualTo("Acme Water - Password reset has been requested");
    }

    @Test
    void keepsDefaultsForInvalidOrMissingValues() {
        service.setMailBrandingProvider(provider);
        when(provider.findBranding(tenantId)).thenReturn(Optional.of(new MailBrandingProvider.MailBranding("  ", "red", null)));

        assertThat(service.brandModel(TENANT_USER)).containsEntry("brandName", "Telemetra")
                .containsEntry("brandColor", "#348eda")
                .containsEntry("brandForeground", "#ffffff");
    }

    @Test
    void stripsControlCharactersAndLimitsLength() {
        service.setMailBrandingProvider(provider);
        String name = "Acme\r\nBcc: attacker@example.test" + "x".repeat(300);
        when(provider.findBranding(tenantId)).thenReturn(Optional.of(new MailBrandingProvider.MailBranding(name, null, null)));

        String branded = (String) service.brandModel(TENANT_USER).get("brandName");

        assertThat(branded).doesNotContain("\r").doesNotContain("\n").startsWith("Acme Bcc:").hasSize(128);
    }

    @Test
    void systemAdministratorsAndUnknownRecipientsGetTheDeploymentBrand() {
        service.setMailBrandingProvider(provider);

        assertThat(service.brandModel(ADMIN)).containsEntry("brandName", "Telemetra");
        assertThat(service.brandModel("nobody@example.test")).containsEntry("brandName", "Telemetra");
        verify(provider, never()).findBranding(any());
    }

    @Test
    void providerFailureFallsBackToDeploymentBrand() {
        service.setMailBrandingProvider(provider);
        when(provider.findBranding(tenantId)).thenThrow(new IllegalStateException("settings unavailable"));

        assertThat(service.brandModel(TENANT_USER)).containsEntry("brandName", "Telemetra");
    }

    @ParameterizedTest
    @ValueSource(strings = {"activation.ftl", "account.activated.ftl", "reset.password.ftl", "password.was.reset.ftl",
            "account.lockout.ftl", "2fa.verification.code.ftl"})
    void templatesRenderTenantBrandEscaped(String template) throws Exception {
        Configuration freemarker = new Configuration(Configuration.VERSION_2_3_32);
        freemarker.setTemplateLoader(new ClassTemplateLoader(getClass(), "/templates"));
        service.setMailBrandingProvider(provider);
        when(provider.findBranding(tenantId)).thenReturn(Optional.of(
                new MailBrandingProvider.MailBranding("<b>Acme & Co</b>", "#125f70", "#ffffff")));

        Map<String, Object> model = new HashMap<>(service.brandModel(TENANT_USER));
        model.put("targetEmail", TENANT_USER);
        model.put("activationLink", "https://telemetra.example/activate");
        model.put("activationLinkTtlInHours", 24);
        model.put("passwordResetLink", "https://telemetra.example/reset");
        model.put("passwordResetLinkTtlInHours", 24);
        model.put("loginLink", "https://telemetra.example/login");
        model.put("lockoutAccount", TENANT_USER);
        model.put("maxFailedLoginAttempts", 5);
        model.put("code", "123456");
        model.put("expirationTimeSeconds", 300);
        StringWriter out = new StringWriter();
        freemarker.getTemplate(template).process(model, out);

        String html = out.toString();
        assertThat(html).contains("&lt;b&gt;Acme &amp; Co&lt;/b&gt;").doesNotContain("<b>Acme").doesNotContain("Telemetra.")
                .contains("#125f70");
    }
}
