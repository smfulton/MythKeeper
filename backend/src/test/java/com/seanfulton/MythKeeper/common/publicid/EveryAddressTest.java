package com.seanfulton.MythKeeper.common.publicid;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Year;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.jayway.jsonpath.JsonPath;
import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.notification.service.NotificationQueue;

import tools.jackson.databind.json.JsonMapper;

/**
 * Calls every address the app has, found from the app itself, so one that is added later is checked as well:
 * no database id in any answer or live event, and nobody can tell something they may not see from something that
 * isn't there. {@link NoDatabaseIdsTest} looks at the types; this at what is really sent, texts and stored JSON too.
 *
 * <p>If it fails for a new address: give a request with a body an example in {@link #BODIES}, and a new kind of id
 * a value in {@link #furnish}.
 */
@SpringBootTest(properties = {"app.storage.dir=target/test-uploads", "app.rate-limits.chat=0", "app.rate-limits.draw=0", "app.rate-limits.chat-steady=0",
        "app.rate-limits.notify=0", "app.rate-limits.upload=0", "app.rate-limits.heavy=0", "app.rate-limits.join=0",
        "app.rate-limits.password=0", "app.rate-limits.register=0", "app.rate-limits.password-reset=0", "app.rate-limits.client-error=0"})
@AutoConfigureMockMvc
@RecordApplicationEvents
class EveryAddressTest {

    private static final String CAMPAIGN = "/api/v1/campaigns/{campaign}";

    /** Looks like an id, and nothing has it. */
    private static final String MISSING = "mmmmmmmmmmmm";

