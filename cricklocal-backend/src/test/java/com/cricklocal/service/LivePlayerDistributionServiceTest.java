package com.cricklocal.service;

import tools.jackson.databind.json.JsonMapper;
import com.cricklocal.dto.LivePlayerDistributionPickResponse;
import com.cricklocal.dto.LivePlayerDistributionRemainingPlayerRequest;
import com.cricklocal.dto.LivePlayerDistributionTeamPlayerRequest;
import com.cricklocal.dto.LivePlayerDistributionSnapshotRequest;
import com.cricklocal.dto.LivePlayerDistributionAccessResponse;
import com.cricklocal.dto.PublicLivePlayerDistributionResponse;
import com.cricklocal.entity.Workspace;
import com.cricklocal.entity.WorkspacePublicPlayerDistribution;
import com.cricklocal.repository.WorkspacePublicPlayerDistributionRepository;
import com.cricklocal.repository.WorkspaceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LivePlayerDistributionServiceTest {

    @Test
    void startsRevocableLiveLinkForCurrentWorkspace() {
        Fixture fixture = new Fixture();
        LivePlayerDistributionSnapshotRequest snapshot = fixture.snapshot();

        when(fixture.repository.findByWorkspace_Id(24L)).thenReturn(Optional.empty());
        when(fixture.repository.save(any(WorkspacePublicPlayerDistribution.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        LivePlayerDistributionAccessResponse response =
                fixture.service.startLiveLink(fixture.authentication, snapshot);

        assertTrue(response.isActive());
        assertNotNull(response.getAccessToken());
        assertEquals(64, response.getAccessToken().length());
        assertTrue(response.getAccessToken().matches("[0-9a-f]{64}"));
        assertEquals("CMR Unity Series", response.getSnapshot().getSeriesName());
        verify(fixture.repository).save(any(WorkspacePublicPlayerDistribution.class));
    }

    @Test
    void savesLiveSnapshotOnlyForTheCurrentWorkspaceToken() {
        Fixture fixture = new Fixture();
        WorkspacePublicPlayerDistribution distribution = fixture.activeDistribution();
        LivePlayerDistributionSnapshotRequest updated = fixture.snapshot();
        updated.setNextPickSide("B");

        when(fixture.repository.findByWorkspace_IdAndActiveTrue(24L))
                .thenReturn(Optional.of(distribution));
        when(fixture.repository.save(distribution)).thenReturn(distribution);

        LivePlayerDistributionAccessResponse response =
                fixture.service.updateLiveSnapshot(
                        fixture.authentication,
                        "active-live-token",
                        updated);

        assertTrue(response.isActive());
        assertEquals("B", response.getSnapshot().getNextPickSide());
        verify(fixture.repository).save(distribution);
    }

    @Test
    void publicSnapshotExposesOnlyDisplayFieldsAndNoInternalPlayerIds() throws Exception {
        Fixture fixture = new Fixture();
        WorkspacePublicPlayerDistribution distribution = fixture.activeDistribution();
        distribution.setSnapshotJson(fixture.mapper.writeValueAsString(fixture.snapshot()));

        when(fixture.repository.findByAccessTokenAndActiveTrue("active-live-token"))
                .thenReturn(Optional.of(distribution));

        PublicLivePlayerDistributionResponse response =
                fixture.service.getPublicSnapshot("active-live-token");

        assertEquals("CMR Unity Series", response.getSeriesName());
        assertEquals("UNREGISTERED", response.getPlayerListView());
        assertEquals(8, response.getTotalPlayerCount());
        assertEquals(2, response.getTeamAPlayers().size());
        assertEquals("Captain A", response.getTeamAPlayers().get(0).getPlayerName());
        assertTrue(response.getTeamAPlayers().get(0).isCaptain());
        assertEquals("Sample Batter", response.getTeamAPlayers().get(1).getPlayerName());
        assertEquals(7, response.getTeamAPlayers().get(1).getJerseyNumber());
        assertFalse(response.getTeamAPlayers().get(1).isCaptain());
        assertTrue(response.getTeamBPlayers().isEmpty());
        assertEquals(1, response.getRemainingPlayers().size());
        assertEquals("Sample Unpicked", response.getRemainingPlayers().get(0).getPlayerName());
        assertEquals("BOWLER", response.getRemainingPlayers().get(0).getCategory());
        assertNull(response.getRemainingPlayers().get(0).getJerseyNumber());
        assertTrue(response.getRemainingPlayers().get(0).getTeamNames().isEmpty());

        assertFalse(java.util.Arrays.stream(
                        response.getTeamAPlayers().get(0).getClass().getMethods())
                .anyMatch(method -> method.getName().equals("getPlayerId")));
        assertFalse(java.util.Arrays.stream(
                        response.getRemainingPlayers().get(0).getClass().getMethods())
                .anyMatch(method -> method.getName().equals("getPlayerId")));
        assertFalse(java.util.Arrays.stream(response.getClass().getMethods())
                .anyMatch(method -> method.getName().equals("getPicks")));
    }

    @Test
    void publicSnapshotReflectsTheOrganiserSelectedPlayerListView() throws Exception {
        Fixture fixture = new Fixture();
        WorkspacePublicPlayerDistribution distribution = fixture.activeDistribution();
        LivePlayerDistributionSnapshotRequest snapshot = fixture.snapshot();
        snapshot.setPlayerListView("ALL");
        snapshot.getRemainingPlayers().get(0).setTeamNames(List.of("CMR Veterans"));
        snapshot.getRemainingPlayers().get(0).setJerseyNumber(12);
        distribution.setSnapshotJson(fixture.mapper.writeValueAsString(snapshot));

        when(fixture.repository.findByAccessTokenAndActiveTrue("active-live-token"))
                .thenReturn(Optional.of(distribution));

        PublicLivePlayerDistributionResponse response =
                fixture.service.getPublicSnapshot("active-live-token");

        assertEquals("ALL", response.getPlayerListView());
        assertEquals(8, response.getTotalPlayerCount());
        assertEquals(
                List.of("CMR Veterans"),
                response.getRemainingPlayers().get(0).getTeamNames());
        assertEquals(12, response.getRemainingPlayers().get(0).getJerseyNumber());
    }

    @Test
    void revokedOrUnknownTokensCannotReadTheLiveSnapshot() {
        Fixture fixture = new Fixture();
        when(fixture.repository.findByAccessTokenAndActiveTrue("revoked-token"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResponseStatusException.class,
                () -> fixture.service.getPublicSnapshot("revoked-token"));
    }

    @Test
    void playerWithoutPermanentWorkspaceVisibilityCannotCreateLiveLink() {
        Fixture fixture = new Fixture();
        when(fixture.scopeService.canManageWorkspacePublicRoster(fixture.authentication))
                .thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> fixture.service.startLiveLink(
                        fixture.authentication, fixture.snapshot()));
    }

    private static final class Fixture {
        private final Authentication authentication = mock(Authentication.class);
        private final Workspace workspace = mock(Workspace.class);
        private final PlayerDataScopeService scopeService =
                mock(PlayerDataScopeService.class);
        private final WorkspaceRepository workspaceRepository =
                mock(WorkspaceRepository.class);
        private final WorkspacePublicPlayerDistributionRepository repository =
                mock(WorkspacePublicPlayerDistributionRepository.class);
        private final JsonMapper mapper = JsonMapper.builder().build();
        private final LivePlayerDistributionService service;

        private Fixture() {
            when(scopeService.canManageWorkspacePublicRoster(authentication))
                    .thenReturn(true);
            when(scopeService.getCurrentWorkspaceId(authentication)).thenReturn(24L);
            when(workspace.getId()).thenReturn(24L);
            when(workspaceRepository.findById(24L)).thenReturn(Optional.of(workspace));
            service = new LivePlayerDistributionService(
                    scopeService, workspaceRepository, repository, mapper);
        }

        private LivePlayerDistributionSnapshotRequest snapshot() {
            LivePlayerDistributionSnapshotRequest snapshot =
                    new LivePlayerDistributionSnapshotRequest();
            snapshot.setSeriesId(10L);
            snapshot.setTeamAId(20L);
            snapshot.setTeamBId(21L);
            snapshot.setCaptainAId(30L);
            snapshot.setCaptainBId(31L);
            snapshot.setSeriesName("CMR Unity Series");
            snapshot.setTeamAName("Shakti Sangha");
            snapshot.setTeamBName("Vijaya Dal");
            snapshot.setCaptainAName("Captain A");
            snapshot.setCaptainBName("Captain B");
            snapshot.setFirstPickSide("A");
            snapshot.setNextPickSide("B");
            snapshot.setTotalPlayerCount(8);

            LivePlayerDistributionPickResponse pick =
                    new LivePlayerDistributionPickResponse();
            pick.setPickNumber(1);
            pick.setSide("A");
            pick.setTeamId(20L);
            pick.setPlayerId(40L);
            pick.setPlayerName("Sample Batter");
            pick.setCategory("BATSMAN");
            pick.setJerseyNumber(7);
            snapshot.setPicks(List.of(pick));

            LivePlayerDistributionTeamPlayerRequest captainPlayer =
                    new LivePlayerDistributionTeamPlayerRequest();
            captainPlayer.setPlayerId(30L);
            captainPlayer.setPlayerName("Captain A");
            captainPlayer.setCategory("WICKET KEEPER");
            captainPlayer.setJerseyNumber(1);
            captainPlayer.setCaptain(true);

            LivePlayerDistributionTeamPlayerRequest pickedTeamPlayer =
                    new LivePlayerDistributionTeamPlayerRequest();
            pickedTeamPlayer.setPlayerId(40L);
            pickedTeamPlayer.setPlayerName("Sample Batter");
            pickedTeamPlayer.setCategory("BATSMAN");
            pickedTeamPlayer.setJerseyNumber(7);
            pickedTeamPlayer.setCaptain(false);
            snapshot.setTeamAPlayers(List.of(captainPlayer, pickedTeamPlayer));
            snapshot.setTeamBPlayers(List.of());

            LivePlayerDistributionRemainingPlayerRequest remaining =
                    new LivePlayerDistributionRemainingPlayerRequest();
            remaining.setPlayerId(41L);
            remaining.setPlayerName("Sample Unpicked");
            remaining.setCategory("BOWLER");
            remaining.setJerseyNumber(null);
            remaining.setTeamNames(List.of());
            snapshot.setRemainingPlayers(List.of(remaining));
            return snapshot;
        }

        private WorkspacePublicPlayerDistribution activeDistribution() {
            WorkspacePublicPlayerDistribution distribution =
                    new WorkspacePublicPlayerDistribution();
            distribution.setWorkspace(workspace);
            distribution.setAccessToken("active-live-token");
            distribution.setActive(true);
            distribution.setSnapshotJson("{}");
            return distribution;
        }
    }
}
