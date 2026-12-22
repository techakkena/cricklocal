package com.cricklocal.repository;

import com.cricklocal.entity.Team;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamRepository extends JpaRepository<Team, Long> {

    boolean existsByName(String name);

    boolean existsByShortName(String shortName);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByShortNameIgnoreCase(String shortName);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    boolean existsByShortNameIgnoreCaseAndIdNot(String shortName, Long id);

    java.util.List<Team> findByCreatedBy_Id(Long userId);

    java.util.List<Team> findByWorkspace_Id(Long workspaceId);

    java.util.List<Team> findByWorkspace_IdOrWorkspaceIsNull(Long workspaceId);

    boolean existsByIdAndWorkspace_Id(Long id, Long workspaceId);

    boolean existsByIdAndWorkspaceIsNull(Long id);

    boolean existsByIdAndCreatedBy_Workspace_Id(Long id, Long workspaceId);
}