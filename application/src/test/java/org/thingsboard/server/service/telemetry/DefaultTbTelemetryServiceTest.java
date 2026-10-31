// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package org.thingsboard.server.service.telemetry;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import org.junit.jupiter.api.Test;
import org.thingsboard.server.common.data.id.DeviceId;
import org.thingsboard.server.common.data.id.TenantId;
import org.thingsboard.server.common.data.kv.Aggregation;
import org.thingsboard.server.dao.timeseries.TimeseriesService;
import org.thingsboard.server.service.security.AccessValidator;
import org.thingsboard.server.service.security.ValidationCallback;
import org.thingsboard.server.service.security.ValidationResult;
import org.thingsboard.server.service.security.model.SecurityUser;
import org.thingsboard.server.service.security.permission.Operation;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DefaultTbTelemetryServiceTest {
    @Test
    void rejectedValidationNeverQueriesHistory() {
        for (ValidationResult result : List.of(ValidationResult.accessDenied("denied"),
                ValidationResult.entityNotFound("missing"), ValidationResult.unauthorized("unauthorized"),
                ValidationResult.internalError("unavailable"))) {
            TimeseriesService timeseries = mock(TimeseriesService.class);
            AccessValidator validator = validatorReturning(result);
            var service = new DefaultTbTelemetryService(timeseries, validator);
            var failure = assertThrows(ExecutionException.class, () -> history(service).get());
            assertEquals(ValidationCallback.getException(result).getClass(), failure.getCause().getClass());
            verifyNoInteractions(timeseries);
        }
    }

    @Test
    void permittedValidationReadsHistory() throws Exception {
        TimeseriesService timeseries = mock(TimeseriesService.class);
        when(timeseries.findAll(any(), any(), anyList())).thenReturn(Futures.immediateFuture(List.of()));
        var service = new DefaultTbTelemetryService(timeseries, validatorReturning(ValidationResult.ok(null)));
        assertTrue(history(service).get().isEmpty());
        verify(timeseries).findAll(any(), any(), anyList());
    }

    @SuppressWarnings("unchecked")
    private AccessValidator validatorReturning(ValidationResult result) {
        AccessValidator validator = mock(AccessValidator.class);
        doAnswer(invocation -> {
            ((FutureCallback<ValidationResult>) invocation.getArgument(3)).onSuccess(result);
            return null;
        }).when(validator).validate(any(), eq(Operation.READ_TELEMETRY), any(), any());
        return validator;
    }

    private com.google.common.util.concurrent.ListenableFuture<List<org.thingsboard.server.common.data.kv.TsKvEntry>>
            history(DefaultTbTelemetryService service) {
        SecurityUser user = new SecurityUser();
        user.setTenantId(new TenantId(UUID.randomUUID()));
        return service.getTimeseries(new DeviceId(UUID.randomUUID()), List.of("qaProbe"), 0L, 1000L,
                null, 0L, null, 100, Aggregation.NONE, "DESC", false, user);
    }
}
