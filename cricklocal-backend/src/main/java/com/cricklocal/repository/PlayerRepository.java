package com.cricklocal.repository;

import com.cricklocal.entity.Player;
import com.cricklocal.entity.User;
import com.cricklocal.enums.PlayerScope;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlayerRepository extends JpaRepository<Player, Long> {

    boolean existsByDisplayName(String displayName);

    Optional<Player> findByUser(User user);

    List<Player> findByScope(PlayerScope scope);

    List<Player> findByCreatedBy_Id(Long userId);

    List<Player> findByCreatedBy_Workspace_Id(Long workspaceId);

    boolean existsByIdAndCreatedBy_Workspace_Id(Long id, Long workspaceId);

    boolean existsByIdAndUser_Workspace_Id(Long id, Long workspaceId);
}