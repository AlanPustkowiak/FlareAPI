package com.stowa.FlareAPI;

import org.junit.jupiter.api.Test;

/**
 * Starts the whole application against a throwaway PostgreSQL in Docker: Flyway runs the migrations
 * and Hibernate validates the entities against them.
 */
@ApiTest
class FlareApiApplicationTests {

    @Test
    void contextLoads() {}
}
