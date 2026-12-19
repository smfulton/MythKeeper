package com.seanfulton.MythKeeper.campaign.map;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.annotation.Transactional;

/** Runs V26 on tokens as they were before it, in a schema that is rolled back with the test. */
@SpringBootTest
@Transactional
class TokenLinkMigrationTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DataSource dataSource;

    @Test
    void whatOnlyATokenHeld_goesToTheSheet_andNothingIsOverwritten() {
        jdbc.execute("CREATE SCHEMA token_link_test");
        jdbc.execute("SET LOCAL search_path TO token_link_test");
        jdbc.execute("CREATE TABLE sheet_template (id INT, template_key TEXT, version INT, updated_at TIMESTAMP, definition JSONB)");
        jdbc.execute("INSERT INTO sheet_template VALUES (1, 'basic', 1, now(), '{\"roles\": {}}'), "
                + "(2, 'fifth-edition', 3, now(), '{\"roles\": {\"hp\": \"hp\"}}')");
        jdbc.execute("CREATE TABLE player_character (id INT, sheet_template_id INT, sheet_values JSONB)");
        jdbc.execute("CREATE TABLE map_token (id INT, player_character_id INT, hp INT, max_hp INT, conditions TEXT, updated_at TIMESTAMP)");
        jdbc.execute("INSERT INTO player_character VALUES (1, 2, '{}'), "
                + "(2, 2, '{\"hp\": {\"max\": 9}, \"conditions\": [{\"name\": \"prone\"}]}'), (3, 1, '{}'), (4, 2, '{\"str\": 8}')");
        jdbc.execute("INSERT INTO map_token VALUES "
                + "(1, 1, -3, 20, 'Poisoned (3)' || chr(10) || 'Prone', now()), (2, 1, 9, 20, 'Old', now() - INTERVAL '1 day'), "
                + "(3, 2, 5, 5, 'Prone (2)' || chr(10) || 'Bless', now()), (4, 3, 5, 5, 'Prone', now()), "
                + "(5, 4, NULL, NULL, NULL, now()), (6, NULL, 4, 4, 'Stunned', now())");
        String tokens = "SELECT string_agg(t::TEXT, ';' ORDER BY id) FROM map_token t";
        String before = jdbc.queryForObject(tokens, String.class);

        ScriptUtils.executeSqlScript(DataSourceUtils.getConnection(dataSource), // this transaction's
                new ClassPathResource("db/migration/V26__token_link.sql"));

        assertEquals(List.of(
                "{\"hp\": {\"max\": 20, \"current\": 0}, \"conditions\": [{\"name\": \"Poisoned\", \"rounds\": 3}, {\"name\": \"Prone\"}]}",
                "{\"hp\": {\"max\": 9}, \"conditions\": [{\"name\": \"prone\"}, {\"name\": \"Bless\"}]}",
                "{}",
                "{\"str\": 8}"),
                jdbc.queryForList("SELECT sheet_values::TEXT FROM player_character ORDER BY id", String.class));
        assertEquals(before, jdbc.queryForObject(tokens, String.class));
        assertEquals("1 4", jdbc.queryForObject("SELECT string_agg(version::TEXT, ' ' ORDER BY id) FROM sheet_template", String.class));
    }
}
