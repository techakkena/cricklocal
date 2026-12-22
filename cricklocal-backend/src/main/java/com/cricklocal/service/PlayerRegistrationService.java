package com.cricklocal.service;

import com.cricklocal.dto.PlayerRegistrationUpdateRequest;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.PlayerRegistrationInvitation;
import com.cricklocal.entity.User;
import com.cricklocal.enums.PlayerRegistrationInvitationStatus;
import com.cricklocal.enums.PlayerRegistrationStatus;
import com.cricklocal.repository.PlayerRepository;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.time.Instant;

@Service
public class PlayerRegistrationService {

    private final PlayerRepository playerRepository;
    private final PlayerRegistrationInvitationService invitationService;
    private final WorkspaceService workspaceService;

    @Autowired
    public PlayerRegistrationService(
            PlayerRepository playerRepository,
            PlayerRegistrationInvitationService invitationService,
            WorkspaceService workspaceService
    ) {
        this.playerRepository = playerRepository;
        this.invitationService = invitationService;
        this.workspaceService = workspaceService;
    }

    // Retained for unit tests focused on token-to-player linking.
    public PlayerRegistrationService(
            PlayerRepository playerRepository,
            PlayerRegistrationInvitationService invitationService
    ) {
        this.playerRepository = playerRepository;
        this.invitationService = invitationService;
        this.workspaceService = null;
    }

    private void linkInvitedUserToClubWorkspace(
            User user,
            Player player,
            PlayerRegistrationInvitation invitation) {
        if (workspaceService == null) {
            return;
        }
        // The player record's persisted workspace is authoritative. Do not
        // infer it from a creator who may have joined a different workspace
        // since the player record was created.
        com.cricklocal.entity.Workspace targetWorkspace = player.getWorkspace();
        if (targetWorkspace == null && invitation.getInvitedBy() != null) {
            targetWorkspace = invitation.getInvitedBy().getWorkspace();
        }
        if (targetWorkspace == null && player.getCreatedBy() != null) {
            targetWorkspace = player.getCreatedBy().getWorkspace();
        }
        if (targetWorkspace == null) {
            targetWorkspace = workspaceService.getOrCreateLegacyWorkspace();
        }
        workspaceService.linkUserToWorkspace(user, targetWorkspace);
    }

    @Transactional
    public Player completeRegistration(
            String invitationToken,
            User user
    ) {
        if (user == null) {
            throw new IllegalArgumentException("User is required");
        }

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new IllegalStateException("User is inactive");
        }

        PlayerRegistrationInvitation invitation =
                invitationService.validateToken(invitationToken);

        Player player = invitation.getPlayer();

        if (player == null) {
            throw new IllegalStateException(
                    "Invitation is not associated with a player"
            );
        }

        if (player.getRegistrationStatus()
                == PlayerRegistrationStatus.REGISTERED) {

            throw new IllegalStateException(
                    "Player is already registered"
            );
        }

        if (player.getUser() != null
                && !player.getUser().getId().equals(user.getId())) {

            throw new IllegalStateException(
                    "Player is already associated with another user"
            );
        }

        Player existingPlayerForUser =
                playerRepository.findByUser(user)
                        .orElse(null);

        if (existingPlayerForUser != null
                && !existingPlayerForUser.getId().equals(player.getId())) {

            throw new IllegalStateException(
                    "User is already associated with another player"
            );
        }

        linkInvitedUserToClubWorkspace(user, player, invitation);
        player.setUser(user);
        player.setRegistrationStatus(
                PlayerRegistrationStatus.REGISTERED
        );

        Player savedPlayer = playerRepository.save(player);

        invitation.setStatus(
                PlayerRegistrationInvitationStatus.USED
        );
        invitation.setCompletedAt(Instant.now());

        return savedPlayer;
    }

    @Transactional
    public Player confirmAndCompleteRegistration(
                String invitationToken,
                User user,
                PlayerRegistrationUpdateRequest request
        ) {
        if (user == null) {
                throw new IllegalArgumentException("User is required");
        }

        if (!Boolean.TRUE.equals(user.getActive())) {
                throw new IllegalStateException("User is inactive");
        }

        if (request == null) {
                throw new IllegalArgumentException("Registration details are required");
        }

        PlayerRegistrationInvitation invitation =
                invitationService.validateToken(invitationToken);

        Player player = invitation.getPlayer();

        if (player == null) {
                throw new IllegalStateException(
                        "Invitation is not associated with a player"
                );
        }

        if (player.getRegistrationStatus()
                == PlayerRegistrationStatus.REGISTERED) {

                throw new IllegalStateException(
                        "Player is already registered"
                );
        }

        if (player.getUser() != null
                && !player.getUser().getId().equals(user.getId())) {

                throw new IllegalStateException(
                        "Player is already associated with another user"
                );
        }

        Player existingPlayerForUser =
                playerRepository.findByUser(user)
                        .orElse(null);

        if (existingPlayerForUser != null
                && !existingPlayerForUser.getId().equals(player.getId())) {

                throw new IllegalStateException(
                        "User is already associated with another player"
                );
        }

        player.setFirstName(request.getFirstName());
        player.setLastName(request.getLastName());
        player.setDisplayName(request.getDisplayName());
        player.setPhone(request.getPhone());
        player.setBattingStyle(request.getBattingStyle());
        player.setBowlingStyle(request.getBowlingStyle());
        player.setRole(request.getRole());

        linkInvitedUserToClubWorkspace(user, player, invitation);
        player.setUser(user);
        player.setRegistrationStatus(
                PlayerRegistrationStatus.REGISTERED
        );

        Player savedPlayer = playerRepository.save(player);

        invitation.setStatus(
                PlayerRegistrationInvitationStatus.USED
        );
        invitation.setCompletedAt(Instant.now());

        return savedPlayer;
    }
}