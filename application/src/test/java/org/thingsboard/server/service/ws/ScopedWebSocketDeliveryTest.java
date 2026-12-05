// SPDX-FileCopyrightText: Copyright The Thingsboard Authors
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.ws;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.MoreExecutors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.thingsboard.server.common.data.id.DeviceId;
import org.thingsboard.server.common.data.id.TenantId;
import org.thingsboard.server.dao.attributes.AttributesService;
import org.thingsboard.server.dao.tenant.TbTenantProfileCache;
import org.thingsboard.server.dao.timeseries.TimeseriesService;
import org.thingsboard.server.queue.discovery.TbServiceInfoProvider;
import org.thingsboard.server.service.security.AccessValidator;
import org.thingsboard.server.service.security.ValidationResult;
import org.thingsboard.server.service.security.model.SecurityUser;
import org.thingsboard.server.service.security.permission.Operation;
import org.thingsboard.server.service.security.permission.ScopedEntityAccessPolicy;
import org.thingsboard.server.service.subscription.SubscriptionErrorCode;
import org.thingsboard.server.service.subscription.TbEntityDataSubscriptionService;
import org.thingsboard.server.service.subscription.TbLocalSubscriptionService;
import org.thingsboard.server.service.ws.notification.NotificationCommandsHandler;
import org.thingsboard.server.service.ws.telemetry.sub.TelemetrySubscriptionUpdate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ScopedWebSocketDeliveryTest {
    private DefaultWebSocketService service;
    private AccessValidator validator;
    private WebSocketMsgEndpoint endpoint;
    private TbLocalSubscriptionService subscriptions;
    private WebSocketSessionRef session;
    private DeviceId device;
    private FutureCallback<ValidationResult> callback;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        validator = mock(AccessValidator.class);
        endpoint = mock(WebSocketMsgEndpoint.class);
        subscriptions = mock(TbLocalSubscriptionService.class);
        service = new DefaultWebSocketService(subscriptions, mock(TbEntityDataSubscriptionService.class),
                mock(NotificationCommandsHandler.class), endpoint, validator, mock(AttributesService.class),
                mock(TimeseriesService.class), mock(TbServiceInfoProvider.class), mock(TbTenantProfileCache.class));
        ReflectionTestUtils.setField(service, "executor", MoreExecutors.newDirectExecutorService());
        SecurityUser user = new SecurityUser();
        user.setTenantId(new TenantId(UUID.randomUUID()));
        session = WebSocketSessionRef.builder().sessionId("scoped-session").securityCtx(user).build();
        Map<String, WsSessionMetaData> sessions = (Map<String, WsSessionMetaData>) ReflectionTestUtils.getField(service, "wsSessionsMap");
        sessions.put(session.getSessionId(), new WsSessionMetaData(session));
        ScopedEntityAccessPolicy policy = mock(ScopedEntityAccessPolicy.class);
        when(policy.isRestricted(user)).thenReturn(true);
        service.setScopedEntityAccessPolicy(policy);
        device = new DeviceId(UUID.randomUUID());
        register();
        doAnswer(invocation -> { callback = invocation.getArgument(3); return null; })
                .when(validator).validate(eq(user), eq(Operation.READ_TELEMETRY), eq(device), any());
    }

    @Test
    void notificationCommandIsRejectedBeforeItsHandlerCanReadOrMutateData() throws Exception {
        ReflectionTestUtils.setField(service,"cmdsHandlers",new java.util.EnumMap<>(WsCmdType.class));
        var command = new org.thingsboard.server.service.ws.notification.cmd.NotificationsSubCmd();
        command.setCmdId(88); command.setLimit(10);
        service.handleCommands(session,new WsCommandsWrapper(null,List.of(command)));
        verify(endpoint).send(eq(session),eq(88),contains("unavailable for restricted device access"));
        verifyNoInteractions(ReflectionTestUtils.getField(service,"notificationCmdsHandler"));
    }
    @Test
    void authorizedUpdateIsDeliveredAfterCurrentScopeCheck() throws Exception {
        update();
        verifyNoInteractions(endpoint);
        callback.onSuccess(ValidationResult.ok(null));
        verify(endpoint).send(eq(session), eq(7), anyString());
    }

    @Test
    void deniedUpdateCancelsSubscriptionAndSendsOnlyError() throws Exception {
        update();
        callback.onSuccess(ValidationResult.accessDenied("removed"));
        verify(subscriptions).cancelSubscription(session.getTenantId(), session.getSessionId(), 1);
        verify(endpoint).send(eq(session), eq(7), contains("Device access changed"));
        clearInvocations(endpoint, validator);
        update();
        verifyNoInteractions(endpoint, validator);
    }

    @Test
    void failedValidationRevokesAccess() throws Exception {
        update();
        callback.onFailure(new IllegalStateException("storage unavailable"));
        verify(subscriptions).cancelSubscription(session.getTenantId(), session.getSessionId(), 1);
        verify(endpoint).send(eq(session), eq(7), contains("Device access changed"));
    }

    @Test
    void oldAuthorizationCallbackCannotDeliverAfterCommandReplacement() {
        update();
        register();
        callback.onSuccess(ValidationResult.ok(null));
        verifyNoInteractions(endpoint);
    }

    @Test
    @SuppressWarnings("unchecked")
    void oldAuthorizationCallbackCannotDeliverAfterSessionRemoval() {
        update();
        ((Map<?, ?>) ReflectionTestUtils.getField(service, "wsSessionsMap")).clear();
        callback.onSuccess(ValidationResult.ok(null));
        verifyNoInteractions(endpoint);
    }

    @Test
    void protocolErrorsDoNotStartAnotherAuthorizationCheck() throws Exception {
        service.sendError(session, 7, SubscriptionErrorCode.UNAUTHORIZED, "denied");
        verifyNoInteractions(validator);
        verify(endpoint).send(eq(session), eq(7), contains("denied"));
    }

    @Test
    void deniedOneShotHistorySendsAnErrorWithoutARegisteredSubscription() throws Exception {
        var command = new org.thingsboard.server.service.ws.telemetry.cmd.v1.GetHistoryCmd(
                31, "DEVICE", device.getId().toString(), "qaProbe", 0L, 1000L, 0L, 100, "NONE");
        ReflectionTestUtils.invokeMethod(service, "handleWsHistoryCmd", session, command);
        callback.onSuccess(ValidationResult.accessDenied("removed"));
        verify(endpoint).send(eq(session), eq(31), contains("Unauthorized"));
        verifyNoInteractions(ReflectionTestUtils.getField(service, "tsService"));
    }

    private void register() {
        ReflectionTestUtils.invokeMethod(service, "registerNewSessionSubId", session.getSessionId(), session,
                7, device, Operation.READ_TELEMETRY);
    }

    private void update() {
        service.sendUpdate(session.getSessionId(), 7, new TelemetrySubscriptionUpdate(7, List.of()));
    }
}
