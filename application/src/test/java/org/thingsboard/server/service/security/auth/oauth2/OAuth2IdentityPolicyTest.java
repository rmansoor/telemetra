// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.security.auth.oauth2;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.junit.jupiter.api.Test;
import org.thingsboard.server.common.data.oauth2.OAuth2Client;
import org.thingsboard.server.common.data.oauth2.MapperType;
import org.thingsboard.server.common.data.oauth2.OAuth2MapperConfig;
import org.thingsboard.server.service.security.model.SecurityUser;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OAuth2IdentityPolicyTest {
    OAuth2ClientMapperProvider mappers=mock(OAuth2ClientMapperProvider.class);
    Oauth2AuthenticationSuccessHandler handler=new Oauth2AuthenticationSuccessHandler(null,mappers,null,null,null,null);
    OAuth2Client client=new OAuth2Client();
    @Test void missingRequiredPolicyNeverFallsBackToEmailMapper() {
        client.setAdditionalInfo(JsonNodeFactory.instance.objectNode().put("identityPolicy","required"));
        assertThrows(IllegalArgumentException.class,()->handler.resolveIdentity(null,null,"",client));
        verifyNoInteractions(mappers);
    }
    @Test void registeredPolicyResolvesIdentityAndAmbiguousPolicyFailsClosed() {
        client.setAdditionalInfo(JsonNodeFactory.instance.objectNode().put("identityPolicy","required"));
        OAuth2IdentityPolicy policy=mock(OAuth2IdentityPolicy.class); when(policy.getId()).thenReturn("required");
        SecurityUser user=new SecurityUser(); when(policy.resolve(null,client)).thenReturn(user);
        handler.setIdentityPolicies(List.of(policy)); assertSame(user,handler.resolveIdentity(null,null,"",client));
        handler.setIdentityPolicies(List.of(policy,policy)); assertThrows(IllegalArgumentException.class,()->handler.resolveIdentity(null,null,"",client));
        verifyNoInteractions(mappers);
    }
    @Test void ordinaryOAuthClientRetainsItsBaselineMapper() {
        client.setMapperConfig(OAuth2MapperConfig.builder().type(MapperType.BASIC).build());
        OAuth2ClientMapper mapper=mock(OAuth2ClientMapper.class); when(mappers.getOAuth2ClientMapperByType(MapperType.BASIC)).thenReturn(mapper);
        SecurityUser user=new SecurityUser(); when(mapper.getOrCreateUserByClientPrincipal(null,null,"token",client)).thenReturn(user);
        assertSame(user,handler.resolveIdentity(null,null,"token",client));
    }
}
