package com.cricklocal.repository;

import com.cricklocal.entity.SeriesPlayerDraftSelection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SeriesPlayerDraftSelectionRepository
        extends JpaRepository<SeriesPlayerDraftSelection, Long> {

    List<SeriesPlayerDraftSelection> findByDraft_IdOrderByIdAsc(Long draftId);

    Optional<SeriesPlayerDraftSelection>
    findTopByDraft_IdAndDraftedTrueOrderByPickNumberDesc(Long draftId);

    boolean existsByDraft_IdAndPlayer_Id(Long draftId, Long playerId);

    void deleteByDraft_Id(Long draftId);
}
