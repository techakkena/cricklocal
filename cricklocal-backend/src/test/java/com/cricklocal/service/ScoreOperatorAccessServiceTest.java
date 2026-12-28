package com.cricklocal.service;

import com.cricklocal.entity.Match;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.ScoreOperatorAccessRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScoreOperatorAccessServiceTest {

    @Test
    void revokingConsumedOperatorLinkAlsoRevokesItsActiveSession() {
        ScoreOperatorAccessRepository accessRepository =
                mock(ScoreOperatorAccessRepository.class);
        MatchRepository matchRepository = mock(MatchRepository.class);
        ScoreOperatorSessionService sessionService =
                mock(ScoreOperatorSessionService.class);

        Match match = mock(Match.class);
        when(matchRepository.findById(42L)).thenReturn(Optional.of(match));
        // A successfully validated link is already marked inactive.
        when(accessRepository.findFirstByMatchAndActiveTrue(match))
                .thenReturn(Optional.empty());

        ScoreOperatorAccessService service =
                new ScoreOperatorAccessService(
                        accessRepository,
                        matchRepository,
                        sessionService
                );

        service.revokeAccess(42L);

        verify(sessionService).revokeExistingSessions(42L);
    }
}
