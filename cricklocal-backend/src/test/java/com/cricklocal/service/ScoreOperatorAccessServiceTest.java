package com.cricklocal.service;

import com.cricklocal.entity.Match;
import com.cricklocal.entity.ScoreOperatorAccess;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.ScoreOperatorAccessRepository;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoreOperatorAccessServiceTest {


    @Test
    void securityCodeCanBeUsedOnMultipleDevicesWhileLinkRemainsActive() {
        ScoreOperatorAccessRepository accessRepository =
                mock(ScoreOperatorAccessRepository.class);
        MatchRepository matchRepository = mock(MatchRepository.class);
        ScoreOperatorSessionService sessionService =
                mock(ScoreOperatorSessionService.class);

        Match match = mock(Match.class);
        ScoreOperatorAccess access = new ScoreOperatorAccess();
        access.setMatch(match);
        access.setAccessToken("shared-device-access-token");
        access.setSecurityCodeHash(hashSecurityCode("123456"));
        access.setActive(true);
        access.setExpiresAt(Instant.now().plusSeconds(3600));

        when(accessRepository.findByAccessTokenAndActiveTrue(
                "shared-device-access-token"))
                .thenReturn(Optional.of(access));

        ScoreOperatorAccessService service =
                new ScoreOperatorAccessService(
                        accessRepository,
                        matchRepository,
                        sessionService
                );

        service.validateAccess("shared-device-access-token", "123456");
        service.validateAccess("shared-device-access-token", "123456");

        // The access link remains reusable until expiry or admin revocation.
        assertTrue(access.isActive());
        verify(accessRepository, org.mockito.Mockito.times(2))
                .findByAccessTokenAndActiveTrue("shared-device-access-token");
        verify(accessRepository, org.mockito.Mockito.never()).save(access);
        verifyNoInteractions(sessionService);
    }

    private String hashSecurityCode(String code) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(code.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    @Test
    void revokingOperatorLinkAlsoRevokesExistingDeviceSessions() {
        ScoreOperatorAccessRepository accessRepository =
                mock(ScoreOperatorAccessRepository.class);
        MatchRepository matchRepository = mock(MatchRepository.class);
        ScoreOperatorSessionService sessionService =
                mock(ScoreOperatorSessionService.class);

        Match match = mock(Match.class);
        when(matchRepository.findById(42L)).thenReturn(Optional.of(match));
        // The access row may already be expired or otherwise inactive.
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
