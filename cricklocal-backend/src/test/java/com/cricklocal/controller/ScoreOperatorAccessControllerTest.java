package com.cricklocal.controller;

import com.cricklocal.dto.ValidateScoreOperatorAccessRequest;
import com.cricklocal.dto.ValidateScoreOperatorAccessResponse;
import com.cricklocal.entity.Match;
import com.cricklocal.entity.ScoreOperatorAccess;
import com.cricklocal.service.AdminAccessService;
import com.cricklocal.service.AuthenticationService;
import com.cricklocal.service.PermissionAuthorizationService;
import com.cricklocal.service.ScoreOperatorAccessService;
import com.cricklocal.service.ScoreOperatorSessionService;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class ScoreOperatorAccessControllerTest {

    @Test
    void validatesSecurityCodeWithoutAnyAuthenticatedUser() {
        ScoreOperatorAccessService accessService =
                mock(ScoreOperatorAccessService.class);
        ScoreOperatorSessionService sessionService =
                mock(ScoreOperatorSessionService.class);
        AuthenticationService authenticationService =
                mock(AuthenticationService.class);
        AdminAccessService adminAccessService =
                mock(AdminAccessService.class);
        PermissionAuthorizationService permissionAuthorizationService =
                mock(PermissionAuthorizationService.class);

        Match match = mock(Match.class);
        when(match.getId()).thenReturn(42L);

        ScoreOperatorAccess access = new ScoreOperatorAccess();
        access.setMatch(match);

        Instant expiresAt = Instant.now().plusSeconds(7200);
        when(accessService.validateAccess("public-link-token", "123456"))
                .thenReturn(access);
        when(sessionService.createSession(42L))
                .thenReturn(new ScoreOperatorSessionService.CreatedOperatorSession(
                        "device-session-token", expiresAt));

        ScoreOperatorAccessController controller =
                new ScoreOperatorAccessController(
                        accessService,
                        sessionService,
                        authenticationService,
                        adminAccessService,
                        permissionAuthorizationService);

        ValidateScoreOperatorAccessResponse response =
                controller.validateAccess(
                        new ValidateScoreOperatorAccessRequest(
                                "public-link-token",
                                "123456"));

        assertEquals(42L, response.matchId());
        assertEquals("device-session-token", response.sessionToken());
        assertEquals(expiresAt, response.expiresAt());

        verify(accessService).validateAccess("public-link-token", "123456");
        verify(sessionService).createSession(42L);
        verifyNoInteractions(authenticationService, adminAccessService,
                permissionAuthorizationService);
    }
}
