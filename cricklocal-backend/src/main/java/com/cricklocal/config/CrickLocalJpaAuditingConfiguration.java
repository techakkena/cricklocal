package com.cricklocal.config;

import com.cricklocal.entity.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Configuration
@EnableJpaAuditing(auditorAwareRef = "crickLocalAuditorAware")
public class CrickLocalJpaAuditingConfiguration {

    @PersistenceContext
    private EntityManager entityManager;

    @Bean
    AuditorAware<User> crickLocalAuditorAware(
            CurrentAuditorContext currentAuditorContext) {
        return () -> currentAuditorContext.getCurrentUserId()
                .map(userId -> entityManager.getReference(User.class, userId));
    }
}
