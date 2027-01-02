package com.cricklocal.repository;

import com.cricklocal.entity.WorkspacePublicPlayerDistribution;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WorkspacePublicPlayerDistributionRepository
        extends JpaRepository<WorkspacePublicPlayerDistribution, Long> {

    Optional<WorkspacePublicPlayerDistribution> findByWorkspace_Id(Long workspaceId);

    Optional<WorkspacePublicPlayerDistribution> findByWorkspace_IdAndActiveTrue(
            Long workspaceId);

    Optional<WorkspacePublicPlayerDistribution> findByAccessTokenAndActiveTrue(
            String accessToken);
}
