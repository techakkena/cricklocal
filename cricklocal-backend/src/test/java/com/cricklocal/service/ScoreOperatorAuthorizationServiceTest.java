package com.cricklocal.service;

import com.cricklocal.entity.Match;
import com.cricklocal.entity.ScoreOperatorSession;
import com.cricklocal.exception.ForbiddenException;
import com.cricklocal.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScoreOperatorAuthorizationServiceTest {

    @Test
    void allowsOnlyTheMatchBoundToTheOperatorSession() {
        ScoreOperatorSessionService sessionService =
                mock(ScoreOperatorSessionService.class);
        ScoreOperatorAuthorizationService authorizationService =
                new ScoreOperatorAuthorizationService(sessionService);

        ScoreOperatorSession session = mock(ScoreOperatorSession.class);
        Match match = mock(Match.class);
        when(sessionService.validateSession("valid-session"))
                .thenReturn(session);
        when(session.getMatch()).thenReturn(match);
        when(match.getId()).thenReturn(42L);

        assertTrue(authorizationService.canAccessMatch(42L, "valid-session"));
        assertFalse(authorizationService.canAccessMatch(99L, "valid-session"));
    }

    @Test
    void skipsOperatorValidationWhenAuthenticatedPermissionPathHasNoSessionHeader() {
        ScoreOperatorSessionService sessionService =
                mock(ScoreOperatorSessionService.class);
        ScoreOperatorAuthorizationService authorizationService =
                new ScoreOperatorAuthorizationService(sessionService);

        authorizationService.requireSessionForMatchIfProvided(null, 42L);
        authorizationService.requireSessionForInningsIfProvided("", 700L);

        verify(sessionService, never()).validateSession("unused");
        verify(sessionService, never()).validateSessionForInnings("unused", 700L);
    }

    @Test
    void rejectsMissingOrInvalidMatchSession() {
        ScoreOperatorSessionService sessionService =
                mock(ScoreOperatorSessionService.class);
        ScoreOperatorAuthorizationService authorizationService =
                new ScoreOperatorAuthorizationService(sessionService);

        when(sessionService.validateSession("invalid-session"))
                .thenThrow(new ForbiddenException("Invalid score operator session"));

        assertFalse(authorizationService.canAccessMatch(42L, null));
        assertFalse(authorizationService.canAccessMatch(42L, ""));
        assertFalse(authorizationService.canAccessMatch(42L, "invalid-session"));
        verify(sessionService, never()).validateSession(null);
    }

    @Test
    void allowsInningsOnlyWhenSessionServiceConfirmsItsMatch() {
        ScoreOperatorSessionService sessionService =
                mock(ScoreOperatorSessionService.class);
        ScoreOperatorAuthorizationService authorizationService =
                new ScoreOperatorAuthorizationService(sessionService);

        ScoreOperatorSession session = mock(ScoreOperatorSession.class);
        when(sessionService.validateSessionForInnings("valid-session", 700L))
                .thenReturn(session);

        assertTrue(authorizationService.canAccessInnings(700L, "valid-session"));
    }

    @Test
    void rejectsInvalidSessionOrUnknownInnings() {
        ScoreOperatorSessionService sessionService =
                mock(ScoreOperatorSessionService.class);
        ScoreOperatorAuthorizationService authorizationService =
                new ScoreOperatorAuthorizationService(sessionService);

        when(sessionService.validateSessionForInnings("invalid-session", 700L))
                .thenThrow(new ForbiddenException("Invalid score operator session"));
        when(sessionService.validateSessionForInnings("valid-session", 999L))
                .thenThrow(new ResourceNotFoundException("Innings not found"));

        assertFalse(authorizationService.canAccessInnings(700L, "invalid-session"));
        assertFalse(authorizationService.canAccessInnings(999L, "valid-session"));
        assertFalse(authorizationService.canAccessInnings(null, "valid-session"));
    }
}
