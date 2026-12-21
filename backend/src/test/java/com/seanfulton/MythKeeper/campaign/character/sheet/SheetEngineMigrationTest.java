package com.seanfulton.MythKeeper.campaign.character.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;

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

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.repository.SheetTemplateRepository;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;

/** Runs V22 on characters as they were before it, in a schema that is rolled back with the test. */
@SpringBootTest
@Transactional
class SheetEngineMigrationTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DataSource dataSource;
    @Autowired private SheetTemplateRepository repository;
    @Autowired private SheetTemplateService service;

    @Test
    void oldCharacters_getTheBasicTemplate_andKeepEverything() {
        jdbc.execute("CREATE SCHEMA sheet_migration_test");
        jdbc.execute("SET LOCAL search_path TO sheet_migration_test");
        jdbc.execute("CREATE TABLE player_character (id BIGINT, name TEXT, race VARCHAR(100), class_name VARCHAR(100), "
                + "level INTEGER, description TEXT)");
        jdbc.execute("INSERT INTO player_character VALUES (1, 'Thorin', 'Dwarf', 'Fighter', 7, 'Line one' || chr(10) || 'two'), "
                + "(2, 'Pip', NULL, NULL, 1, NULL)");
        List<Map<String, Object>> before = jdbc.queryForList(
                "SELECT id, name, race, class_name, level, description FROM player_character ORDER BY id");

        ScriptUtils.executeSqlScript(DataSourceUtils.getConnection(dataSource), // this transaction's
                new ClassPathResource("db/migration/V22__sheet_engine.sql"));

        assertEquals(before, jdbc.queryForList(
                "SELECT id, name, race, class_name, level, description FROM player_character ORDER BY id"));
        assertEquals("1 basic {}, 2 basic {}", jdbc.queryForObject(
                "SELECT string_agg(c.id || ' ' || t.template_key || ' ' || c.sheet_values, ', ' ORDER BY c.id) "
                        + "FROM player_character c JOIN sheet_template t ON t.id = c.sheet_template_id", String.class));
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.execute("UPDATE player_character SET sheet_values = '[]'"));
    }

    @Test
    void basic_showsAnOldCharactersFields() {
        PlayerCharacter character = new PlayerCharacter();
        character.setSheetTemplate(service.basic());
        character.setRace("Dwarf");
        character.setClassName("Fighter");
        character.setLevel(7);
        character.setDescription("Grumpy");

        assertEquals(Map.of("race", "Dwarf", "class", "Fighter", "level", 7L, "description", "Grumpy"), service.values(character));
        assertEquals("Level 7 · Dwarf Fighter", service.summary(character));
        character.setRace(null);
        character.setClassName(null);
        assertEquals("Level 7", service.summary(character));
    }

    @Test
    void everyStoredTemplate_isValid() {
        for (SheetTemplate template : repository.findAll()) {
            SheetTemplateService.compile(template.getDefinition());
        }
    }
}
