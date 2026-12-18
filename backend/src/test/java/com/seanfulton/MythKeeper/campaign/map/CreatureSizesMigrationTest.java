package com.seanfulton.MythKeeper.campaign.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.annotation.Transactional;

/** Runs V21 on tables as they were before it. They are temporary, so they hide the real ones and then vanish. */
@SpringBootTest
@Transactional
class CreatureSizesMigrationTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DataSource dataSource;

    @Test
    void oldTokens_keepTheirSquares_andGetTheMatchingName() {
        jdbc.execute("CREATE TEMP TABLE player_character (id BIGINT) ON COMMIT DROP");
        jdbc.execute("CREATE TEMP TABLE npc (id BIGINT) ON COMMIT DROP");
        jdbc.execute("CREATE TEMP TABLE map_token (id INTEGER, kind VARCHAR(10), size INTEGER NOT NULL DEFAULT 1, "
                + "CONSTRAINT ck_map_token_size CHECK (size BETWEEN 1 AND 6)) ON COMMIT DROP");
        jdbc.execute("INSERT INTO player_character VALUES (1)");
        jdbc.execute("INSERT INTO map_token SELECT s, CASE WHEN s = 1 THEN 'PC' ELSE 'ENEMY' END, s FROM generate_series(1, 6) s");

        Connection connection = DataSourceUtils.getConnection(dataSource); // this transaction's
        ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/migration/V21__creature_sizes.sql"));

        assertEquals("1 MEDIUM -, 2 LARGE LARGE, 3 HUGE HUGE, 4 GARGANTUAN GARGANTUAN, 5 GARGANTUAN GARGANTUAN, 6 GARGANTUAN GARGANTUAN",
                jdbc.queryForObject("SELECT string_agg(size || ' ' || creature_size || ' ' || COALESCE(normal_size, '-'), ', ' ORDER BY id) "
                        + "FROM map_token", String.class));
        assertEquals("MEDIUM", jdbc.queryForObject("SELECT creature_size FROM player_character", String.class));

        jdbc.execute("INSERT INTO map_token (id, kind, creature_size, size) VALUES (7, 'PC', 'TINY', 0.5)");
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbc.execute("INSERT INTO map_token (id, kind, creature_size, size) VALUES (8, 'PC', 'TINY', 1)"));
    }
}
