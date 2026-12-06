package com.cricklocal.service;

import com.cricklocal.repository.InningsRepository;
import org.springframework.stereotype.Service;

@Service
public class PublicScoreDisplayAuthorizationService {

    private final ScoreDisplayAccessService displayAccessService;
    private final InningsRepository inningsRepository;

    public PublicScoreDisplayAuthorizationService(
            ScoreDisplayAccessService displayAccessService,
            InningsRepository inningsRepository) {
        this.displayAccessService = displayAccessService;
        this.inningsRepository = inningsRepository;
    }

    public boolean canAccessMatch(Long matchId, String displayToken) {
        if (matchId == null || displayToken == null
                || displayToken.isBlank()) {
            return false;
        }

        try {
            var access = displayAccessService.validateAccess(displayToken);

            return matchId.equals(access.getMatch().getId());

        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public boolean canAccessInnings(Long inningsId, String displayToken) {
        if (inningsId == null || displayToken == null
                || displayToken.isBlank()) {
            return false;
        }

        try {
            var access = displayAccessService.validateAccess(displayToken);
            Long authorizedMatchId = access.getMatch().getId();

            return inningsRepository.existsByIdAndMatch_Id(
                    inningsId,
                    authorizedMatchId
            );

        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}