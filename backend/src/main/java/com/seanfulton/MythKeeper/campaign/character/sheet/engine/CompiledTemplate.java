package com.seanfulton.MythKeeper.campaign.character.sheet.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.seanfulton.MythKeeper.campaign.character.sheet.engine.Formula.InvalidFormulaException;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Column;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.ConditionList;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Effect;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Field;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Outcome;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Rank;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Rest;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Roles;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Roll;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Rolls;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Section;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.dice.DiceRoller;

/**
 * A template that was checked and is ready to use: its formulas are read, and sorted so that each
 * comes after the ones it uses. Holds no character's values, so one can serve every character.
 */
public final class CompiledTemplate {

    static final int MAX_SECTIONS = 40;
    static final int MAX_FIELDS = 400;
    static final int MAX_COLUMNS = 12;
    static final int MAX_RANKS = 12;
    static final int MAX_BOXES = 30;
    static final int MAX_LABEL = 60;
    static final int MAX_SUGGESTIONS = 50;
    static final int MAX_RESTS = 8;
    static final int MAX_EFFECTS = 100;
    static final int MAX_OUTCOMES = 12;
    private static final int MAX_SUMMARY = 200;

    private static final Pattern KEY = Pattern.compile("[a-z][a-z0-9_]{0,39}");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^{}]*)}");

    /** Before a column's key in the roll of a list: the value in the same row. */
    private static final String ROW = "@row.";
    private static final String ROLL_TERM =
            "(?:\\d{0,3}d(?:\\d{1,4}|%)(?:k[hl]\\d{1,3})?|\\d{1,4}|@(?:row\\.)?[a-z][a-z0-9_]*)";
    private static final Pattern ROLL = Pattern.compile("\\s*-?\\s*" + ROLL_TERM + "(?:\\s*[-+]\\s*" + ROLL_TERM + ")*\\s*");
    private static final Pattern ROLL_PART = Pattern.compile("([-+]?)\\s*(" + ROLL_TERM + ")");
    private static final Pattern NAME = Pattern.compile("@(?:row\\.)?[a-z][a-z0-9_]*");

    /** In a roll's dice: the die chosen from its {@code die} field. */
    private static final String DIE = "die";
    /** A size in a text such as "d8 and 2d10"; rolls.ts in the page finds the same ones. */
    private static final Pattern DIE_SIZE = Pattern.compile("(?<![a-z])d(\\d{1,4})(?!\\d)", Pattern.CASE_INSENSITIVE);
    /** What the formulas of a roll's outcomes can use besides the sheet. */
    private static final String TOTAL = "total";
    private static final String NATURAL = "natural";

    private static final Set<FieldType> TEXTS = EnumSet.of(FieldType.TEXT, FieldType.LONG_TEXT);

    /** A value the sheet works out. For a skill, the bonus of the character's rank is added. */
    private record Calculation(Formula formula, Field skill, List<Formula> rankBonuses) {

        static Calculation of(Formula formula) {
            return new Calculation(formula, null, List.of());
        }

        Set<String> uses() {
            Set<String> names = new LinkedHashSet<>(formula.names());
            rankBonuses.stream().filter(Objects::nonNull).forEach(bonus -> names.addAll(bonus.names()));
            return names;
        }
    }

    private final SheetDefinition definition;
    private final Map<String, Field> fields = new LinkedHashMap<>();
    /** By name, each after the ones it uses. */
    private final Map<String, Calculation> calculations = new LinkedHashMap<>();
    /** The formulas of rolls and rests, by their text. */
    private final Map<String, Formula> actions = new HashMap<>();

    /** Throws InvalidTemplateException with the first mistake it finds. */
    public CompiledTemplate(SheetDefinition definition) {
        this.definition = definition;
        checkRanks();
        Map<String, Calculation> unsorted = new LinkedHashMap<>();
        Set<String> inputs = new HashSet<>();
        readFields(unsorted, inputs);
        unsorted.forEach((name, calculation) -> calculation.uses().forEach(used -> {
            if (!unsorted.containsKey(used) && !inputs.contains(used)) {
                throw invalid("The formula of " + name + " uses @" + used + ", which "
                        + (fields.containsKey(used) ? "isn't a number" : "doesn't exist"));
            }
        }));
        for (String name : unsorted.keySet()) {
            sort(name, unsorted, new LinkedHashSet<>());
        }
        checkRoles(inputs);
        checkRolls(inputs);
        checkPlay();
        checkRests(inputs);
    }

    public SheetDefinition definition() {
        return definition;
    }

    public Map<String, Field> fields() {
        return fields;
    }

    /** The ranks of a SKILL field, lowest first. */
    public List<Rank> ranksOf(Field skill) {
        return definition.ranks().get(skill.ranks());
    }

    // --- Using it ---

    /**
     * Every value the sheet works out, by name; null where there is no result. The values must
     * already fit the template (SheetValues#read). sheetMath.ts in the page does the same.
     */
    public Map<String, Double> compute(Map<String, Object> values) {
        Map<String, Double> numbers = inputs(values);
        Map<String, Double> results = new LinkedHashMap<>();
        calculations.forEach((name, calculation) -> {
            Double result = calculation.formula().evaluate(numbers::get);
            if (result != null && calculation.skill() != null) {
                Formula bonus = calculation.rankBonuses().get(rankIndex(calculation.skill(), values));
                if (bonus != null) {
                    Double extra = bonus.evaluate(numbers::get);
                    result = extra == null ? null : Double.valueOf(result + extra);
                }
            }
            numbers.put(name, result);
            results.put(name, result);
        });
        return results;
    }

    /** Every number on the sheet by name, filled in or worked out; null where there is no result. */
    Map<String, Double> numbers(Map<String, Object> values) {
        Map<String, Double> numbers = inputs(values);
        numbers.putAll(compute(values));
        return numbers;
    }

    /** A formula of a roll or a rest, checked when the template was read. */
    Double evaluate(String formula, Map<String, Double> numbers) {
        return actions.get(formula).evaluate(numbers::get);
    }

    /** The numbers the character brings. An empty one counts as the field's default, or 0. */
    private Map<String, Double> inputs(Map<String, Object> values) {
        Map<String, Double> numbers = new HashMap<>();
        fields.forEach((key, field) -> {
            Object value = values.get(key);
            switch (field.type()) {
                case NUMBER, ABILITY -> numbers.put(key, number(value, field.fallback()));
                case TRACK -> numbers.put(key, number(value, null));
                case CHECKBOX -> numbers.put(key, Boolean.TRUE.equals(value) ? 1.0 : 0.0);
                case RESOURCE -> {
                    Map<?, ?> resource = value instanceof Map<?, ?> map ? map : Map.of();
                    numbers.put(key, number(resource.get("current"), null));
                    numbers.put(key + "_max", number(resource.get("max"), null));
                }
                default -> { }
            }
        });
        return numbers;
    }

    private static double number(Object value, Double fallback) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        return fallback == null ? 0 : fallback;
    }

    private int rankIndex(Field skill, Map<String, Object> values) {
        List<Rank> ranks = ranksOf(skill);
        for (int i = 0; i < ranks.size(); i++) {
            if (ranks.get(i).key().equals(values.get(skill.key()))) {
                return i;
            }
        }
        return 0;
    }

    /** The character in one line, or null when the template has none or every part of it is empty. */
    public String summary(Map<String, Object> values) {
        String pattern = definition.roles() == null ? null : definition.roles().summary();
        if (pattern == null) {
            return null;
        }
        Map<String, Double> numbers = numbers(values);

        return line(pattern, name -> summaryText(name, values, numbers));
    }

    // --- Rolling ---

    /** The dice a character rolls for initiative, or null when its sheet doesn't say. */
    public String initiative(Map<String, Object> values) {
        Roles roles = definition.roles();
        return roles == null || roles.initiative() == null ? null : dice(roles.initiative(), values, Map.of(), null);
    }

    /** Whether it can be rolled now: its {@code when} isn't 0 and has a result. */
    public boolean canRoll(Roll roll, Map<String, Object> values) {
        return roll.when() == null || holds(roll.when(), numbers(values));
    }

    private boolean holds(String when, Map<String, Double> numbers) {
        Double result = evaluate(when, numbers);
        return result != null && result != 0;
    }

    /** The different dice in the text of the roll's {@code die} field: "2d8 + d10" gives d8 and d10. */
    public List<String> diceToChoose(Roll roll, Map<String, Object> values) {
        if (!(values.get(roll.die()) instanceof String text)) {
            return List.of();
        }
        return DIE_SIZE.matcher(text).results()
                .map(match -> Integer.parseInt(match.group(1)))
                .filter(sides -> sides >= 2 && sides <= DiceRoller.MAX_SIDES)
                .distinct().map(sides -> "d" + sides).toList();
    }

    /** What this result leads to, or null for nothing. Natural is the kept die of the first dice. */
    public Outcome outcome(Roll roll, Map<String, Object> values, int total, int natural) {
        if (roll.outcomes() == null) {
            return null;
        }
        Map<String, Double> numbers = withResult(values, total, natural);
        return roll.outcomes().stream()
                .filter(outcome -> outcome.when() == null || holds(outcome.when(), numbers))
                .findFirst().orElse(null);
    }

    Map<String, Double> withResult(Map<String, Object> values, int total, int natural) {
        Map<String, Double> numbers = numbers(values);
        numbers.put(TOTAL, (double) total);
        numbers.put(NATURAL, (double) natural);
        return numbers;
    }

    /**
     * What a field, or a column in this row of a list, rolls: "1d20 + @dex_mod" becomes "1d20+3". Null
     * when a value it uses has no result, or a cell it uses is empty.
     */
    public String dice(Roll roll, Map<String, Object> values, Map<String, Object> row) {
        return dice(roll.dice(), values, row, null);
    }

    /** The same, with the one chosen for @die ("d8"); null when the roll has no such choice. */
    public String dice(Roll roll, Map<String, Object> values, Map<String, Object> row, String die) {
        return dice(roll.dice(), values, row, die);
    }

    private String dice(String pattern, Map<String, Object> values, Map<String, Object> row, String die) {
        if (pattern.startsWith(ROW) && row.get(pattern.substring(ROW.length())) instanceof String typed) {
            return typed;
        }
        Map<String, Double> numbers = numbers(values);

        StringBuilder dice = new StringBuilder();
        Matcher part = ROLL_PART.matcher(pattern);
        while (part.find()) {
            boolean minus = "-".equals(part.group(1));
            String term = part.group(2);
            if (die != null && term.equals("@" + DIE)) {
                term = "1" + die;
            } else if (term.startsWith("@")) {
                Object number = term.startsWith(ROW)
                        ? row.get(term.substring(ROW.length())) : numbers.get(term.substring(1));
                if (number == null) {
                    return null;
                }
                long whole = (long) Math.floor(((Number) number).doubleValue());
                if (whole == 0) {
                    continue;
                }
                minus ^= whole < 0;
                term = String.valueOf(Math.abs(whole));
            }
            dice.append(minus ? "-" : dice.isEmpty() ? "" : "+").append(term);
        }
        return dice.isEmpty() ? null : dice.toString();
    }

    /** What the chat calls this roll of a list's column. */
    public String rollLabel(Column column, Map<String, Object> row) {
        String label = column.roll().label() == null ? null : line(column.roll().label(), name -> {
            Object cell = row.get(name);
            return cell instanceof Number number ? plain(number.doubleValue()) : cell instanceof String text ? text : "";
        });
        return label == null ? column.label() : label;
    }

    /** A pattern such as "Level {level} · {race}" filled in; null when every part of it is empty. */
    private static String line(String pattern, UnaryOperator<String> valueOf) {
        String line = Arrays.stream(pattern.split("·"))
                .map(part -> linePart(part, valueOf))
                .filter(part -> !part.isEmpty())
                .collect(Collectors.joining(" · "));
        if (line.isEmpty()) {
            return null;
        }
        return line.length() > MAX_SUMMARY ? line.substring(0, MAX_SUMMARY - 1) + "…" : line;
    }

    /** "Level {level}" filled in, or "" when it has names and all of them are empty. */
    private static String linePart(String part, UnaryOperator<String> valueOf) {
        List<String> filled = new ArrayList<>();
        String text = PLACEHOLDER.matcher(part).replaceAll(match -> {
            String value = valueOf.apply(match.group(1));
            filled.add(value);
            return Matcher.quoteReplacement(value);
        });
        boolean allEmpty = !filled.isEmpty() && filled.stream().allMatch(String::isEmpty);
        return allEmpty ? "" : text.strip().replaceAll("\\s+", " ");
    }

    private String summaryText(String name, Map<String, Object> values, Map<String, Double> numbers) {
        Object value = values.get(name);
        if (fields.containsKey(name) && fields.get(name).type() == FieldType.TEXT) {
            return value == null ? "" : (String) value;
        }
        Double number = numbers.get(name);
        // An empty field is left out rather than shown as 0.
        boolean empty = fields.containsKey(name) && value == null && !calculations.containsKey(name);
        if (number == null || empty) {
            return "";
        }
        return plain(number);
    }

    private static String plain(double number) {
        return BigDecimal.valueOf(number).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /** The part of the template any member may see: the profile and the fields marked public. */
    public SheetDefinition publicDefinition() {
        List<Section> sections = definition.sections().stream()
                .map(section -> new Section(section.key(), section.label(),
                        section.fields().stream().filter(CompiledTemplate::isPublic).toList()))
                .filter(section -> !section.fields().isEmpty())
                .toList();
        Map<String, List<Rank>> ranks = new LinkedHashMap<>();
        sections.stream().flatMap(section -> section.fields().stream())
                .filter(field -> field.ranks() != null)
                .forEach(field -> ranks.put(field.ranks(), ranksOf(field)));
        return new SheetDefinition(sections, ranks.isEmpty() ? null : ranks, null, null, null);
    }

    /** Whether any member may see this field, or this value worked out for a field. */
    public boolean isPublic(String name) {
        Field field = fields.get(name);
        if (field == null) {
            field = fields.get(name.replaceFirst("_(mod|max)$", ""));
        }
        return field != null && isPublic(field);
    }

    private static boolean isPublic(Field field) {
        return field.profile() != null || Boolean.TRUE.equals(field.shared());
    }

    // --- Checking it ---

    private void checkRanks() {
        if (definition.ranks() == null) {
            return;
        }
        definition.ranks().forEach((name, ranks) -> {
            checkKey(name, "ranks");
            if (ranks == null || ranks.isEmpty() || ranks.size() > MAX_RANKS) {
                throw invalid("The ranks " + name + " need 1 to " + MAX_RANKS + " steps");
            }
            Set<String> keys = new HashSet<>();
            for (Rank rank : ranks) {
                if (rank == null) {
                    throw invalid("The ranks " + name + " have an empty step");
                }
                checkKey(rank.key(), "the ranks " + name);
                checkLabel(rank.label(), rank.key());
                if (!keys.add(rank.key())) {
                    throw invalid("The ranks " + name + " have " + rank.key() + " twice");
                }
            }
        });
    }

    private void readFields(Map<String, Calculation> calculated, Set<String> inputs) {
        List<Section> sections = definition.sections();
        if (sections == null || sections.isEmpty() || sections.size() > MAX_SECTIONS) {
            throw invalid("A template needs 1 to " + MAX_SECTIONS + " sections");
        }
        Set<String> sectionKeys = new HashSet<>();
        Set<ProfileField> profile = EnumSet.noneOf(ProfileField.class);
        for (Section section : sections) {
            if (section == null) {
                throw invalid("A section is empty");
            }
            checkKey(section.key(), "a section");
            checkLabel(section.label(), section.key());
            if (!sectionKeys.add(section.key())) {
                throw invalid("There are two sections " + section.key());
            }
            if (section.fields() == null || section.fields().isEmpty()) {
                throw invalid("The section " + section.key() + " has no fields");
            }
            for (Field field : section.fields()) {
                if (field == null) {
                    throw invalid("The section " + section.key() + " has an empty field");
                }
                checkKey(field.key(), "the section " + section.key());
                if (fields.put(field.key(), field) != null) {
                    throw invalid("There are two fields " + field.key());
                }
                if (fields.size() > MAX_FIELDS) {
                    throw invalid("A template can have at most " + MAX_FIELDS + " fields");
                }
                checkLabel(field.label(), field.key());
                checkProperties(field);
                checkProfile(field, profile);
                addNames(field, calculated, inputs);
            }
        }
        for (Field field : fields.values()) {
            String extra = switch (field.type()) {
                case ABILITY -> field.key() + "_mod";
                case RESOURCE -> field.key() + "_max";
                default -> null;
            };
            if (extra != null && fields.containsKey(extra)) {
                throw invalid("The field " + extra + " has the same name as a value of " + field.key());
            }
        }
    }

    /** What formulas can use of this field, and what it works out itself. */
    private void addNames(Field field, Map<String, Calculation> calculated, Set<String> inputs) {
        String key = field.key();
        switch (field.type()) {
            case NUMBER, CHECKBOX, TRACK -> inputs.add(key);
            case ABILITY -> {
                inputs.add(key);
                calculated.put(key + "_mod", Calculation.of(formula(field.modifier(), key, "modifier")));
            }
            case RESOURCE -> {
                inputs.add(key);
                if (field.maxFormula() == null) {
                    inputs.add(key + "_max");
                } else {
                    calculated.put(key + "_max", Calculation.of(formula(field.maxFormula(), key, "maxFormula")));
                }
            }
            case CALCULATED -> calculated.put(key, Calculation.of(formula(field.formula(), key, "formula")));
            case SKILL -> {
                boolean known = definition.ranks() != null && field.ranks() != null
                        && definition.ranks().containsKey(field.ranks());
                if (!known) {
                    throw invalid("The skill " + key + " needs ranks that the template has");
                }
                List<Formula> bonuses = new ArrayList<>();
                for (Rank rank : ranksOf(field)) {
                    bonuses.add(rank.bonus() == null
                            ? null : formula(rank.bonus(), field.ranks() + "." + rank.key(), "bonus"));
                }
                calculated.put(key, new Calculation(formula(field.base(), key, "base"), field, bonuses));
            }
            case TEXT, LONG_TEXT, LIST -> { }
        }
    }

    private static Formula formula(String text, String owner, String property) {
        try {
            return Formula.parse(text);
        } catch (InvalidFormulaException ex) {
            throw invalid("The " + property + " of " + owner + " is wrong: " + ex.getMessage());
        }
    }

    private static void checkProperties(Field field) {
        if (field.type() == null) {
            throw invalid("The field " + field.key() + " has no type");
        }
        only(field, "min", field.min(), FieldType.NUMBER, FieldType.ABILITY, FieldType.RESOURCE);
        only(field, "max", field.max(), FieldType.NUMBER, FieldType.ABILITY);
        only(field, "decimals", field.decimals(), FieldType.NUMBER);
        only(field, "default", field.fallback(), FieldType.NUMBER, FieldType.ABILITY);
        only(field, "modifier", field.modifier(), FieldType.ABILITY);
        only(field, "base", field.base(), FieldType.SKILL);
        only(field, "ranks", field.ranks(), FieldType.SKILL);
        only(field, "maxFormula", field.maxFormula(), FieldType.RESOURCE);
        only(field, "boxes", field.boxes(), FieldType.TRACK);
        only(field, "columns", field.columns(), FieldType.LIST);
        only(field, "formula", field.formula(), FieldType.CALCULATED);
        only(field, "signed", field.signed(), FieldType.NUMBER, FieldType.CALCULATED);
        only(field, "suggestions", field.suggestions(), FieldType.TEXT);
        only(field, "roll", field.roll(), FieldType.NUMBER, FieldType.ABILITY, FieldType.SKILL,
                FieldType.CALCULATED, FieldType.TRACK, FieldType.RESOURCE);
        only(field, "play", field.play(), FieldType.NUMBER, FieldType.TEXT, FieldType.CHECKBOX, FieldType.LIST);
        only(field, "buffer", field.buffer(), FieldType.RESOURCE);
        only(field, "amounts", field.amounts(), FieldType.RESOURCE);
        only(field, "clears", field.clears(), FieldType.RESOURCE);
        if (field.amounts() != null) {
            checkLabel(field.amounts().lose(), "the amounts of " + field.key());
            checkLabel(field.amounts().gain(), "the amounts of " + field.key());
        }
        checkSuggestions(field.key(), field.suggestions());
        checkRange(field.key(), field.min(), field.max());

        if (field.type() == FieldType.TRACK
                && (field.boxes() == null || field.boxes() < 1 || field.boxes() > MAX_BOXES)) {
            throw invalid("The track " + field.key() + " needs 1 to " + MAX_BOXES + " boxes");
        }
        if (field.type() == FieldType.LIST) {
            checkColumns(field);
        }
    }

    private static void checkColumns(Field field) {
        List<Column> columns = field.columns();
        if (columns == null || columns.isEmpty() || columns.size() > MAX_COLUMNS) {
            throw invalid("The list " + field.key() + " needs 1 to " + MAX_COLUMNS + " columns");
        }
        Set<String> keys = new HashSet<>();
        for (Column column : columns) {
            if (column == null) {
                throw invalid("The list " + field.key() + " has an empty column");
            }
            checkKey(column.key(), "the list " + field.key());
            checkLabel(column.label(), column.key());
            if (!keys.add(column.key())) {
                throw invalid("The list " + field.key() + " has two columns " + column.key());
            }
            boolean number = column.type() == FieldType.NUMBER;
            boolean other = column.type() == FieldType.CHECKBOX || (column.type() != null && TEXTS.contains(column.type()));
            if (!number && !other) {
                throw invalid("The column " + column.key() + " of " + field.key()
                        + " has to be TEXT, LONG_TEXT, NUMBER or CHECKBOX");
            }
            if (!number && (column.min() != null || column.max() != null || column.decimals() != null
                    || column.signed() != null)) {
                throw invalid("Only a NUMBER column can have min, max, decimals or signed, not " + column.key());
            }
            if (column.type() != FieldType.TEXT && column.suggestions() != null) {
                throw invalid("Only a TEXT column can have suggestions, not " + column.key());
            }
            checkSuggestions(column.key(), column.suggestions());
            checkRange(column.key(), column.min(), column.max());
            if (!number && (column.play() != null || column.maxColumn() != null)) {
                throw invalid("Only a NUMBER column can have play or maxColumn, not " + column.key());
            }
            if (column.maxColumn() != null && columns.stream().noneMatch(most -> most != null && most != column
                    && most.type() == FieldType.NUMBER && column.maxColumn().equals(most.key()))) {
                throw invalid("The maxColumn of " + column.key() + " has to be another NUMBER column of " + field.key());
            }
        }
    }

    /** The column with this key, or null. */
    public static Column column(Field list, String key) {
        return list.columns().stream().filter(column -> column.key().equals(key)).findFirst().orElse(null);
    }

    private static void checkProfile(Field field, Set<ProfileField> used) {
        ProfileField profile = field.profile();
        if (profile == null) {
            return;
        }
        if (field.play() != null) {
            throw invalid("The field " + field.key() + " is part of the profile and can't have play");
        }
        if (!used.add(profile)) {
            throw invalid("Two fields are the profile's " + profile);
        }
        FieldType needed = switch (profile) {
            case RACE, CLASS -> FieldType.TEXT;
            case LEVEL -> FieldType.NUMBER;
            case DESCRIPTION -> FieldType.LONG_TEXT;
        };
        if (field.type() != needed) {
            throw invalid("The profile's " + profile + " has to be a " + needed + " field");
        }
        // The same limits as the edit form.
        if (profile == ProfileField.LEVEL && (field.min() == null || field.max() == null
                || field.min() != 1 || field.max() != 30 || field.decimals() != null)) {
            throw invalid("The profile's LEVEL has to be a whole number with min 1 and max 30");
        }
    }

    /** Adds the calculation after the ones it uses. The path is what led to it. */
    private void sort(String name, Map<String, Calculation> unsorted, LinkedHashSet<String> path) {
        if (calculations.containsKey(name)) {
            return;
        }
        if (!path.add(name)) {
            List<String> circle = new ArrayList<>(path);
            circle = circle.subList(circle.indexOf(name), circle.size());
            throw invalid("These formulas use each other in a circle: @"
                    + String.join(" → @", circle) + " → @" + name);
        }
        for (String used : unsorted.get(name).uses()) {
            if (unsorted.containsKey(used)) {
                sort(used, unsorted, path);
            }
        }
        path.remove(name);
        calculations.put(name, unsorted.get(name));
    }

    private void checkRoles(Set<String> inputs) {
        Roles roles = definition.roles();
        if (roles == null) {
            return;
        }
        checkRole("hp", roles.hp(), EnumSet.of(FieldType.RESOURCE));
        checkRole("defense", roles.defense(), EnumSet.of(FieldType.NUMBER, FieldType.CALCULATED));
        checkRole("speed", roles.speed(), EnumSet.of(FieldType.NUMBER, FieldType.CALCULATED, FieldType.TEXT));
        checkConditions(roles.conditions());

        if (roles.initiative() != null) {
            checkDice("The role initiative", roles.initiative(), inputs, Set.of());
        }
        if (roles.summary() != null) {
            if (roles.summary().isBlank() || roles.summary().length() > MAX_SUMMARY) {
                throw invalid("The role summary needs 1 to " + MAX_SUMMARY + " characters");
            }
            PLACEHOLDER.matcher(roles.summary()).results().map(match -> match.group(1)).forEach(name -> {
                boolean text = fields.containsKey(name) && fields.get(name).type() == FieldType.TEXT;
                if (!text && !calculations.containsKey(name) && !inputs.contains(name)) {
                    throw invalid("The role summary uses {" + name + "}, which isn't a short field on this sheet");
                }
            });
        }
    }

    private void checkConditions(ConditionList conditions) {
        if (conditions == null) {
            return;
        }
        Field list = conditions.list() == null ? null : fields.get(conditions.list());
        if (list == null || list.type() != FieldType.LIST || !Boolean.TRUE.equals(list.play())) {
            throw invalid("The role conditions has to name a LIST with play, not " + conditions.list());
        }
        Column name = conditions.name() == null ? null : column(list, conditions.name());
        if (name == null || name.type() != FieldType.TEXT) {
            throw invalid("The role conditions needs a TEXT column of " + list.key() + " as its name, not " + conditions.name());
        }
        Column rounds = conditions.rounds() == null ? null : column(list, conditions.rounds());
        if (conditions.rounds() != null
                && (rounds == null || rounds.type() != FieldType.NUMBER || !Boolean.TRUE.equals(rounds.play()))) {
            throw invalid("The rounds of the role conditions have to be a NUMBER column of " + list.key()
                    + " with play, not " + conditions.rounds());
        }
    }

    private void checkRole(String role, String key, Set<FieldType> types) {
        if (key != null && (!fields.containsKey(key) || !types.contains(fields.get(key).type()))) {
            throw invalid("The role " + role + " has to name a field of type "
                    + types.stream().map(Enum::name).collect(Collectors.joining(" or ")) + ", not " + key);
        }
    }

    /** The rolls of fields and columns, and the game's rules for them. */
    private void checkRolls(Set<String> inputs) {
        for (Field field : fields.values()) {
            if (field.roll() != null) {
                String what = "The roll of " + field.key();
                checkRollLabel(what, field.roll());
                if (field.roll().damage() != null) {
                    throw invalid(what + " can't have damage: only a column of a list can");
                }
                checkRollOfField(what, field.roll(), inputs);
            }
            if (field.type() == FieldType.LIST) {
                checkColumnRolls(field, inputs);
            }
        }

        Rolls rolls = definition.rolls();
        if (rolls == null) {
            return;
        }
        checkSides("advantage", rolls.advantage());
        if (rolls.critical() != null) {
            if (rolls.critical().from() == null || rolls.critical().damage() == null) {
                throw invalid("The rolls' critical needs from and damage");
            }
            checkSides("critical from", rolls.critical().from());
        }
    }

    /** Its dice, when it can be rolled and what it does to the sheet. */
    private void checkRollOfField(String what, Roll roll, Set<String> inputs) {
        Set<String> known = inputs;
        if (roll.die() != null) {
            checkOther(what + " has the die " + roll.die(), roll.die(), FieldType.TEXT);
            known = withNames(what, inputs, DIE);
        }
        checkDice(what, roll.dice(), known, Set.of());
        if (roll.when() != null) {
            checkAction(what, roll.when(), inputs);
        }
        if (roll.outcomes() == null) {
            return;
        }
        if (roll.outcomes().isEmpty() || roll.outcomes().size() > MAX_OUTCOMES) {
            throw invalid(what + " needs 1 to " + MAX_OUTCOMES + " outcomes, or none");
        }
        Set<String> withResult = withNames(what, inputs, TOTAL, NATURAL);
        for (Outcome outcome : roll.outcomes()) {
            if (outcome == null) {
                throw invalid(what + " has an empty outcome");
            }
            if (outcome.when() != null) {
                checkAction(what, outcome.when(), withResult);
            }
            if (outcome.text() != null) {
                checkLabel(outcome.text(), "an outcome");
            }
            if (outcome.effects() != null) {
                checkEffects(what, outcome.effects(), withResult, false);
            }
        }
    }

    /** These names and more, which no field may have. */
    private Set<String> withNames(String what, Set<String> inputs, String... more) {
        Set<String> names = new HashSet<>(inputs);
        for (String name : more) {
            if (fields.containsKey(name)) {
                throw invalid(what + " needs @" + name + " for itself, so no field can have that key");
            }
            names.add(name);
        }
        return names;
    }

    private void checkAction(String what, String text, Set<String> inputs) {
        Formula formula;
        try {
            formula = Formula.parse(text);
        } catch (InvalidFormulaException ex) {
            throw invalid(what + " has a wrong formula: " + ex.getMessage());
        }
        for (String name : formula.names()) {
            if (!inputs.contains(name) && !calculations.containsKey(name)) {
                throw invalid(what + " uses @" + name + ", which isn't a number on this sheet");
            }
        }
        actions.put(text, formula);
    }

    /** Fields that take part in counting another one. */
    private void checkPlay() {
        for (Field field : fields.values()) {
            String what = "The resource " + field.key();
            if (field.buffer() != null) {
                checkOther(what + " has the buffer " + field.buffer(), field.buffer(), FieldType.NUMBER);
                Double min = fields.get(field.buffer()).min();
                if (min == null || min != 0) {
                    throw invalid("The buffer " + field.buffer() + " needs min 0");
                }
            }
            if (field.clears() != null) {
                field.clears().forEach(track -> checkOther(what + " clears " + track, track, FieldType.TRACK));
            }
        }
    }

    private void checkOther(String what, String key, FieldType type) {
        Field other = fields.get(key);
        if (other == null || other.type() != type || other.profile() != null) {
            throw invalid(what + ", which isn't a " + type + " field of this sheet");
        }
    }

    private void checkRests(Set<String> inputs) {
        List<Rest> rests = definition.rests();
        if (rests == null) {
            return;
        }
        if (rests.isEmpty() || rests.size() > MAX_RESTS) {
            throw invalid("A template has 1 to " + MAX_RESTS + " rests, or none");
        }
        Set<String> keys = new HashSet<>();
        for (Rest rest : rests) {
            if (rest == null) {
                throw invalid("A rest is empty");
            }
            checkKey(rest.key(), "a rest");
            checkLabel(rest.label(), rest.key());
            if (!keys.add(rest.key())) {
                throw invalid("There are two rests " + rest.key());
            }
            checkEffects("The rest " + rest.key(), rest.recover(), inputs, true);
            for (String offered : rest.rolls() == null ? List.<String>of() : rest.rolls()) {
                if (!fields.containsKey(offered) || fields.get(offered).roll() == null) {
                    throw invalid("The rest " + rest.key() + " offers " + offered + ", which isn't a field with a roll");
                }
            }
        }
    }

    private void checkEffects(String what, List<Effect> effects, Set<String> inputs, boolean lists) {
        if (effects == null || effects.isEmpty() || effects.size() > MAX_EFFECTS) {
            throw invalid(what + " needs 1 to " + MAX_EFFECTS + " effects");
        }
        Set<String> changed = new HashSet<>();
        for (Effect effect : effects) {
            Field field = effect == null ? null : fields.get(effect.field());
            if (field == null || field.profile() != null) {
                throw invalid(what + " changes a field that it can't change or that doesn't exist");
            }
            String target = what + " changes " + field.key();
            if (!changed.add(field.key() + "." + effect.column())) {
                throw invalid(target + " twice");
            }
            boolean hasMax = switch (field.type()) {
                case RESOURCE, TRACK, NUMBER -> {
                    if (effect.column() != null || effect.where() != null || effect.is() != null) {
                        throw invalid(target + ": only a LIST can have column, where and is");
                    }
                    yield field.type() == FieldType.RESOURCE;
                }
                case LIST -> {
                    if (!lists) {
                        throw invalid(target + ": only a rest can change a LIST");
                    }
                    yield checkRowEffect(target, field, effect);
                }
                default -> throw invalid(target + ", which isn't a RESOURCE, TRACK, NUMBER or LIST");
            };
            if (effect.to() != null && effect.change() != null) {
                throw invalid(target + " with both to and change");
            }
            if (effect.to() != null) {
                checkAction(target, effect.to(), inputs);
            } else if (effect.change() != null) {
                checkAction(target, effect.change(), inputs);
            } else if (!hasMax) {
                throw invalid(target + ", which has no maximum, so it needs to or change");
            }
        }
    }

    /** Whether the column it changes has a maximum. */
    private static boolean checkRowEffect(String target, Field list, Effect effect) {
        Column column = column(list, effect.column());
        if (column == null || column.type() != FieldType.NUMBER) {
            throw invalid(target + " and has to name one of its NUMBER columns");
        }
        if (effect.where() == null && effect.is() != null) {
            throw invalid(target + " and has is without where");
        }
        if (effect.where() != null) {
            Column where = column(list, effect.where());
            if (where == null || where.type() != FieldType.TEXT || effect.is() == null || effect.is().isEmpty()
                    || effect.is().stream().anyMatch(text -> text == null || text.isBlank())) {
                throw invalid(target + ": where has to be a TEXT column, with the texts it can hold in is");
            }
        }
        return column.maxColumn() != null;
    }

    private void checkColumnRolls(Field list, Set<String> inputs) {
        Map<String, Column> columns = list.columns().stream().collect(Collectors.toMap(Column::key, Function.identity()));
        Set<String> numbers = columns.values().stream()
                .filter(column -> column.type() == FieldType.NUMBER).map(Column::key).collect(Collectors.toSet());

        for (Column column : list.columns()) {
            Roll roll = column.roll();
            if (roll == null) {
                continue;
            }
            String what = "The roll of " + list.key() + "." + column.key();
            checkRollLabel(what, roll);
            if (roll.die() != null || roll.when() != null || roll.anytime() != null || roll.outcomes() != null) {
                throw invalid(what + " can't have die, when, anytime or outcomes: only a field can");
            }
            if (roll.label() != null) {
                PLACEHOLDER.matcher(roll.label()).results().map(match -> match.group(1)).forEach(name -> {
                    Column used = columns.get(name);
                    if (used == null || (used.type() != FieldType.TEXT && used.type() != FieldType.NUMBER)) {
                        throw invalid(what + " uses {" + name + "}, which isn't a short column of the list");
                    }
                });
            }
            if (roll.damage() != null && (!columns.containsKey(roll.damage()) || columns.get(roll.damage()).roll() == null)) {
                throw invalid(what + " has the damage " + roll.damage() + ", which isn't a column with a roll");
            }
            switch (column.type()) {
                case NUMBER -> checkDice(what, roll.dice(), inputs, numbers);
                case TEXT -> {
                    if (!(ROW + column.key()).equals(roll.dice())) {
                        throw invalid(what + " has to be " + ROW + column.key() + ", the dice typed in it");
                    }
                }
                default -> throw invalid("Only a NUMBER or TEXT column can have a roll, not " + column.key());
            }
        }
    }

    private void checkDice(String what, String dice, Set<String> inputs, Set<String> rowNumbers) {
        if (dice == null || dice.length() > Formula.MAX_LENGTH || !ROLL.matcher(dice).matches()) {
            throw invalid(what + " has to be dice, numbers and @names joined by + and -");
        }
        NAME.matcher(dice).results().map(MatchResult::group).forEach(name -> {
            boolean known = name.startsWith(ROW) ? rowNumbers.contains(name.substring(ROW.length()))
                    : calculations.containsKey(name.substring(1)) || inputs.contains(name.substring(1));
            if (!known) {
                throw invalid(what + " uses " + name + ", which isn't a number on this sheet");
            }
        });
        try {
            DiceRoller.check(NAME.matcher(dice).replaceAll("1"));
        } catch (BadRequestException ex) {
            throw invalid(what + " can't be rolled: " + ex.getMessage());
        }
    }

    private static void checkRollLabel(String what, Roll roll) {
        if (roll.label() != null && (roll.label().isBlank() || roll.label().length() > MAX_LABEL)) {
            throw invalid("The label of " + what.substring(0, 1).toLowerCase(Locale.ROOT) + what.substring(1)
                    + " needs 1 to " + MAX_LABEL + " characters");
        }
    }

    private static void checkSides(String what, Integer sides) {
        if (sides != null && (sides < 2 || sides > DiceRoller.MAX_SIDES)) {
            throw invalid("The rolls' " + what + " has to be 2 to " + DiceRoller.MAX_SIDES);
        }
    }

    private static void only(Field field, String property, Object value, FieldType... types) {
        if (value != null && !List.of(types).contains(field.type())) {
            throw invalid("The field " + field.key() + " is a " + field.type() + " and can't have " + property);
        }
    }

    private static void checkSuggestions(String key, List<String> suggestions) {
        if (suggestions == null) {
            return;
        }
        boolean fits = suggestions.stream()
                .allMatch(text -> text != null && !text.isBlank() && text.length() <= MAX_LABEL);
        if (suggestions.isEmpty() || suggestions.size() > MAX_SUGGESTIONS || !fits
                || new HashSet<>(suggestions).size() != suggestions.size()) {
            throw invalid("The suggestions of " + key + " have to be 1 to " + MAX_SUGGESTIONS
                    + " different texts of 1 to " + MAX_LABEL + " characters");
        }
    }

    private static void checkRange(String key, Double min, Double max) {
        if (min != null && max != null && min > max) {
            throw invalid("The min of " + key + " is above its max");
        }
    }

    private static void checkKey(String key, String where) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw invalid("The key " + key + " in " + where
                    + " has to start with a small letter and have only small letters, digits and _ (at most 40)");
        }
    }

    private static void checkLabel(String label, String key) {
        if (label == null || label.isBlank() || label.length() > MAX_LABEL) {
            throw invalid("The label of " + key + " needs 1 to " + MAX_LABEL + " characters");
        }
    }

    private static InvalidTemplateException invalid(String message) {
        return new InvalidTemplateException(message);
    }
}
