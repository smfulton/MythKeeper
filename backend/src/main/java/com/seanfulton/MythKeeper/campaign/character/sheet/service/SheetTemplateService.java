package com.seanfulton.MythKeeper.campaign.character.sheet.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.CompiledTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.InvalidTemplateException;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.ProfileField;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Field;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetRoles;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetValues;
import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.repository.SheetTemplateRepository;

import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Reads templates, and characters through them. */
@Service
@RequiredArgsConstructor
public class SheetTemplateService {

    /** Strict, so that a misspelled property is an error instead of a field that quietly does nothing. */
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private static final TypeReference<LinkedHashMap<String, Object>> VALUES = new TypeReference<>() {};

    private record Compiled(int version, CompiledTemplate template) {}

    private final SheetTemplateRepository repository;

    /** By public id. A version's definition never changes, so it is read and checked once. */
    private final Map<String, Compiled> compiled = new ConcurrentHashMap<>();

    /** The template of a new character. */
    public SheetTemplate basic() {
        return repository.findByTemplateKey(SheetTemplate.BASIC)
                .orElseThrow(() -> new IllegalStateException("The Basic sheet template is missing"));
    }

    /** The ones a character can have. */
    public List<SheetTemplate> choices() {
        return repository.findAllByOrderByIdAsc();
    }

    public SheetTemplate get(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Sheet template not found"));
    }

    /**
     * Gives the character another template. What was filled in is put away under the old one and
     * comes back when the character returns to it; nothing is carried over by name, because the same
     * name may mean something else in another game. The profile isn't part of it.
     */
    static void change(PlayerCharacter character, SheetTemplate template) {
        Map<String, Object> others = MAPPER.readValue(character.getOtherSheetValues(), VALUES);
        others.put(character.getSheetTemplate().getTemplateKey(), storedValues(character));
        Object earlier = others.remove(template.getTemplateKey());

        character.setSheetTemplate(template);
        character.setSheetValues(earlier == null ? "{}" : MAPPER.writeValueAsString(earlier));
        character.setOtherSheetValues(toJson(others));
    }

    /** Reads and checks a definition. Throws InvalidTemplateException with what to fix. */
    public static CompiledTemplate compile(String json) {
        SheetDefinition definition;
        try {
            definition = MAPPER.readValue(json, SheetDefinition.class);
        } catch (JacksonException ex) {
            throw new InvalidTemplateException("The template can't be read: " + ex.getOriginalMessage());
        }
        if (definition == null) {
            throw new InvalidTemplateException("The template is empty");
        }
        return new CompiledTemplate(definition);
    }

    public CompiledTemplate compiled(SheetTemplate template) {
        return compiled.compute(template.getPublicId(), (id, known) -> {
            if (known != null && known.version() == template.getVersion()) {
                return known;
            }
            try {
                return new Compiled(template.getVersion(), compile(template.getDefinition()));
            } catch (InvalidTemplateException ex) {
                // Stored templates were checked before: this is our mistake, not the caller's.
                throw new IllegalStateException("Sheet template " + template.getTemplateKey() + ": " + ex.getMessage(), ex);
            }
        }).template();
    }

    /** The character's values that fit its template, with the profile's from its own columns. */
    public Map<String, Object> values(PlayerCharacter character) {
        CompiledTemplate template = compiled(character.getSheetTemplate());
        Map<String, Object> values = SheetValues.read(template, storedValues(character));
        template.fields().forEach((key, field) -> {
            if (field.profile() == null) {
                return;
            }
            Object value = profileValue(character, field.profile());
            if (value == null) {
                values.remove(key);
            } else {
                values.put(key, value);
            }
        });
        return values;
    }

    /** Throws ConflictException when the page still has another template, or an older version of it. */
    static void requireCurrent(SheetTemplate template, String shownId, Integer shownVersion) {
        if (!template.getPublicId().equals(shownId) || !template.getVersion().equals(shownVersion)) {
            throw new ConflictException("This sheet's template has changed. Load the page again.");
        }
    }

    /** The dice the character rolls for initiative, or null when its sheet doesn't say. */
    public String initiative(PlayerCharacter character) {
        return compiled(character.getSheetTemplate()).initiative(values(character));
    }

    /** The character in one line, as its template words it; may be null. */
    public String summary(PlayerCharacter character) {
        return compiled(character.getSheetTemplate()).summary(values(character));
    }

    /** The character's hit points, conditions and so on, as its template names them. */
    public SheetRoles roles(PlayerCharacter character) {
        return new SheetRoles(compiled(character.getSheetTemplate()), values(character));
    }

    /** Everything stored, also for fields the template doesn't have any more. */
    public static Map<String, Object> storedValues(PlayerCharacter character) {
        return MAPPER.readValue(character.getSheetValues(), VALUES);
    }

    public static String toJson(Map<String, Object> values) {
        return MAPPER.writeValueAsString(values);
    }

    static Object profileValue(PlayerCharacter character, ProfileField field) {
        return switch (field) {
            case RACE -> character.getRace();
            case CLASS -> character.getClassName();
            // A long, as the sheet's checked numbers are: what a page last showed must compare equal to it.
            case LEVEL -> (long) character.getLevel();
            case DESCRIPTION -> character.getDescription();
        };
    }

    /** The value has been checked against the field. */
    static void setProfileValue(PlayerCharacter character, Field field, Object value) {
        switch (field.profile()) {
            case RACE -> character.setRace((String) value);
            case CLASS -> character.setClassName((String) value);
            case LEVEL -> character.setLevel(((Number) value).intValue());
            case DESCRIPTION -> character.setDescription((String) value);
        }
    }
}
