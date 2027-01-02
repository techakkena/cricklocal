package com.cricklocal.dto;

import java.time.Instant;

public class LivePlayerDistributionAccessResponse {

    private final boolean active;
    private final String accessToken;
    private final Instant updatedAt;
    private final LivePlayerDistributionSnapshotRequest snapshot;

    public LivePlayerDistributionAccessResponse(
            boolean active,
            String accessToken,
            Instant updatedAt,
            LivePlayerDistributionSnapshotRequest snapshot) {
        this.active = active;
        this.accessToken = accessToken;
        this.updatedAt = updatedAt;
        this.snapshot = snapshot;
    }

    public boolean isActive() { return active; }
    public String getAccessToken() { return accessToken; }
    public Instant getUpdatedAt() { return updatedAt; }
    public LivePlayerDistributionSnapshotRequest getSnapshot() {
        return snapshot;
    }
}
