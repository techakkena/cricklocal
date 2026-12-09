package com.cricklocal.service;

import com.cricklocal.dto.SeriesPublicAccessResponse;
import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesPublicAccess;
import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.repository.SeriesPublicAccessRepository;
import com.cricklocal.repository.SeriesRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;

@Service
public class SeriesPublicAccessService {

    private static final int TOKEN_BYTES = 32;

    private final SeriesPublicAccessRepository accessRepository;
    private final SeriesRepository seriesRepository;

    private final SecureRandom secureRandom = new SecureRandom();

    public SeriesPublicAccessService(
            SeriesPublicAccessRepository accessRepository,
            SeriesRepository seriesRepository) {
        this.accessRepository = accessRepository;
        this.seriesRepository = seriesRepository;
    }

    @Transactional
    public SeriesPublicAccessResponse generateAccess(Long seriesId) {

        Series series = seriesRepository.findByIdForUpdate(seriesId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Series not found"));

        SeriesPublicAccess existing = accessRepository
                .findFirstBySeriesAndActiveTrue(series)
                .orElse(null);

        if (existing != null) {
            return toResponse(existing);
        }

        SeriesPublicAccess access = new SeriesPublicAccess();
        access.setSeries(series);
        access.setAccessToken(generateToken());
        access.setActive(true);

        return toResponse(accessRepository.save(access));
    }

    @Transactional(readOnly = true)
    public SeriesPublicAccessResponse getActiveAccess(Long seriesId) {

        Series series = seriesRepository.findById(seriesId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Series not found"));

        return accessRepository.findFirstBySeriesAndActiveTrue(series)
                .map(this::toResponse)
                .orElseGet(() ->
                        new SeriesPublicAccessResponse(
                                seriesId, false, null, null));
    }

    @Transactional
    public void revokeAccess(Long seriesId) {

        Series series = seriesRepository.findByIdForUpdate(seriesId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Series not found"));

        accessRepository.findFirstBySeriesAndActiveTrue(series)
                .ifPresent(access -> {
                    access.setActive(false);
                    access.setRevokedAt(Instant.now());
                    accessRepository.save(access);
                });
    }

    @Transactional(readOnly = true)
    public Series validateAccess(String token) {

        if (token == null || token.isBlank()) {
            throw new ResourceNotFoundException(
                    "Public series link not found");
        }

        SeriesPublicAccess access = accessRepository
                .findByAccessTokenAndActiveTrue(token)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Public series link not found or revoked"));

        return access.getSeries();
    }

    private SeriesPublicAccessResponse toResponse(
            SeriesPublicAccess access) {

        return new SeriesPublicAccessResponse(
                access.getSeries().getId(),
                access.isActive(),
                access.getAccessToken(),
                access.getCreatedAt()
        );
    }

    private String generateToken() {

        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);

        StringBuilder token = new StringBuilder(TOKEN_BYTES * 2);

        for (byte value : bytes) {
            token.append(String.format("%02x", value & 0xff));
        }

        return token.toString();
    }
}