package com.seanfulton.MythKeeper.campaign.trash;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.auth.security.CurrentUser;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.image.TokenImageService;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.entity.LocationType;
import com.seanfulton.MythKeeper.campaign.location.repository.LocationRepository;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.entity.NpcStatus;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.quest.entity.Quest;
import com.seanfulton.MythKeeper.campaign.quest.entity.QuestStatus;
import com.seanfulton.MythKeeper.campaign.quest.repository.QuestRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Recently deleted. Deleting an NPC, quest, location or session log entry keeps a copy here for {@link #KEPT} days
 * (the delete itself is unchanged, so nothing else has to skip deleted rows). A GM brings it back with its old
 * public id, so links to it work again, and what pointed at it is pointed at it again where that is still free:
 * a quest's giver, NPCs, quests and maps placed somewhere, sub-locations, journal entries about a session.
 *
 * <p>Not kept: an NPC's map tokens, its picture after a day, and a session's live chat log.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DeletedItemService {

    public static final Duration KEPT = Duration.ofDays(30);

    private static final TypeReference<Map<String, Object>> DATA = new TypeReference<>() {};

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;
    private final Clock clock;
    private final CurrentUser currentUser;
    private final UserRepository users;
    private final CampaignRepository campaigns;
    private final NpcRepository npcs;
    private final QuestRepository quests;
    private final LocationRepository locations;
    private final GameSessionRepository sessions;
    private final TokenImageService images;

    public record DeletedItemResponse(String id, String kind, String title, String detail, String deletedBy,
            Instant deletedAt, Instant keptUntil) {}

    /** {@code note}: something the GM should know, as "Session 3 was taken, so it is session 8 now"; else null. */
    public record RestoredResponse(String id, String kind, String title, String note) {}

    // --- Keeping a copy (called by the services, before they delete) ---

    public void npcDeleted(Npc npc) {
        Map<String, Object> data = base(npc.getCreatedBy(), npc.getCreatedAt());
        data.put("name", npc.getName());
        data.put("title", npc.getTitle());
        data.put("status", npc.getStatus().name());
        data.put("creatureSize", npc.getCreatureSize().name());
        data.put("location", npc.getLocation() == null ? null : npc.getLocation().getPublicId());
        data.put("description", npc.getDescription());
        data.put("gmNotes", npc.getGmNotes());
        data.put("visibility", npc.getVisibility().name());
        data.put("imageId", npc.getImage() == null ? null : npc.getImage().getId());
        data.put("givesQuests", ids("select public_id from quest where giver_npc_id = :id", npc.getId()));
        keep(npc.getCampaign(), "NPC", npc.getPublicId(), npc.getName(), data);
    }

    public void questDeleted(Quest quest) {
        Map<String, Object> data = base(quest.getCreatedBy(), quest.getCreatedAt());
        data.put("title", quest.getTitle());
        data.put("status", quest.getStatus().name());
        data.put("reward", quest.getReward());
        data.put("description", quest.getDescription());
        data.put("gmNotes", quest.getGmNotes());
        data.put("visibility", quest.getVisibility().name());
        data.put("giver", quest.getGiver() == null ? null : quest.getGiver().getPublicId());
        data.put("location", quest.getLocation() == null ? null : quest.getLocation().getPublicId());
        keep(quest.getCampaign(), "QUEST", quest.getPublicId(), quest.getTitle(), data);
    }

    /** Before its children are moved up and what was placed there is unlinked. */
    public void locationDeleted(Location location) {
        Map<String, Object> data = base(location.getCreatedBy(), location.getCreatedAt());
        data.put("name", location.getName());
        data.put("type", location.getType().name());
        data.put("description", location.getDescription());
        data.put("gmNotes", location.getGmNotes());
        data.put("visibility", location.getVisibility().name());
        data.put("parent", location.getParent() == null ? null : location.getParent().getPublicId());
        data.put("children", ids("select public_id from location where parent_id = :id", location.getId()));
        data.put("npcs", ids("select public_id from npc where location_id = :id", location.getId()));
        data.put("quests", ids("select public_id from quest where location_id = :id", location.getId()));
        data.put("maps", ids("select public_id from campaign_map where location_id = :id", location.getId()));
        keep(location.getCampaign(), "LOCATION", location.getPublicId(), location.getName(), data);
    }

    public void sessionDeleted(GameSession session) {
        Map<String, Object> data = base(session.getCreatedBy(), session.getCreatedAt());
        data.put("number", session.getSessionNumber());
        data.put("title", session.getTitle());
        data.put("playedOn", session.getPlayedOn() == null ? null : session.getPlayedOn().toString());
        data.put("summary", session.getSummary());
        data.put("gmNotes", session.getGmNotes());
        data.put("visibility", session.getVisibility().name());
        data.put("playedLive", !ids("select public_id from live_session where game_session_id = :id", session.getId()).isEmpty());
        data.put("journal", ids("select public_id from journal_entry where session_id = :id", session.getId()));
        keep(session.getCampaign(), "SESSION", session.getPublicId(),
                "Session " + session.getSessionNumber() + ": " + session.getTitle(), data);
    }

    private Map<String, Object> base(User createdBy, LocalDateTime createdAt) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("createdBy", createdBy == null ? null : createdBy.getId());
        data.put("createdAt", createdAt == null ? null : createdAt.toString());
        return data;
    }

    private void keep(Campaign campaign, String kind, String publicId, String title, Map<String, Object> data) {
        String who = currentUser.username();
        String name = who == null ? null : users.findByUsername(who)
                .map(user -> user.getDisplayName().isBlank() ? user.getUsername() : user.getDisplayName()).orElse(who);
        jdbc.update("""
                insert into deleted_item (public_id, campaign_id, kind, title, data, deleted_by, deleted_at)
                values (:publicId, :campaign, :kind, :title, cast(:data as jsonb), :by, :at)
                on conflict (public_id) do update set title = excluded.title, data = excluded.data,
                    deleted_by = excluded.deleted_by, deleted_at = excluded.deleted_at
                """, new MapSqlParameterSource()
                .addValue("publicId", publicId).addValue("campaign", campaign.getId()).addValue("kind", kind)
                .addValue("title", title.length() > 255 ? title.substring(0, 255) : title)
                .addValue("data", json.writeValueAsString(data)).addValue("by", name)
                .addValue("at", Timestamp.from(clock.instant())));
    }

    private List<String> ids(String sql, Long id) {
        return jdbc.queryForList(sql, Map.of("id", id), String.class).stream().map(String::strip).toList();
    }

    // --- The list ---

    public List<DeletedItemResponse> list(CampaignAccess access) {
        access.requireOwnerOrDm();
        return jdbc.query("""
                select public_id, kind, title, data, deleted_by, deleted_at from deleted_item
                where campaign_id = :campaign and deleted_at > :since order by deleted_at desc, id desc
                """, Map.of("campaign", access.campaign().getId(), "since", Timestamp.from(clock.instant().minus(KEPT))),
                (row, index) -> {
                    Instant at = row.getTimestamp("deleted_at").toInstant();
                    return new DeletedItemResponse(row.getString("public_id").strip(), row.getString("kind"), row.getString("title"),
                            detail(row.getString("kind"), json.readValue(row.getString("data"), DATA)),
                            row.getString("deleted_by"), at, at.plus(KEPT));
                });
    }

    /** What won't come back, said beside the item. */
    private static String detail(String kind, Map<String, Object> data) {
        return switch (kind) {
            case "NPC" -> data.get("imageId") == null ? "Its map tokens won't come back"
                    : "Its map tokens won't come back; its picture only within a day";
            case "SESSION" -> Boolean.TRUE.equals(data.get("playedLive")) ? "Its live chat log won't come back" : null;
            case "LOCATION" -> {
                int placed = size(data.get("children")) + size(data.get("npcs")) + size(data.get("quests")) + size(data.get("maps"));
                yield placed == 0 ? null : placed + (placed == 1 ? " thing was" : " things were") + " in it; they go back in";
            }
            default -> null;
        };
    }

    private static int size(Object list) {
        return list instanceof List<?> items ? items.size() : 0;
    }

    // --- Bringing back ---

    @Transactional
    public RestoredResponse restore(String publicId, CampaignAccess access) {
        access.requireOwnerOrDm();
        Campaign campaign = campaigns.lockById(access.campaign().getId()).orElseThrow();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select kind, title, data from deleted_item where public_id = :id and campaign_id = :campaign and deleted_at > :since",
                Map.of("id", publicId, "campaign", campaign.getId(), "since", Timestamp.from(clock.instant().minus(KEPT))));
        if (rows.isEmpty()) {
            throw new NotFoundException("That isn't in Recently deleted any more");
        }
        String kind = (String) rows.getFirst().get("kind");
        Map<String, Object> data = json.readValue(rows.getFirst().get("data").toString(), DATA);
        RestoredResponse restored = switch (kind) {
            case "NPC" -> restoreNpc(publicId, data, campaign);
            case "QUEST" -> restoreQuest(publicId, data, campaign);
            case "LOCATION" -> restoreLocation(publicId, data, campaign);
            case "SESSION" -> restoreSession(publicId, data, campaign);
            default -> throw new ConflictException("This can't be brought back");
        };
        jdbc.update("delete from deleted_item where public_id = :id", Map.of("id", publicId));
        return restored;
    }

    private RestoredResponse restoreNpc(String publicId, Map<String, Object> data, Campaign campaign) {
        Npc npc = new Npc();
        npc.setPublicId(publicId);
        npc.setCampaign(campaign);
        npc.setName(text(data, "name"));
        npc.setTitle(text(data, "title"));
        npc.setStatus(NpcStatus.valueOf(text(data, "status")));
        npc.setCreatureSize(CreatureSize.valueOf(text(data, "creatureSize")));
        npc.setLocation(location(data.get("location"), campaign));
        npc.setDescription(text(data, "description"));
        npc.setGmNotes(text(data, "gmNotes"));
        npc.setVisibility(Visibility.valueOf(text(data, "visibility")));
        npc.setCreatedBy(user(data));
        if (data.get("imageId") instanceof Number imageId) {
            npc.setImage(images.takeBack(imageId.longValue(), campaign));
        }
        npcs.saveAndFlush(npc);
        createdAt("npc", npc.getId(), data);
        relink("update quest set giver_npc_id = :id where giver_npc_id is null", npc.getId(), data.get("givesQuests"), campaign);
        return new RestoredResponse(publicId, "NPC", npc.getName(), null);
    }

    private RestoredResponse restoreQuest(String publicId, Map<String, Object> data, Campaign campaign) {
        Quest quest = new Quest();
        quest.setPublicId(publicId);
        quest.setCampaign(campaign);
        quest.setTitle(text(data, "title"));
        quest.setStatus(QuestStatus.valueOf(text(data, "status")));
        quest.setReward(text(data, "reward"));
        quest.setDescription(text(data, "description"));
        quest.setGmNotes(text(data, "gmNotes"));
        quest.setVisibility(Visibility.valueOf(text(data, "visibility")));
        quest.setGiver(data.get("giver") instanceof String giver
                ? npcs.findByPublicIdAndCampaign(giver, campaign).orElse(null) : null);
        quest.setLocation(location(data.get("location"), campaign));
        quest.setCreatedBy(user(data));
        quests.saveAndFlush(quest);
        createdAt("quest", quest.getId(), data);
        return new RestoredResponse(publicId, "QUEST", quest.getTitle(), null);
    }

    private RestoredResponse restoreLocation(String publicId, Map<String, Object> data, Campaign campaign) {
        Location location = new Location();
        location.setPublicId(publicId);
        location.setCampaign(campaign);
        location.setName(text(data, "name"));
        location.setType(LocationType.valueOf(text(data, "type")));
        location.setDescription(text(data, "description"));
        location.setGmNotes(text(data, "gmNotes"));
        location.setVisibility(Visibility.valueOf(text(data, "visibility")));
        location.setParent(location(data.get("parent"), campaign));
        location.setCreatedBy(user(data));
        locations.saveAndFlush(location);
        createdAt("location", location.getId(), data);
        // Its children were moved up to its parent: those still there move back.
        relink("update location set parent_id = :id where parent_id is not distinct from :parent and id <> :id",
                location.getId(), data.get("children"), campaign,
                location.getParent() == null ? null : location.getParent().getId());
        relink("update npc set location_id = :id where location_id is null", location.getId(), data.get("npcs"), campaign);
        relink("update quest set location_id = :id where location_id is null", location.getId(), data.get("quests"), campaign);
        relink("update campaign_map set location_id = :id where location_id is null", location.getId(), data.get("maps"), campaign);
        return new RestoredResponse(publicId, "LOCATION", location.getName(), null);
    }

    private RestoredResponse restoreSession(String publicId, Map<String, Object> data, Campaign campaign) {
        int wanted = ((Number) data.get("number")).intValue();
        boolean taken = sessions.existsByCampaignAndSessionNumber(campaign, wanted);
        int number = taken ? sessions.findMaxSessionNumber(campaign) + 1 : wanted;
        GameSession session = new GameSession();
        session.setPublicId(publicId);
        session.setCampaign(campaign);
        session.setSessionNumber(number);
        session.setTitle(text(data, "title"));
        session.setPlayedOn(data.get("playedOn") instanceof String day ? LocalDate.parse(day) : null);
        session.setSummary(text(data, "summary"));
        session.setGmNotes(text(data, "gmNotes"));
        session.setVisibility(Visibility.valueOf(text(data, "visibility")));
        session.setCreatedBy(user(data));
        sessions.saveAndFlush(session);
        createdAt("game_session", session.getId(), data);
        relink("update journal_entry set session_id = :id where session_id is null", session.getId(), data.get("journal"), campaign);
        return new RestoredResponse(publicId, "SESSION", "Session " + number + ": " + session.getTitle(),
                taken ? "Session " + wanted + " was taken, so it is session " + number + " now." : null);
    }

    private Location location(Object publicId, Campaign campaign) {
        return publicId instanceof String id
                ? locations.findByPublicIdAndCampaign(id, campaign).orElse(null)
                : null;
    }

    private User user(Map<String, Object> data) {
        return data.get("createdBy") instanceof Number id ? users.findById(id.longValue()).orElse(null) : null;
    }

    /** Keeps when it was first made, so it doesn't show up as new. */
    private void createdAt(String table, Long id, Map<String, Object> data) {
        if (data.get("createdAt") instanceof String at) {
            jdbc.update("update " + table + " set created_at = :at where id = :id",
                    Map.of("at", Timestamp.valueOf(LocalDateTime.parse(at)), "id", id));
        }
    }

    /** {@code sql} with {@code :id} the restored row's, limited to the listed public ids of this campaign. */
    private void relink(String sql, Long id, Object publicIds, Campaign campaign) {
        relink(sql, id, publicIds, campaign, null);
    }

    private void relink(String sql, Long id, Object publicIds, Campaign campaign, Long parent) {
        if (!(publicIds instanceof List<?> list) || list.isEmpty()) {
            return;
        }
        List<String> listed = new ArrayList<>();
        list.forEach(item -> listed.add(String.valueOf(item)));
        jdbc.update(sql + " and public_id in (:listed) and campaign_id = :campaign", new MapSqlParameterSource()
                .addValue("id", id).addValue("listed", listed).addValue("campaign", campaign.getId())
                .addValue("parent", parent, java.sql.Types.BIGINT));
    }

    private static String text(Map<String, Object> data, String key) {
        return data.get(key) instanceof String text ? text : null;
    }

    // --- For good ---

    @Transactional
    public void purge(String publicId, CampaignAccess access) {
        access.requireOwnerOrDm();
        int deleted = jdbc.update("delete from deleted_item where public_id = :id and campaign_id = :campaign",
                Map.of("id", publicId, "campaign", access.campaign().getId()));
        if (deleted == 0) {
            throw new NotFoundException("That isn't in Recently deleted any more");
        }
    }

    /** Nightly: what was deleted over 30 days ago goes for good. */
    @Scheduled(cron = "${app.deleted-items.cleanup-cron:0 50 3 * * *}")
    @Transactional
    public void deleteOld() {
        int deleted = jdbc.update("delete from deleted_item where deleted_at < :before",
                Map.of("before", Timestamp.from(clock.instant().minus(KEPT))));
        if (deleted > 0) {
            log.info("Deleted {} items kept in Recently deleted", deleted);
        }
    }
}