    /** Every sequence starts at a number of its own from here, so that one in an answer can't be anything else. */
    private static final long FIRST_ID = 1_734_000_000L;
    private static final Pattern DATABASE_ID = Pattern.compile("(?<!\\d)1734\\d{6}(?!\\d)");

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)}");

    /** Read before anyone signs in. */
    private static final Set<String> PUBLIC = Set.of("GET /api/health", "GET /api/v1/legal", "POST /api/v1/client-errors", "POST /api/v1/invitations",
            "POST /api/v1/auth/register", "POST /api/v1/auth/login", "POST /api/v1/auth/refresh", "POST /api/v1/auth/logout",
            "POST /api/v1/auth/password-reset", "POST /api/v1/auth/password-reset/confirm");

    /** What a player may not know of, when it is hidden from them. The rest (characters, polls, ...) every member sees. */
    private static final Set<String> CAN_BE_HIDDEN = Set.of("Npc", "Quest", "Location", "GameSession", "CampaignMap", "MapToken", "TokenGroup",
            "Handout", "HandoutImage", "NpcImage", "TokenImage", "LootItem", "LootTreasure", "JournalEntry", "Deleted", "CampaignInvite");

    /** A request each address accepts, by the part after the campaign; {Name} becomes the id of such a thing. */
    private static final Map<String, String> BODIES = Map.ofEntries(
            Map.entry("PUT ", "{'name': 'Renamed'}"),
            Map.entry("PUT /advancement/mode", "{'mode': 'XP'}"),
            Map.entry("POST /advancement/awards", "{'kind': 'XP', 'amount': 10, 'split': false, 'reason': 'Won', 'characters': [{'characterId': '{PlayerCharacter}'}]}"),
            Map.entry("POST /characters", "{'name': 'New', 'level': 1, 'sheetTemplateId': '{SheetTemplate}'}"),
            Map.entry("PUT /characters/{PlayerCharacter}", "{'name': 'Nyx', 'level': 2}"),
            Map.entry("PUT /characters/{PlayerCharacter}/owner", "{'username': '{Username}'}"),
            Map.entry("PUT /characters/{PlayerCharacter}/reservation", "{'username': '{Username}'}"),
            Map.entry("PUT /characters/settings", "{'maxPerPlayer': 5, 'claimsLocked': false, 'claimsNeedApproval': false, 'playersCreate': true}"),
            Map.entry("PATCH /characters/{PlayerCharacter}/sheet", "{'templateId': '{SheetTemplate}', 'templateVersion': {Version}, 'values': {'dex': 18}}"),
            Map.entry("POST /characters/{PlayerCharacter}/sheet/rolls", "{'templateId': '{SheetTemplate}', 'templateVersion': {Version}, 'field': 'dex'}"),
            Map.entry("POST /characters/{PlayerCharacter}/sheet/play",
                    "{'templateId': '{SheetTemplate}', 'templateVersion': {Version}, 'field': 'exhaustion', 'action': 'CHANGE', 'amount': 1}"),
            Map.entry("POST /characters/{PlayerCharacter}/sheet/rests/{rest}", "{'templateId': '{SheetTemplate}', 'templateVersion': {Version}, 'shown': []}"),
            Map.entry("PUT /characters/{PlayerCharacter}/sheet/template", "{'templateId': '{SheetTemplate}'}"),
            Map.entry("POST /invites", "{'role': 'PLAYER'}"),
            Map.entry("PATCH /members/{Username}", "{'role': 'PLAYER'}"),
            Map.entry("PUT /handouts/{Handout}/readers", "{'everyone': false, 'usernames': ['{Username}']}"),
            Map.entry("POST /journal", "{'title': 'Day one', 'body': 'We met', 'shared': true, 'sessionId': '{GameSession}'}"),
            Map.entry("PUT /journal/{JournalEntry}", "{'title': 'Day two', 'body': 'We left', 'shared': true, 'sessionId': '{GameSession}'}"),
            Map.entry("PUT /status", "{'status': 'ACTIVE'}"),
            Map.entry("POST /transfer", "{'username': '{Username}'}"),
            Map.entry("POST /duplicate", "{'name': 'Copy'}"),
            Map.entry("POST /live", "{'gameSessionId': '{GameSession}'}"),
            Map.entry("POST /live/ping", "{'mapId': '{CampaignMap}', 'x': 0.5, 'y': 0.5}"),
            Map.entry("POST /live/measure", "{'mapId': '{CampaignMap}', 'shape': 'RULER', 'x': 0.1, 'y': 0.1, 'toX': 0.5, 'toY': 0.5}"),
            Map.entry("POST /live/view", "{'mapId': '{CampaignMap}', 'x': 0.5, 'y': 0.5, 'zoom': 1}"),
            Map.entry("PUT /live/map", "{'mapId': '{CampaignMap}'}"),
            Map.entry("POST /live/messages", "{'text': 'Hello [[1d20]]', 'speakAs': {'kind': 'NPC', 'id': '{Npc}'}}"),
            Map.entry("POST /locations", "{'name': 'Cellar', 'parentId': '{Location}'}"),
            Map.entry("PUT /locations/{Location}", "{'name': 'Inn'}"),
            Map.entry("POST /loot/items", "{'holder': {'characterId': '{PlayerCharacter}'}, 'name': 'Rope', 'quantity': 1}"),
            Map.entry("PUT /loot/items/{LootItem}", "{'name': 'Gem'}"),
            Map.entry("POST /loot/items/{LootItem}/change", "{'holder': {'treasureId': '{LootTreasure}'}, 'change': 5}"),
            Map.entry("POST /loot/items/{LootItem}/move", "{'from': {'treasureId': '{LootTreasure}'}, 'to': {'characterId': '{PlayerCharacter}'}, 'quantity': 1}"),
            Map.entry("POST /loot/money/change", "{'holder': {}, 'currencyId': '{LootCurrency}', 'change': 50}"),
            Map.entry("POST /loot/money/move", "{'from': {}, 'to': {'characterId': '{PlayerCharacter}'}, 'currencyId': '{LootCurrency}', 'amount': 1}"),
            Map.entry("POST /loot/split", "{'money': [{'currencyId': '{LootCurrency}', 'amount': 2}], 'between': [{'characterId': '{PlayerCharacter}'}]}"),
            Map.entry("POST /loot/currencies", "{'name': 'Shells'}"),
            Map.entry("PUT /loot/currencies/{LootCurrency}", "{'name': 'Crowns'}"),
            Map.entry("POST /loot/treasures", "{'name': 'Chest'}"),
            Map.entry("PUT /loot/treasures/{LootTreasure}", "{'name': 'Hoard'}"),
            Map.entry("PUT /maps/{CampaignMap}", "{'name': 'Keep', 'locationId': '{Location}'}"),
            Map.entry("PUT /maps/{CampaignMap}/grid",
                    "{'cell': 50, 'offsetX': 0, 'offsetY': 0, 'visible': true, 'snap': false, 'distance': 5, 'unit': 'ft', 'diagonals': 'EQUAL'}"),
            Map.entry("PUT /maps/{CampaignMap}/fog", "{'enabled': true}"),
            Map.entry("POST /maps/{CampaignMap}/fog/paint", "{'reveal': true, 'shape': 'RECTANGLE', 'points': [{'x': 0.1, 'y': 0.1}, {'x': 0.9, 'y': 0.9}]}"),
            Map.entry("POST /maps/{CampaignMap}/fog/fill", "{'reveal': true}"),
            Map.entry("POST /maps/{CampaignMap}/drawings", "{'color': '#ff0000', 'size': 0.01, 'lines': [[0.1, 0.1, 0.9, 0.9]]}"),
            Map.entry("POST /maps/{CampaignMap}/drawings/erase", "{'points': [0.5, 0.5], 'radius': 0.05}"),
            Map.entry("POST /maps/{CampaignMap}/drawings/clear", "{'username': '{Username}'}"),
            Map.entry("PUT /players-draw", "{'allowed': false}"),
            Map.entry("POST /maps/{CampaignMap}/combat/roll", "{'tokenIds': ['{MapToken}'], 'dice': '1d20'}"),
            Map.entry("POST /maps/{CampaignMap}/combat/next", "{'turnTokenId': '{MapToken}'}"),
            Map.entry("POST /maps/{CampaignMap}/tokens", "{'kind': 'NPC', 'npcId': '{Npc}', 'x': 0.5, 'y': 0.5}"),
            Map.entry("PUT /maps/{CampaignMap}/tokens/positions", "{'moves': [{'id': '{MapToken}', 'x': 0.4, 'y': 0.4}]}"),
            Map.entry("PATCH /maps/{CampaignMap}/tokens/{MapToken}", "{'rotation': 90}"),
            Map.entry("POST /maps/{CampaignMap}/tokens/restore", "{'kind': 'ENEMY', 'number': 40, 'name': 'Ogre', 'x': 0.5, 'y': 0.5, 'creatureSize': 'LARGE',"
                    + " 'size': 2, 'rotation': 0, 'hidden': false, 'locked': false, 'imageId': '{TokenImage}', 'groupId': '{TokenGroup}'}"),
            Map.entry("POST /maps/{CampaignMap}/tokens/bulk", "{'tokenIds': ['{MapToken}'], 'damage': 1}"),
            Map.entry("POST /maps/{CampaignMap}/token-groups", "{'tokenIds': ['{MapToken}'], 'name': 'Pack'}"),
            Map.entry("PATCH /maps/{CampaignMap}/token-groups/{TokenGroup}", "{'name': 'Gang'}"),
            Map.entry("POST /npcs", "{'name': 'Mira', 'locationId': '{Location}'}"),
            Map.entry("PUT /npcs/{Npc}", "{'name': 'Mira', 'locationId': '{Location}'}"),
            Map.entry("POST /quests", "{'title': 'Find it', 'giverNpcId': '{Npc}', 'locationId': '{Location}'}"),
            Map.entry("PUT /quests/{Quest}", "{'title': 'Lose it', 'giverNpcId': '{Npc}', 'locationId': '{Location}'}"),
            Map.entry("POST /safety", "{'kind': 'LINE', 'text': 'Spiders'}"),
            Map.entry("PUT /safety/{SafetyTopic}", "{'kind': 'LINE', 'text': 'Snakes'}"),
            Map.entry("POST /schedule/sessions", "{'title': 'Next', 'startsAt': '{Year}-01-01T18:00:00Z', 'durationMinutes': 180}"),
            Map.entry("PUT /schedule/sessions/{ScheduledSession}", "{'title': 'Next', 'startsAt': '{Year}-01-02T18:00:00Z', 'durationMinutes': 180}"),
            Map.entry("PUT /schedule/sessions/{ScheduledSession}/answer", "{'answer': 'YES', 'startsAt': '{Year}-01-02T18:00:00Z'}"),
            Map.entry("POST /schedule/polls", "{'title': 'When', 'dates': ['{Year}-02-01T18:00:00Z', '{Year}-02-02T18:00:00Z'], 'durationMinutes': 180}"),
            Map.entry("PUT /schedule/polls/{SchedulePoll}", "{'title': 'When?', 'dates': ['{Year}-02-01T18:00:00Z', '{Year}-02-02T18:00:00Z'], 'durationMinutes': 180}"),
            Map.entry("PUT /schedule/polls/{SchedulePoll}/options/{SchedulePollOption}/vote", "{'answer': 'YES'}"),
            Map.entry("PUT /screen/settings", "{'dice': true}"),
            Map.entry("PUT /screen/invite", "{'shown': true}"),
            Map.entry("PUT /screen/handout", "{'handoutId': '{Handout}'}"),
            Map.entry("POST /sessions", "{'title': 'The road', 'summary': 'We walked'}"),
            Map.entry("PUT /sessions/{GameSession}", "{'title': 'The road', 'summary': 'We ran'}"),
            Map.entry("PUT /session-zero", "{'tone': 'Grim', 'version': 0}"),
            Map.entry("POST /session-zero/accept", "{'version': 1}"));

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwt;
    @Autowired private JsonMapper json;
    @Autowired private NotificationQueue notifications;
    @Autowired private ApplicationEvents events;
    @Autowired @Qualifier("requestMappingHandlerMapping") private RequestMappingHandlerMapping mappings;

    private final Map<Long, String> sequences = new TreeMap<>();
    private final Set<String> leaks = new TreeSet<>();
    private byte[] png;

    /** Runs the campaign that the others look at. */
    private String gm;
    private String player;
    /** Runs a campaign of their own, just like it. */
    private String outsider;

    @BeforeEach
    void setUp() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png", out);
        png = out.toByteArray();

        long first = FIRST_ID;
        for (String sequence : jdbc.queryForList("select sequencename from pg_sequences where schemaname = current_schema() order by 1", String.class)) {
            jdbc.queryForObject("select setval(?, greatest(?, (select coalesce(last_value, 1) from pg_sequences "
                    + "where schemaname = current_schema() and sequencename = ?)))", Long.class, sequence, first, sequence);
            sequences.put(first, sequence);
            first += 10_000;
        }
        gm = user("gm");
        player = user("player");
        outsider = user("outsider");
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from campaign where owner_id in (select id from app_user where username like 'every-address-%')");
        jdbc.update("delete from app_user where username like 'every-address-%'");
    }

    // --- The tests ---

    @Test
    void noAnswer_hasADatabaseId() throws Exception {
        Table open = table(gm, "PUBLIC", null);
        Table secret = table(gm, "GM_ONLY", open);

        List<String> broken = new ArrayList<>();
        for (Address address : campaignAddresses()) {
            if (address.method.equals("GET")) {
                for (String reader : List.of(gm, player)) {
                    for (Table table : List.of(open, secret)) {
                        note(broken, address, call(reader, address, table::id), reader.equals(player) ? Set.of(200, 403, 404) : Set.of(200));
                    }
                }
            }
        }
        for (Address address : addresses()) {
            if (!address.isCampaign() && address.method.equals("GET")) {
                call(gm, address, name -> MISSING);
            }
        }

        // Then everything that changes something, and what takes things away after that.
        List<String> late = List.of("POST /schedule/polls/{SchedulePoll}/options/{SchedulePollOption}/pick",
                "POST /loot/treasures/{LootTreasure}/give-out", "POST /live/end", "PUT /status", "POST /transfer");
        List<Address> changes = campaignAddresses().stream().filter(address -> !address.method.equals("GET"))
                .sorted(Comparator.comparing((Address address) -> address.method.equals("DELETE") ? 100 - address.path.length() / 10
                        : late.indexOf(address.name())).thenComparing(address -> -address.path.length()))
                .toList();
        for (Address address : changes) {
            // GMs don't claim characters, they hand them out. And in the end the campaign is the player's.
            String who = address.path.endsWith("/claim") || address.name().equals("DELETE ") ? player : gm;
            // 409: that was done already. 404: an earlier one deleted it.
            note(broken, address, call(who, address, open::id),
                    address.method.equals("DELETE") ? Set.of(200, 204, 404, 409) : Set.of(200, 201, 204, 409));
        }
        notifications.await();
        for (String reader : List.of(gm, player)) {
            scan("notifications of " + reader, send(reader, "GET", "/api/v1/users/me/notifications", null, false).getContentAsString());
        }
        events.stream(LiveDelivery.class).forEach(delivery ->
                scan("live event " + delivery.event().type(), json.writeValueAsString(delivery.event())));

        assertThat(broken).as("these need another example in BODIES, or are broken").isEmpty();
        assertThat(leaks).as("database ids that left the server").isEmpty();
    }

    @Test
    void anOutsider_cantTellACampaignFromNothing() throws Exception {
        Table theirs = table(gm, "PUBLIC", null);
        List<String> wrong = new ArrayList<>();
        for (Address address : campaignAddresses()) {
            Answer real = call(outsider, address, theirs::id);
            Answer nothing = call(outsider, address, name -> name.equals("campaign") ? MISSING : theirs.id(name));
            if (real.status != 404 || !real.equals(nothing)) {
                wrong.add(address.name() + ": " + real + " but for nothing " + nothing);
            }
        }
        assertThat(wrong).isEmpty();
        assertThat(leaks).isEmpty();
    }

    /** As the GM of another campaign, who may do everything there. */
    @Test
    void someoneElsesThings_areNothing_inMyOwnCampaign() throws Exception {
        Table theirs = table(gm, "PUBLIC", null);
        Table mine = table(outsider, "PUBLIC", null);
        List<String> told = told(outsider, mine, theirs, name -> !name.equals("campaign"), true);
        // Some of it is only looked at while no live session runs.
        send(outsider, "POST", "/api/v1/campaigns/" + mine.id("campaign") + "/live/end", null, false);
        told.addAll(told(outsider, mine, theirs, name -> !name.equals("campaign"), true));
        assertThat(told).isEmpty();
        assertThat(leaks).isEmpty();
    }

    @Test
    void whatIsHidden_isNothing_toAPlayer() throws Exception {
        Table open = table(gm, "PUBLIC", null);
        Table secret = table(gm, "GM_ONLY", open);
        assertThat(told(player, open, secret, CAN_BE_HIDDEN::contains, false)).isEmpty();
        assertThat(leaks).isEmpty();
    }

    @Test
    void withoutSigningIn_nothingAnswers() throws Exception {
        List<String> open = new ArrayList<>();
        for (Address address : addresses()) {
            if (!PUBLIC.contains(address.method + " " + address.path) && call(null, address, name -> MISSING).status != 401) {
                open.add(address.method + " " + address.path);
            }
        }
        assertThat(open).isEmpty();
    }

    // --- Comparing ---

    /**
     * Puts one id of {@code other} at a time into requests that are otherwise about {@code own}, in the address and
     * in the body, and reports where the answer isn't the one for an id that doesn't exist.
     */
    private List<String> told(String who, Table own, Table other, Predicate<String> which, boolean mayDoAll) throws Exception {
        List<String> told = new ArrayList<>();
        for (Address address : campaignAddresses()) {
            Set<String> names = new TreeSet<>(placeholders(address.path));
            names.addAll(placeholders(address.body() == null ? "" : address.body()));
            for (String name : names) {
                if (!which.test(name) || own.id(name).equals(other.id(name))) {
                    continue;
                }
                Answer real = call(who, address, key -> key.equals(name) ? other.id(key) : own.id(key));
                Answer nothing = call(who, address, key -> key.equals(name) ? MISSING : own.id(key));
                if (name.equals("Username")) { // which they typed themselves
                    real = new Answer(real.status, real.body.replace(other.id(name), MISSING));
                }
                boolean inPath = placeholders(address.path).contains(name);
                if (!real.equals(nothing) || real.status >= 500 || mayDoAll && inPath && real.status < 400 && !address.method.equals("DELETE")) {
                    told.add(address.name() + " with another " + name + ": " + real + " but for nothing " + nothing);
                }
            }
        }
        return told;
    }

    private static void note(List<String> broken, Address address, Answer answer, Set<Integer> fine) {
        if (!fine.contains(answer.status)) {
            broken.add(address.name() + ": " + answer);
        }
    }

    private record Answer(int status, String body) {
        @Override
        public String toString() {
            return status + " " + (body.length() > 160 ? body.substring(0, 160) + "..." : body);
        }
    }

    // --- Addresses ---

    /** {@code path}: with the kind of thing instead of the variable's name, as /npcs/{Npc}. */
    private record Address(String method, String path, boolean hasBody, boolean multipart) {

        boolean isCampaign() {
            return path.startsWith(CAMPAIGN);
        }

        String name() {
            return method + " " + (isCampaign() ? path.substring(CAMPAIGN.length()) : path);
        }

        String body() {
            return isCampaign() ? BODIES.get(name()) : null;
        }
    }

    private List<Address> campaignAddresses() {
        List<Address> found = addresses().stream().filter(Address::isCampaign).toList();
        assertThat(found).hasSizeGreaterThan(120);
        assertThat(found.stream().filter(address -> address.hasBody && address.body() == null).map(Address::name))
                .as("add an example of the body to BODIES").isEmpty();
        return found;
    }

    private List<Address> addresses() {
        List<Address> found = new ArrayList<>();
        mappings.getHandlerMethods().forEach((info, handler) -> {
            if (!handler.getBeanType().getName().startsWith("com.seanfulton.")) {
                return;
            }
            boolean multipart = info.getConsumesCondition().getExpressions().stream()
                    .anyMatch(type -> type.getMediaType().equals(MediaType.MULTIPART_FORM_DATA));
            boolean body = Arrays.stream(handler.getMethodParameters()).anyMatch(p -> p.hasParameterAnnotation(RequestBody.class));
            for (String pattern : info.getPatternValues()) {
                String path = byKind(pattern, handler);
                info.getMethodsCondition().getMethods().forEach(method -> found.add(new Address(method.name(), path, body, multipart)));
            }
        });
        found.sort(Comparator.comparing(Address::path).thenComparing(Address::method));
        return found;
    }

    private static String byKind(String pattern, HandlerMethod handler) {
        String path = pattern;
        for (MethodParameter parameter : handler.getMethodParameters()) {
            if (!parameter.hasParameterAnnotation(PathVariable.class)) {
                continue;
            }
            String variable = parameter.getParameter().getName();
            PublicId id = parameter.getParameterAnnotation(PublicId.class);
            String kind = id != null ? id.value().getSimpleName() : switch (variable) {
                case "username" -> "Username";
                case "itemId" -> "Deleted";
                case "imageId" -> "HandoutImage";
                default -> variable;
            };
            if (kind.equals("Campaign")) {
                kind = "campaign";
            } else if (kind.equals("TokenImage") && !pattern.contains("/tokens/")) {
                kind = pattern.contains("/npcs/") ? "NpcImage" : "CharacterImage";
            }
            path = path.replace("{" + variable + "}", "{" + kind + "}");
        }
        return path;
    }

    private static List<String> placeholders(String text) {
        return PLACEHOLDER.matcher(text).results().map(match -> match.group(1)).filter(name -> !name.equals("Year")).toList();
    }

    private static String fill(String text, Function<String, String> ids) {
        return PLACEHOLDER.matcher(text).replaceAll(match -> Matcher.quoteReplacement(
                match.group(1).equals("Year") ? match.group() : ids.apply(match.group(1))));
    }

    private Answer call(String who, Address address, Function<String, String> ids) throws Exception {
        String url = fill(address.path, ids) + (address.path.endsWith("/search") ? "?q=the" : "");
        String body = address.body() == null ? address.hasBody ? "{}" : null : fill(address.body(), ids);
        if (address.path.endsWith("/tokens/image")) {
            url += "?tokenIds=" + ids.apply("MapToken");
        }
        if (address.name().equals("POST /maps")) {
            url += "?locationId=" + ids.apply("Location");
        }
        MockHttpServletResponse response = send(who, address.method, url, body, address.multipart);
        String text = isText(response) ? response.getContentAsString() : "(a file)";
        for (String header : response.getHeaderNames()) {
            scan(address.name() + " header " + header, String.join(" ", response.getHeaders(header)));
        }
        scan(address.name(), text);
        return new Answer(response.getStatus(), text);
    }

    private static boolean isText(MockHttpServletResponse response) {
        String type = response.getContentType();
        return type == null || type.contains("json") || type.startsWith("text/");
    }

    private MockHttpServletResponse send(String who, String method, String url, String body, boolean multipart) throws Exception {
        MockHttpServletRequestBuilder request;
        if (multipart) {
            var upload = MockMvcRequestBuilders.multipart(HttpMethod.valueOf(method), url);
            upload.file(new MockMultipartFile("file", "picture.png", "image/png", png));
            upload.param("title", "Letter");
            request = null;
            if (who != null) {
                upload.header("Authorization", "Bearer " + jwt.generateToken(who));
            }
            return mvc.perform(upload).andReturn().getResponse();
        }
        request = MockMvcRequestBuilders.request(HttpMethod.valueOf(method), url);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body.replace('\'', '"').replace("{Year}", String.valueOf(Year.now().getValue() + 1)));
        }
        if (who != null) {
            request.header("Authorization", "Bearer " + jwt.generateToken(who));
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    private void scan(String where, String text) {
        DATABASE_ID.matcher(text).results().forEach(match -> {
            long id = Long.parseLong(match.group());
            String sequence = sequences.entrySet().stream().filter(entry -> entry.getKey() <= id).reduce((a, b) -> b).map(Map.Entry::getValue).orElse("?");
            leaks.add(where + ": " + id + " of " + sequence + " in ..."
                    + text.substring(Math.max(0, match.start() - 40), Math.min(text.length(), match.end() + 10)));
        });
    }

    // --- A campaign with one of everything ---

    private record Table(Map<String, String> ids) {
        String id(String name) {
            String id = ids.get(name);
            if (id == null) {
                throw new AssertionError("no " + name + " yet: make one in furnish");
            }
            return id;
        }
    }

    /** One of everything, in a new campaign or, hidden, next to what is in {@code beside}. */
    private Table table(String owner, String visibility, Table beside) throws Exception {
        Map<String, String> ids = new HashMap<>();
        if (beside == null) {
            ids.put("campaign", made(owner, "POST", "/api/v1/campaigns", "{'name': 'The table'}", "$.id"));
            String guest = owner.equals(gm) ? player : user("guest");
            jdbc.update("insert into campaign_member (campaign_id, user_id, role) select c.id, u.id, 'PLAYER' from campaign c, app_user u "
                    + "where c.public_id = ? and u.username = ?", ids.get("campaign"), guest);
            ids.put("Username", guest);
        } else {
            ids.putAll(beside.ids);
        }
        furnish(owner, visibility, beside != null, ids);
        return new Table(ids);
    }

    private void furnish(String owner, String visibility, boolean hidden, Map<String, String> ids) throws Exception {
        String base = "/api/v1/campaigns/" + ids.get("campaign");
        String seen = "'visibility': '" + visibility + "'";
        ids.put("Location", made(owner, "POST", base + "/locations", "{'name': 'The inn', " + seen + "}", "$.id"));
        ids.put("Npc", made(owner, "POST", base + "/npcs", "{'name': 'The host', 'locationId': '" + ids.get("Location") + "', " + seen + "}", "$.id"));
        ids.put("NpcImage", made(owner, "PUT", base + "/npcs/" + ids.get("Npc") + "/image", null, "$.imageId"));
        ids.put("Quest", made(owner, "POST", base + "/quests", "{'title': 'The key', 'giverNpcId': '" + ids.get("Npc") + "', " + seen + "}", "$.id"));
        ids.put("GameSession", made(owner, "POST", base + "/sessions", "{'title': 'The start', 'summary': 'Once', " + seen + "}", "$.id"));
        ids.put("JournalEntry", made(owner, "POST", base + "/journal", "{'title': 'The diary', 'body': 'Dear', 'shared': " + !hidden + "}", "$.id"));
        ids.put("CampaignInvite", made(owner, "POST", base + "/invites", "{'role': 'PLAYER'}", "$.id"));
        String gone = made(owner, "POST", base + "/npcs", "{'name': 'The ghost'}", "$.id");
        send(owner, "DELETE", base + "/npcs/" + gone, null, false);
        ids.put("Deleted", made(owner, "GET", base + "/deleted", null, "$[0].id"));

        String handout = send(owner, "POST", base + "/handouts", null, true).getContentAsString();
        scan("a new handout", handout);
        ids.put("Handout", JsonPath.read(handout, "$.id"));
        ids.put("HandoutImage", JsonPath.read(handout, "$.imageId"));
        if (!hidden) {
            made(owner, "PUT", base + "/handouts/" + ids.get("Handout") + "/readers", "{'everyone': true}", "$.id");
            ids.put("SheetTemplate", made(owner, "GET", base + "/sheet-templates", null, "$[?(@.name =~ /.*5th.*/)].id"));
            ids.put("PlayerCharacter", made(owner, "POST", base + "/characters",
                    "{'name': 'Nyx', 'level': 1, 'sheetTemplateId': '" + ids.get("SheetTemplate") + "'}", "$.id"));
            String hero = base + "/characters/" + ids.get("PlayerCharacter");
            ids.put("Version", made(owner, "GET", hero + "/sheet", null, "$.template.version"));
            ids.put("CharacterImage", made(owner, "PUT", hero + "/image", null, "$.imageId"));
            ids.put("LootCurrency", made(owner, "POST", base + "/loot/currencies", "{'name': 'Shillings'}", "$.currencies[-1:].id"));
            ids.put("SafetyTopic", made(owner, "POST", base + "/safety", "{'kind': 'LINE', 'text': 'Rats'}", "$.id"));
            ids.put("ScheduledSession", made(owner, "POST", base + "/schedule/sessions",
                    "{'title': 'Soon', 'startsAt': '{Year}-01-02T18:00:00Z', 'durationMinutes': 180}", "$.id"));
            String poll = "{'title': 'When', 'dates': ['{Year}-02-01T18:00:00Z', '{Year}-02-02T18:00:00Z'], 'durationMinutes': 180}";
            ids.put("SchedulePoll", made(owner, "POST", base + "/schedule/polls", poll, "$.id"));
            ids.put("SchedulePollOption", made(owner, "GET", base + "/schedule", null, "$.polls[0].options[0].id"));
            send(owner, "PUT", base + "/advancement/mode", "{'mode': 'XP'}", false);
            ids.put("AdvancementAward", made(owner, "POST", base + "/advancement/awards",
                    "{'kind': 'XP', 'amount': 10, 'split': false, 'characters': [{'characterId': '" + ids.get("PlayerCharacter") + "'}]}", "$.awards[0].id"));
            ids.put("rest", "short");
            ids.put("tap", "tttttttttttt");
        }

        ids.put("LootTreasure", made(owner, "POST", base + "/loot/treasures", "{'name': 'The chest'}", "$.treasures[-1:].id"));
        ids.put("LootItem", made(owner, "POST", base + "/loot/items",
                "{'holder': {'treasureId': '" + ids.get("LootTreasure") + "'}, 'name': 'The gem', 'quantity': 3}", "$.treasures[-1:].items[0].id"));

        ids.put("CampaignMap", made(owner, "POST", base + "/maps", null, "$.id"));
        String map = base + "/maps/" + ids.get("CampaignMap");
        String token = made(owner, "POST", map + "/tokens", "{'kind': 'ENEMY', 'name': 'The wolf', 'count': 2, 'x': 0.3, 'y': 0.3, 'hp': 5, 'maxHp': 9, 'hidden': "
                + hidden + "}", "$[0].id");
        ids.put("MapToken", token);
        String withImage = send(owner, "PUT", map + "/tokens/image?tokenIds=" + token, null, true).getContentAsString();
        scan("a token's picture", withImage);
        ids.put("TokenImage", JsonPath.read(withImage, "$[0].imageId"));
        ids.put("TokenGroup", made(owner, "POST", map + "/token-groups", "{'tokenIds': ['" + token + "'], 'name': 'The pack'}", "$[0].groupId"));
        if (!hidden) {
            made(owner, "POST", base + "/live", "{'gameSessionId': '" + ids.get("GameSession") + "'}", "$.session.id");
            made(owner, "PUT", base + "/live/map", "{'mapId': '" + ids.get("CampaignMap") + "'}", "$.id");
            made(owner, "POST", base + "/screen", "{}", "$.code");
            made(owner, "POST", base + "/live/messages", "{'text': '@" + ids.get("Username") + " look at the map'}", "$.id");
        }
    }

    /** Sends it (a picture if there is no text to send) and picks something from the answer, which has to be good. */
    private String made(String who, String method, String url, String body, String pick) throws Exception {
        MockHttpServletResponse response = send(who, method, url, body, body == null && !method.equals("GET"));
        String text = response.getContentAsString();
        assertThat(response.getStatus()).as(method + " " + url + ": " + text).isBetween(200, 299);
        scan(method + " " + url, text);
        Object found = JsonPath.read(text, pick);
        if (found instanceof List<?> list) {
            assertThat(list).as(pick + " in " + text).isNotEmpty();
            found = list.getFirst();
        }
        return String.valueOf(found);
    }

    private String user(String name) {
        String username = "every-address-" + name;
        jdbc.update("insert into app_user (username, email, password_hash, display_name, enabled, created_at) values (?, ?, 'x', ?, true, now())",
                username, username + "@example.test", name);
        return username;
    }
}
