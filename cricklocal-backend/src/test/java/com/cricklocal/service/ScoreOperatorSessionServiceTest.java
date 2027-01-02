package com.cricklocal.service;

import com.cricklocal.entity.Match;
import com.cricklocal.entity.ScoreOperatorSession;
import com.cricklocal.repository.InningsRepository;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.ScoreOperatorSessionRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ScoreOperatorSessionServiceTest {

    @Test
    void newDeviceSessionRevokesPreviousOperatorSession() {
        ScoreOperatorSessionRepository sessionRepository =
                mock(ScoreOperatorSessionRepository.class);
        MatchRepository matchRepository = mock(MatchRepository.class);
        InningsRepository inningsRepository = mock(InningsRepository.class);
        Match match = mock(Match.class);

        when(matchRepository.findById(42L)).thenReturn(Optional.of(match));
        when(sessionRepository.save(any(ScoreOperatorSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ScoreOperatorSessionService service =
                new ScoreOperatorSessionService(
                        sessionRepository,
                        matchRepository,
                        inningsRepository
                );

        ScoreOperatorSessionService.CreatedOperatorSession first =
                service.createSession(42L);
        ScoreOperatorSessionService.CreatedOperatorSession second =
                service.createSession(42L);

        assertNotEquals(first.sessionToken(), second.sessionToken());
        verify(sessionRepository, times(2)).save(any(ScoreOperatorSession.class));
        // Both session creations revoke any previous active session first.
        verify(sessionRepository, times(2)).deleteByMatchId(42L);
    }
}
