// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.api;

import com.telemetra.changeplan.model.ChangePlan;
import com.telemetra.changeplan.model.ChangePlanRequest;
import com.telemetra.changeplan.service.ChangePlanCaller;
import com.telemetra.changeplan.service.ChangePlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.thingsboard.server.common.data.User;
import org.thingsboard.server.common.data.exception.ThingsboardErrorCode;
import org.thingsboard.server.common.data.exception.ThingsboardException;

import java.net.URI;
import java.util.UUID;

/**
 * Change-plan REST API, A0-S1 part: create, replace a draft, submit and read (spec "REST API").
 */
@RestController
@ConditionalOnExpression("'${service.type:null}'=='monolith' || '${service.type:null}'=='tb-core'")
@RequestMapping("/api/telemetra/changePlans")
public class ChangePlanController {

    private final ChangePlanService service;

    public ChangePlanController(ChangePlanService service) {
        this.service = service;
    }

    @Operation(summary = "Create a change plan",
            description = "Stores a DRAFT, or a PROPOSED plan when submit=true. No platform entity is written. "
                    + "Origin, tenant and proposer are set by the server; claimed values in the body are ignored.")
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN', 'CUSTOMER_USER')")
    @PostMapping
    public ResponseEntity<ChangePlan> create(@RequestBody ChangePlanRequest request,
                                             @Parameter(description = "Submit immediately (DRAFT → PROPOSED)")
                                             @RequestParam(name = "submit", defaultValue = "false") boolean submit,
                                             @RequestHeader(name = HttpHeaders.USER_AGENT, required = false) String userAgent)
            throws ThingsboardException {
        ChangePlan plan = service.create(currentCaller(), ChannelProvenance.fromUserAgent(userAgent), request, submit);
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create("/api/telemetra/changePlans/" + plan.getId()))
                .body(plan);
    }

    @Operation(summary = "Replace the content of a DRAFT plan", description = "409 once the plan is submitted: it is immutable.")
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN', 'CUSTOMER_USER')")
    @PutMapping("/{planId}")
    public ChangePlan replace(@PathVariable("planId") UUID planId, @RequestBody ChangePlanRequest request) throws ThingsboardException {
        return service.replace(currentCaller(), planId, request);
    }

    @Operation(summary = "Submit a DRAFT plan", description = "DRAFT → PROPOSED; fixes planHash.")
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN', 'CUSTOMER_USER')")
    @PostMapping("/{planId}/submit")
    public ChangePlan submit(@PathVariable("planId") UUID planId) throws ThingsboardException {
        return service.submit(currentCaller(), planId);
    }

    @Operation(summary = "Get a change plan")
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN', 'CUSTOMER_USER')")
    @GetMapping("/{planId}")
    public ChangePlan get(@PathVariable("planId") UUID planId) throws ThingsboardException {
        return service.get(currentCaller(), planId);
    }

    static ChangePlanCaller currentCaller() throws ThingsboardException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof User user) || user.getId() == null) {
            throw new ThingsboardException("You aren't authorized to perform this operation!", ThingsboardErrorCode.AUTHENTICATION);
        }
        UUID tenantId = user.getTenantId() == null || user.getTenantId().isSysTenantId() ? null : user.getTenantId().getId();
        UUID customerId = user.getCustomerId() == null || user.getCustomerId().isNullUid() ? null : user.getCustomerId().getId();
        return new ChangePlanCaller(tenantId, customerId, user.getId().getId(), user.getAuthority());
    }

}
