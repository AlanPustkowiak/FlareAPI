package com.stowa.FlareAPI;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Starts the whole application against a throwaway PostgreSQL in Docker:
 * Flyway runs the migrations and Hibernate validates the entities against them.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class FlareApiApplicationTests {

	@Test
	void contextLoads() {
	}

}
