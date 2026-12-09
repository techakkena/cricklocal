package com.cricklocal.repository;

import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesPublicAccess;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SeriesPublicAccessRepository
        extends JpaRepository<SeriesPublicAccess, Long> {

    Optional<SeriesPublicAccess> findFirstBySeriesAndActiveTrue(
            Series series
    );

    Optional<SeriesPublicAccess> findByAccessTokenAndActiveTrue(
            String accessToken
    );
}