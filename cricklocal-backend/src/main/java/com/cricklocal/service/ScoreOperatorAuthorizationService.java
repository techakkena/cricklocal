package com.cricklocal.service;

import com.cricklocal.entity.ScoreOperatorSession;
import com.cricklocal.exception.ForbiddenException;
import com.cricklocal.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ScoreOperatorAuthorizationService {

    private static final String SESSION_HEADER = "X-Score-Operator-Session";
    private final ScoreOperatorSessionService sessionService;

    public ScoreOperatorAuthorizationService(ScoreOperatorSessionService sessionService) {
        this.sessionService = sessionService;
    }

    public ScoreOperatorSession requireSessionForInnings(String sessionToken, Long inningsId) {
        return sessionService.validateSessionForInnings(sessionToken, inningsId);
    }

    public static String getSessionHeader() {
        return SESSION_HEADER;
    }

    public ScoreOperatorSession requireSessionForMatch(String sessionToken, Long matchId) {
        ScoreOperatorSession session = sessionService.validateSession(sessionToken);
        if (!session.getMatch().getId().equals(matchId)) {
            throw new ForbiddenException("Score operator session does not belong to this match");
        }
        return session;
    }

    /**
     * Validate the session when the request is using the public operator flow.
     * An authenticated CricketLocal user may continue through the independent
     * permission and workspace checks in the controller's @PreAuthorize rule.
     */
    public void requireSessionForInningsIfProvided(String sessionToken, Long inningsId) {
        if (sessionToken != null && !sessionToken.isBlank()) {
            requireSessionForInnings(sessionToken, inningsId);
        }
    }

    public void requireSessionForMatchIfProvided(String sessionToken, Long matchId) {
        if (sessionToken != null && !sessionToken.isBlank()) {
            requireSessionForMatch(sessionToken, matchId);
        }
    }

    /** A valid, unexpired operator session is scoped to exactly one match. */
    public boolean canAccessMatch(Long matchId, String sessionToken) {
        if (matchId == null || sessionToken == null || sessionToken.isBlank()) {
            return false;
        }
        try {
            requireSessionForMatch(sessionToken, matchId);
            return true;
        } catch (ForbiddenException exception) {
            return false;
        }
    }

    /** An operator session may access only innings belonging to its match. */
    public boolean canAccessInnings(Long inningsId, String sessionToken) {
        if (inningsId == null || sessionToken == null || sessionToken.isBlank()) {
            return false;
        }
        try {
            requireSessionForInnings(sessionToken, inningsId);
            return true;
        } catch (ForbiddenException | ResourceNotFoundException exception) {
            return false;
        }
    }
}
