package com.cricklocal.repository;

import com.cricklocal.entity.SeriesPlayerDraftSelection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SeriesPlayerDraftSelectionRepository
        extends JpaRepository<SeriesPlayerDraftSelection, Long> {

    List<SeriesPlayerDraftSelection> findByDraft_IdOrderByIdAsc(Long draftId);

    Optional<SeriesPlayerDraftSelection>
    findTopByDraft_IdAndDraftedTrueOrderByPickNumberDesc(Long draftId);

    boolean existsByDraft_IdAndPlayer_Id(Long draftId, Long playerId);

    @Query("select case when count(s) > 0 then true else false end "
            + "from SeriesPlayerDraftSelection s "
            + "where s.player.id = :playerId "
            + "and s.draft.finalized = false "
            + "and s.draft.series.id <> :seriesId")
    boolean existsByPlayerReservedInAnotherOpenDraft(
            @Param("playerId") Long playerId,
            @Param("seriesId") Long seriesId);

    void deleteByDraft_Id(Long draftId);
}
