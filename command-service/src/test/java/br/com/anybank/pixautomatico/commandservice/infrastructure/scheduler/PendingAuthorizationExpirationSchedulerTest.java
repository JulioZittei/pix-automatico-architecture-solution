package br.com.anybank.pixautomatico.commandservice.infrastructure.scheduler;

import br.com.anybank.pixautomatico.command.application.ExpireAuthorizationCommandService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PendingAuthorizationExpirationSchedulerTest {

    @Mock
    private ExpireAuthorizationCommandService expireService;

    @Test
    void shouldExpireOverdueAuthorizationsWithConfiguredOrDefaultBatchSizeWhenEnabled() {
        when(expireService.expireOverduePending(25)).thenReturn(2);
        PendingAuthorizationExpirationScheduler scheduler = new PendingAuthorizationExpirationScheduler(
                expireService,
                new ExpirationJobProperties(true, 5000L, 25)
        );
        scheduler.expireOverdueAuthorizations();
        verify(expireService).expireOverduePending(25);

        when(expireService.expireOverduePending(50)).thenReturn(0);
        PendingAuthorizationExpirationScheduler defaultScheduler = new PendingAuthorizationExpirationScheduler(
                expireService,
                new ExpirationJobProperties(null, null, null)
        );
        defaultScheduler.expireOverdueAuthorizations();
        verify(expireService).expireOverduePending(50);
    }

    @Test
    void shouldSkipExecutionWhenDisabledAndSwallowUnexpectedRuntimeFailure() {
        PendingAuthorizationExpirationScheduler disabledScheduler = new PendingAuthorizationExpirationScheduler(
                expireService,
                new ExpirationJobProperties(false, 5000L, 20)
        );
        disabledScheduler.expireOverdueAuthorizations();
        verify(expireService, never()).expireOverduePending(20);

        when(expireService.expireOverduePending(10)).thenThrow(new IllegalStateException("DynamoDB unavailable"));
        PendingAuthorizationExpirationScheduler resilientScheduler = new PendingAuthorizationExpirationScheduler(
                expireService,
                new ExpirationJobProperties(true, 5000L, 10)
        );
        assertThatCode(resilientScheduler::expireOverdueAuthorizations).doesNotThrowAnyException();
    }
}

