package com.cricklocal.service;

import com.cricklocal.repository.InningsRepository;
import com.cricklocal.repository.SeriesPublicAccessRepository;
import org.springframework.stereotype.Service;

@Service
public class PublicScoreDisplayAuthorizationService {

    private final ScoreDisplayAccessService displayAccessService;
    private final SeriesPublicAccessRepository seriesPublicAccessRepository;
    private final InningsRepository inningsRepository;

    public PublicScoreDisplayAuthorizationService(
            ScoreDisplayAccessService displayAccessService,
            SeriesPublicAccessRepository seriesPublicAccessRepository,
            InningsRepository inningsRepository) {

        this.displayAccessService = displayAccessService;
        this.seriesPublicAccessRepository = seriesPublicAccessRepository;
        this.inningsRepository = inningsRepository;
    }

    public boolean canAccessMatch(Long matchId, String displayToken) {

        if (matchId == null || displayToken == null
                || displayToken.isBlank()) {
            return false;
        }

        // First support the existing individual match display token.
        try {
            var access = displayAccessService.validateAccess(displayToken);

            if (matchId.equals(access.getMatch().getId())) {
                return true;
            }

        } catch (IllegalArgumentException ignored) {
            // It may be a public series token instead.
        }

        // Also support an active public series token,
        // but only for matches belonging to that series.
        return seriesPublicAccessRepository.countActiveAccessForMatch(
                matchId,
                displayToken
        ) > 0;
    }

    public boolean canAccessInnings(Long inningsId, String displayToken) {

        if (inningsId == null || displayToken == null
                || displayToken.isBlank()) {
            return false;
        }

        // Resolve the innings' match and reuse match authorization.
        // This supports both individual match tokens and public series tokens.
        Long matchId = inningsRepository.findMatchIdById(inningsId)
                .orElse(null);

        return matchId != null && canAccessMatch(matchId, displayToken);
    }
}