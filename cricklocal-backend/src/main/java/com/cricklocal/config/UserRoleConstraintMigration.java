package com.cricklocal.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Keeps legacy PostgreSQL role check constraints in sync with UserRole.
 *
 * Hibernate's ddl-auto=update does not reliably revise an existing CHECK
 * constraint when a new enum value is introduced. Run this migration before
 * PermissionDefaultsInitializer inserts the VIEWER defaults.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class UserRoleConstraintMigration implements CommandLineRunner {

    private static final String ALLOWED_ROLES =
            "'SUPER_ADMIN', 'ADMIN', 'VIEWER', 'PLAYER'";

    private final JdbcTemplate jdbcTemplate;

    public UserRoleConstraintMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        ensureRoleConstraint("users", "users_role_check");
        ensureRoleConstraint("role_permissions", "role_permissions_role_check");
    }

    private void ensureRoleConstraint(String tableName, String constraintName) {
        Boolean tableExists = jdbcTemplate.queryForObject(
                "SELECT to_regclass(?) IS NOT NULL",
                Boolean.class,
                tableName
        );

        if (!Boolean.TRUE.equals(tableExists)) {
            return;
        }

        String definition = jdbcTemplate.query(
                """
                SELECT pg_get_constraintdef(oid)
                FROM pg_constraint
                WHERE conrelid = to_regclass(?)
                  AND conname = ?
                """,
                resultSet -> resultSet.next() ? resultSet.getString(1) : null,
                tableName,
                constraintName
        );

        if (definition != null
                && definition.contains("'SUPER_ADMIN'")
                && definition.contains("'VIEWER'")) {
            return;
        }

        // Table and constraint names come only from the fixed calls above.
        // A single ALTER TABLE keeps dropping/recreating the constraint atomic.
        jdbcTemplate.execute("""
                ALTER TABLE %s
                DROP CONSTRAINT IF EXISTS %s,
                ADD CONSTRAINT %s CHECK (role IN (%s))
                """.formatted(
                tableName,
                constraintName,
                constraintName,
                ALLOWED_ROLES
        ));
    }
}
