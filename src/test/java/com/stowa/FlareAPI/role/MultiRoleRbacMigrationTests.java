package com.stowa.FlareAPI.role;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
class MultiRoleRbacMigrationTests {

    @Container static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @Test
    void migratesSingleRolesToManyToManyAndClearsOldSessions() {
        var dataSource =
                new DriverManagerDataSource(
                        postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var flyway = Flyway.configure().dataSource(dataSource);
        flyway.target("4").load().migrate();
        var jdbc = JdbcClient.create(dataSource);
        jdbc.sql("INSERT INTO departments (name) VALUES ('IT')").update();
        jdbc.sql(
                        """
                        INSERT INTO employees (first_name, last_name, email, job_title, department_id) VALUES
                            ('Anna', 'Nowak', 'hr@firma.pl', 'HR', 1),
                            ('Piotr', 'Zieliński', 'manager@firma.pl', 'Manager', 1),
                            ('Jan', 'Kowalski', 'emp@firma.pl', 'Dev', 1)
                        """)
                .update();
        jdbc.sql(
                        """
                        INSERT INTO user_accounts (email, password_hash, role)
                        VALUES ('admin@firma.pl', 'hash', 'ADMIN')
                        """)
                .update();
        jdbc.sql(
                        """
                        INSERT INTO user_accounts (employee_id, password_hash, role)
                        SELECT id, 'hash', CASE email
                            WHEN 'hr@firma.pl' THEN 'HR'
                            WHEN 'manager@firma.pl' THEN 'MANAGER'
                            ELSE 'EMPLOYEE'
                        END
                        FROM employees
                        """)
                .update();
        jdbc.sql(
                        """
                        INSERT INTO spring_session
                            (primary_id, session_id, creation_time, last_access_time, max_inactive_interval, expiry_time, principal_name)
                        VALUES
                            ('00000000-0000-0000-0000-000000000001', 'session-1', 1, 1, 1800, 9999999999, '1')
                        """)
                .update();

        flyway.target("latest").load().migrate();

        var migratedRoles =
                jdbc.sql(
                                """
                                SELECT coalesce(ua.email, e.email) || '|' || r.name
                                FROM user_account_roles uar
                                JOIN user_accounts ua ON ua.id = uar.user_account_id
                                LEFT JOIN employees e ON e.id = ua.employee_id
                                JOIN roles r ON r.id = uar.role_id
                                ORDER BY coalesce(ua.email, e.email)
                                """)
                        .query(String.class)
                        .list();
        assertThat(migratedRoles)
                .containsExactly(
                        "admin@firma.pl|Administrator",
                        "emp@firma.pl|Pracownik",
                        "hr@firma.pl|HR",
                        "manager@firma.pl|Menedżer");

        var remainingSessions =
                jdbc.sql("SELECT count(*) FROM spring_session").query(Long.class).single();
        assertThat(remainingSessions).isZero();
    }
}
