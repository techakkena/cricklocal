package com.cricklocal.repository;

import com.cricklocal.entity.WorkspacePublicRosterAccess;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WorkspacePublicRosterAccessRepository
        extends JpaRepository<WorkspacePublicRosterAccess, Long> {

    Optional<WorkspacePublicRosterAccess> findByWorkspace_Id(Long workspaceId);

    Optional<WorkspacePublicRosterAccess> findByAccessTokenAndActiveTrue(
            String accessToken
    );
}
