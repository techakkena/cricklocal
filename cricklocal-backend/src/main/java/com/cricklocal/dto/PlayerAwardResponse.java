package com.cricklocal.dto;

import com.cricklocal.entity.Player;
import com.cricklocal.entity.User;

import java.time.Instant;

public record PlayerAwardResponse(
        Long playerId,
        String playerName,
        String photoUrl,
        String reason,
        String finalizedByName,
        Instant finalizedAt
) {
    public static PlayerAwardResponse from(
            Player player,
            String reason,
            User finalizedBy,
            Instant finalizedAt) {
        if (player == null) {
            return null;
        }

        return new PlayerAwardResponse(
                player.getId(),
                player.getDisplayName(),
                "/api/public/players/" + player.getId() + "/photo",
                reason,
                finalizedBy == null ? null : finalizedBy.getDisplayName(),
                finalizedAt
        );
    }
}
