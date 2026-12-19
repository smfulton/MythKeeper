package com.seanfulton.MythKeeper;

import org.springframework.boot.SpringApplication;

/**
 * Runs the app on the built-in test database: {@code ./mvnw spring-boot:test-run}, or run this class.
 * Its data and uploads stay in {@code backend/.testdb}; delete that folder to start over.
 */
public class TestMythKeeperApplication {

    public static void main(String[] args) {
        SpringApplication.from(MythKeeperApplication::main).run(
                "--spring.profiles.active=testdb",
                "--app.test-db.dir=.testdb/data",
                "--app.storage.dir=.testdb/uploads");
    }
}
