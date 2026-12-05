// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.security.auth.rest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.thingsboard.server.common.data.User;
import org.thingsboard.server.common.data.audit.ActionType;
import org.thingsboard.server.common.data.id.TenantId;
import org.thingsboard.server.common.data.id.UserId;
import org.thingsboard.server.common.data.security.Authority;
import org.thingsboard.server.common.data.security.UserCredentials;
import org.thingsboard.server.common.data.security.model.SecuritySettings;
import org.thingsboard.server.common.data.security.model.UserPasswordPolicy;
import org.thingsboard.server.dao.customer.CustomerService;
import org.thingsboard.server.dao.settings.SecuritySettingsService;
import org.thingsboard.server.dao.user.UserService;
import org.thingsboard.server.service.security.auth.PasswordLoginPolicy;
import org.thingsboard.server.service.security.auth.mfa.TwoFactorAuthService;
import org.thingsboard.server.service.security.exception.PasswordLoginNotAllowedException;
import org.thingsboard.server.service.security.model.UserPrincipal;
import org.thingsboard.server.service.security.system.SystemSecurityService;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RestAuthenticationProviderPasswordPolicyTest {

    private static final String EMAIL = "operator@acme.example";
    private static final String PASSWORD = "correct horse battery staple";

    private final UserService userService = mock(UserService.class);
    private final SystemSecurityService security = mock(SystemSecurityService.class);
    private final SecuritySettingsService securitySettings = mock(SecuritySettingsService.class);
    private final TwoFactorAuthService twoFa = mock(TwoFactorAuthService.class);
    private final PasswordLoginPolicy policy = mock(PasswordLoginPolicy.class);
    private RestAuthenticationProvider provider;
    private User user;

    @BeforeEach
    void setUp() {
        provider = new RestAuthenticationProvider(userService, mock(CustomerService.class), security, securitySettings, twoFa);
        SecuritySettings settings = new SecuritySettings();
        settings.setPasswordPolicy(new UserPasswordPolicy());
        when(securitySettings.getSecuritySettings()).thenReturn(settings);

        user = new User(new UserId(UUID.randomUUID()));
        user.setTenantId(TenantId.fromUUID(UUID.randomUUID()));
        user.setEmail(EMAIL);
        user.setAuthority(Authority.CUSTOMER_USER);
        UserCredentials credentials = new UserCredentials();
        credentials.setEnabled(true);
        when(userService.findUserByEmail(TenantId.SYS_TENANT_ID, EMAIL)).thenReturn(user);
        when(userService.findUserCredentialsByUserId(TenantId.SYS_TENANT_ID, user.getId())).thenReturn(credentials);
    }

    private Authentication login() {
        return new UsernamePasswordAuthenticationToken(new UserPrincipal(UserPrincipal.Type.USER_NAME, EMAIL), PASSWORD);
    }

    @Test
    void refusingPolicyBlocksPasswordLoginAndIsAudited() {
        provider.setPasswordLoginPolicies(List.of(policy));
        PasswordLoginNotAllowedException refusal = new PasswordLoginNotAllowedException("Sign in with your organization's single sign-on.");
        doThrow(refusal).when(policy).checkPasswordLogin(user);

        assertThatThrownBy(() -> provider.authenticate(login())).isSameAs(refusal);
        verify(security).logLoginAction(eq(user), any(), eq(ActionType.LOGIN), eq(refusal));
    }

    @Test
    void passingPolicyAllowsPasswordLogin() {
        provider.setPasswordLoginPolicies(List.of(policy));

        Authentication result = provider.authenticate(login());

        assertThat(result.isAuthenticated()).isTrue();
        verify(policy).checkPasswordLogin(user);
        verify(security).logLoginAction(any(), any(), eq(ActionType.LOGIN), isNull());
    }

    @Test
    void policyIsNotConsultedWhenThePasswordIsWrong() {
        provider.setPasswordLoginPolicies(List.of(policy));
        doThrow(new BadCredentialsException("Authentication Failed. Username or Password not valid."))
                .when(security).validateUserCredentials(any(), any(), eq(EMAIL), eq(PASSWORD));

        assertThatThrownBy(() -> provider.authenticate(login())).isInstanceOf(BadCredentialsException.class);
        verify(policy, never()).checkPasswordLogin(any());
    }

    @Test
    void worksWithoutPolicies() {
        assertThat(provider.authenticate(login()).isAuthenticated()).isTrue();
    }
}
