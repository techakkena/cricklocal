package com.cricklocal.config;

import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Holds the authenticated CricketLocal user ID for the duration of one
 * servlet request. The ID is resolved before controller transactions begin,
 * so JPA auditing never needs to query the database while Hibernate is
 * flushing an entity.
 */
@Component
public class CurrentAuditorContext {

    private final ThreadLocal<Long> currentUserId = new ThreadLocal<>();

    public void setCurrentUserId(Long userId) {
        if (userId == null) {
            currentUserId.remove();
        } else {
            currentUserId.set(userId);
        }
    }

    public Optional<Long> getCurrentUserId() {
        return Optional.ofNullable(currentUserId.get());
    }

    public void clear() {
        currentUserId.remove();
    }
}
