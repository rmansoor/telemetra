// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.security.auth;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.thingsboard.server.service.security.model.SecurityUser;
import org.thingsboard.server.service.security.model.UserPrincipal;
import org.thingsboard.server.common.data.security.Authority;
/** Looks up the current required policy, never trusting a stale token's role metadata. */
@Service
public class RequiredUserPolicyService {
    public static final String FIELD = "requiredAccessPolicy";
    private final JdbcTemplate jdbc;
    private final ObjectProvider<RequiredUserPolicy> policies;
    private final ObjectMapper mapper;
    public RequiredUserPolicyService(JdbcTemplate jdbc,ObjectProvider<RequiredUserPolicy> policies,ObjectMapper mapper) {
        this.jdbc=jdbc;this.policies=policies;this.mapper=mapper;
    }
    public void validate(SecurityUser user) {
        if(user.getUserPrincipal()==null||user.getUserPrincipal().getType()!=UserPrincipal.Type.USER_NAME||user.getId()==null||
                (user.getAuthority()!=Authority.CUSTOMER_USER&&user.getAuthority()!=Authority.TENANT_ADMIN&&user.getAuthority()!=Authority.SYS_ADMIN))return;
        var info=jdbc.queryForList("SELECT additional_info FROM tb_user WHERE id=?",String.class,user.getId().getId());
        if(info.size()!=1)throw denied();
        String required;
        try {
            var node=mapper.readTree(info.get(0)==null?"{}":info.get(0));
            if(node==null||!node.has(FIELD))return;
            if(!node.get(FIELD).isTextual()||node.get(FIELD).asText().isBlank())throw denied();
            required=node.get(FIELD).asText();
        } catch(Exception e){throw denied();}
        var matches=policies.orderedStream().filter(policy->required.equals(policy.getId())).toList();
        if(matches.size()!=1)throw denied();
        matches.get(0).validate(user);
    }
    private BadCredentialsException denied(){return new BadCredentialsException("Account authorization policy is unavailable.");}
}
