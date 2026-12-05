// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.security.auth;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.thingsboard.server.service.security.model.*;
import org.thingsboard.server.common.data.id.UserId;
import org.thingsboard.server.common.data.security.Authority;
import java.util.*;
import java.util.stream.Stream;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
public class RequiredUserPolicyServiceTest {
    JdbcTemplate jdbc=mock(JdbcTemplate.class);
    @SuppressWarnings("unchecked") ObjectProvider<RequiredUserPolicy> policies=mock(ObjectProvider.class);
    UserId id=new UserId(UUID.randomUUID());
    SecurityUser user=mock(SecurityUser.class);
    RequiredUserPolicyService service=new RequiredUserPolicyService(jdbc,policies,new ObjectMapper());
    void info(String json){when(user.getUserPrincipal()).thenReturn(new UserPrincipal(UserPrincipal.Type.USER_NAME,"qa@example.test"));when(user.getId()).thenReturn(id);when(user.getAuthority()).thenReturn(Authority.CUSTOMER_USER);when(jdbc.queryForList("SELECT additional_info FROM tb_user WHERE id=?",String.class,id.getId())).thenReturn(List.of(json));}
    @Test public void ordinaryUsersDoNotRequireAPolicy(){info("{}");service.validate(user);verifyNoInteractions(policies);}
    @Test public void missingAndDuplicateNamedPoliciesFailClosed(){
        info("{\"requiredAccessPolicy\":\"test\"}");when(policies.orderedStream()).thenAnswer(i->Stream.empty());assertThrows(BadCredentialsException.class,()->service.validate(user));
        RequiredUserPolicy p=mock(RequiredUserPolicy.class);when(p.getId()).thenReturn("test");when(policies.orderedStream()).thenAnswer(i->Stream.of(p,p));assertThrows(BadCredentialsException.class,()->service.validate(user));verify(p,never()).validate(any());
    }
    @Test public void currentMetadataSelectsAndRechecksTheNamedPolicy(){info("{\"requiredAccessPolicy\":\"test\"}");var p=mock(RequiredUserPolicy.class);when(p.getId()).thenReturn("test");when(policies.orderedStream()).thenAnswer(i->Stream.of(p));service.validate(user);verify(p).validate(user);}
    @Test public void deletedUsersAndMalformedPolicyMetadataAreDenied(){info("{\"requiredAccessPolicy\":false}");assertThrows(BadCredentialsException.class,()->service.validate(user));when(jdbc.queryForList("SELECT additional_info FROM tb_user WHERE id=?",String.class,id.getId())).thenReturn(List.of());assertThrows(BadCredentialsException.class,()->service.validate(user));}
    @Test public void publicPrincipalsDoNotQueryUserRows(){when(user.getUserPrincipal()).thenReturn(new UserPrincipal(UserPrincipal.Type.PUBLIC_ID,"public"));service.validate(user);verifyNoInteractions(jdbc,policies);}
}
