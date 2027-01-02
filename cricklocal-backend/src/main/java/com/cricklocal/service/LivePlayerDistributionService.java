package com.cricklocal.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.cricklocal.dto.LivePlayerDistributionAccessResponse;
import com.cricklocal.dto.LivePlayerDistributionSnapshotRequest;
import com.cricklocal.dto.PublicLivePlayerDistributionResponse;
import com.cricklocal.entity.Workspace;
import com.cricklocal.entity.WorkspacePublicPlayerDistribution;
import com.cricklocal.repository.WorkspacePublicPlayerDistributionRepository;
import com.cricklocal.repository.WorkspaceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.HexFormat;

@Service
public class LivePlayerDistributionService {

    private static final int TOKEN_BYTES = 32;

    private final PlayerDataScopeService playerDataScopeService;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspacePublicPlayerDistributionRepository distributionRepository;
    private final ObjectMapper objectMapper;
    private final SecureRandom secureRandom = new SecureRandom();

    public LivePlayerDistributionService(
            PlayerDataScopeService playerDataScopeService,
            WorkspaceRepository workspaceRepository,
            WorkspacePublicPlayerDistributionRepository distributionRepository,
            ObjectMapper objectMapper) {
        this.playerDataScopeService = playerDataScopeService;
        this.workspaceRepository = workspaceRepository;
        this.distributionRepository = distributionRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public LivePlayerDistributionAccessResponse getCurrentAccess(
            Authentication authentication) {
        Workspace workspace = getCurrentWorkspace(authentication);
        return distributionRepository.findByWorkspace_Id(workspace.getId())
                .map(this::toAccessResponse)
                .orElseGet(() ->
                        new LivePlayerDistributionAccessResponse(false, null, null, null));
    }

    @Transactional
    public LivePlayerDistributionAccessResponse startLiveLink(
            Authentication authentication,
            LivePlayerDistributionSnapshotRequest snapshot) {
        Workspace workspace = getCurrentWorkspace(authentication);
        WorkspacePublicPlayerDistribution distribution =
                distributionRepository.findByWorkspace_Id(workspace.getId())
                        .orElseGet(WorkspacePublicPlayerDistribution::new);

        distribution.setWorkspace(workspace);
        distribution.setAccessToken(generateToken());
        distribution.setActive(true);
        distribution.setRevokedAt(null);
        distribution.setSnapshotJson(serialize(snapshot));

        return toAccessResponse(distributionRepository.save(distribution));
    }

    @Transactional
    public LivePlayerDistributionAccessResponse updateLiveSnapshot(
            Authentication authentication,
            String token,
            LivePlayerDistributionSnapshotRequest snapshot) {
        Workspace workspace = getCurrentWorkspace(authentication);
        WorkspacePublicPlayerDistribution distribution =
                distributionRepository
                        .findByWorkspace_IdAndActiveTrue(workspace.getId())
                        .filter(item -> item.getAccessToken().equals(token))
                        .orElseThrow(this::liveLinkNotFound);

        distribution.setSnapshotJson(serialize(snapshot));
        return toAccessResponse(distributionRepository.save(distribution));
    }

    @Transactional
    public void revokeLiveLink(Authentication authentication) {
        Workspace workspace = getCurrentWorkspace(authentication);
        distributionRepository.findByWorkspace_IdAndActiveTrue(workspace.getId())
                .ifPresent(distribution -> {
                    distribution.setActive(false);
                    distribution.setRevokedAt(java.time.Instant.now());
                    distributionRepository.save(distribution);
                });
    }

    @Transactional(readOnly = true)
    public PublicLivePlayerDistributionResponse getPublicSnapshot(String token) {
        WorkspacePublicPlayerDistribution distribution =
                distributionRepository.findByAccessTokenAndActiveTrue(token)
                        .orElseThrow(this::liveLinkNotFound);

        LivePlayerDistributionSnapshotRequest snapshot =
                deserialize(distribution.getSnapshotJson());
        return new PublicLivePlayerDistributionResponse(
                snapshot,
                distribution.getUpdatedAt());
    }

    private Workspace getCurrentWorkspace(Authentication authentication) {
        if (!playerDataScopeService.canManageWorkspacePublicRoster(authentication)) {
            throw new AccessDeniedException(
                    "Only permanent workspace Admins can manage a live player distribution link");
        }

        Long workspaceId =
                playerDataScopeService.getCurrentWorkspaceId(authentication);

        return workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Current workspace was not found"));
    }

    private LivePlayerDistributionAccessResponse toAccessResponse(
            WorkspacePublicPlayerDistribution distribution) {
        LivePlayerDistributionSnapshotRequest snapshot =
                distribution.isActive()
                        ? deserialize(distribution.getSnapshotJson())
                        : null;
        return new LivePlayerDistributionAccessResponse(
                distribution.isActive(),
                distribution.isActive() ? distribution.getAccessToken() : null,
                distribution.getUpdatedAt(),
                snapshot);
    }

    private String serialize(LivePlayerDistributionSnapshotRequest snapshot) {
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException(
                    "Live player distribution data could not be saved");
        }
    }

    private LivePlayerDistributionSnapshotRequest deserialize(String snapshotJson) {
        if (snapshotJson == null || snapshotJson.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(
                    snapshotJson,
                    LivePlayerDistributionSnapshotRequest.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Live player distribution data could not be read");
        }
    }

    private ResponseStatusException liveLinkNotFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Live player distribution link not found or revoked");
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
