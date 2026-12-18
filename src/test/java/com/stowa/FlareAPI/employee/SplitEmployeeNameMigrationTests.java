package com.stowa.FlareAPI.employee;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
class SplitEmployeeNameMigrationTests {

    @Container static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @Test
    void splitsExistingNamesAtTheLastSpace() {
        var dataSource =
                new DriverManagerDataSource(
                        postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var flyway = Flyway.configure().dataSource(dataSource);
        flyway.target("1").load().migrate();
        var jdbc = JdbcClient.create(dataSource);
        jdbc.sql("INSERT INTO departments (name) VALUES ('IT')").update();
        jdbc.sql(
                        """
                        INSERT INTO employees (name, email, job_title, department_id) VALUES
                            ('Jan Kowalski', 'a@firma.pl', 'Tester', 1),
                            ('Anna Maria  Nowak-Wójcik', 'b@firma.pl', 'Tester', 1),
                            ('  Piotr Zieliński ', 'c@firma.pl', 'Tester', 1),
                            ('Cher', 'd@firma.pl', 'Tester', 1)
                        """)
                .update();

        flyway.target("latest").load().migrate();

        var names =
                jdbc.sql("SELECT first_name || '|' || last_name FROM employees ORDER BY email")
                        .query(String.class)
                        .list();
        assertThat(names)
                .containsExactly(
                        "Jan|Kowalski", "Anna Maria|Nowak-Wójcik", "Piotr|Zieliński", "|Cher");
    }
}
