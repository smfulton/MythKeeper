package com.seanfulton.MythKeeper.campaign.recent;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.seanfulton.MythKeeper.campaign.recent.RecentChange.Kind;

import lombok.RequiredArgsConstructor;

/**
 * One SQL query across what a member may see changing in a campaign. When gm is false, GM_ONLY rows are left
 * out, and handouts are only those shown to the reader. Older tables keep local times ({@code TIMESTAMP}, written
 * in the server's zone); they are read in that zone, so all compare as instants.
 */
@Repository
@RequiredArgsConstructor
public class RecentChangesRepository {

    /** {@code gmOnly}: its session log entry is hidden from players. The entry is null once deleted. */
    public record Ended(Instant at, String sessionId, Integer number, String title, boolean gmOnly) {}

    private static final String SQL = """
            SELECT * FROM (
                SELECT 'SESSION' AS kind, s.public_id, s.title, 'Session ' || s.session_number AS detail,
                       s.created_at AT TIME ZONE :zone > :since AS is_new, s.updated_at AT TIME ZONE :zone AS at
                FROM game_session s
                WHERE s.campaign_id = :campaignId AND (:gm OR s.visibility = 'PUBLIC') AND s.updated_at AT TIME ZONE :zone > :since
              UNION ALL
                SELECT 'QUEST', q.public_id, q.title, q.status,
                       q.created_at AT TIME ZONE :zone > :since, q.updated_at AT TIME ZONE :zone
                FROM quest q
                WHERE q.campaign_id = :campaignId AND (:gm OR q.visibility = 'PUBLIC') AND q.updated_at AT TIME ZONE :zone > :since
              UNION ALL
                SELECT 'NPC', n.public_id, n.name, n.title,
                       n.created_at AT TIME ZONE :zone > :since, n.updated_at AT TIME ZONE :zone
                FROM npc n
                WHERE n.campaign_id = :campaignId AND (:gm OR n.visibility = 'PUBLIC') AND n.updated_at AT TIME ZONE :zone > :since
              UNION ALL
                SELECT 'LOCATION', l.public_id, l.name, l.type,
                       l.created_at AT TIME ZONE :zone > :since, l.updated_at AT TIME ZONE :zone
                FROM location l
                WHERE l.campaign_id = :campaignId AND (:gm OR l.visibility = 'PUBLIC') AND l.updated_at AT TIME ZONE :zone > :since
              UNION ALL
                SELECT 'HANDOUT', h.public_id, h.title, NULL, TRUE, r.shown_at
                FROM handout_reader r JOIN handout h ON h.id = r.handout_id
                WHERE r.campaign_id = :campaignId AND r.user_id = :userId AND r.shown_at > :since AND NOT :gm
              UNION ALL
                SELECT 'LOOT', NULL, g.text, NULL, TRUE, g.created_at
                FROM loot_log g
                WHERE g.campaign_id = :campaignId AND g.created_at > :since
              UNION ALL
                SELECT 'AWARD', NULL,
                       string_agg(sh.character_name || ' +' || sh.amount || CASE
                           WHEN a.kind = 'XP' THEN ' XP' WHEN sh.amount = 1 THEN ' level' ELSE ' levels' END,
                           ', ' ORDER BY sh.character_name),
                       a.reason, TRUE, a.created_at
                FROM advancement_award a JOIN advancement_share sh ON sh.award_id = a.id
                WHERE a.campaign_id = :campaignId AND a.created_at > :since
                GROUP BY a.id
              UNION ALL
                SELECT 'JOURNAL', j.public_id, j.title, coalesce(nullif(u.display_name, ''), u.username),
                       j.created_at > :since, j.updated_at
                FROM journal_entry j JOIN app_user u ON u.id = j.author_id
                WHERE j.campaign_id = :campaignId AND j.shared AND j.author_id <> :userId AND j.updated_at > :since
            ) changes
            ORDER BY at DESC, kind, title
            LIMIT :limit
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public List<RecentChange> find(Long campaignId, Long userId, boolean gm, Instant since, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("campaignId", campaignId)
                .addValue("userId", userId)
                .addValue("gm", gm)
                .addValue("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
                .addValue("zone", ZoneId.systemDefault().getId())
                .addValue("limit", limit);
        return jdbc.query(SQL, params, (rs, rowNum) -> new RecentChange(
                Kind.valueOf(rs.getString("kind")),
                rs.getString("public_id"),
                rs.getString("title"),
                rs.getString("detail"),
                rs.getBoolean("is_new"),
                rs.getObject("at", OffsetDateTime.class).toInstant()));
    }

    /** When the campaign's last live session ended, and its session log entry. */
    public Optional<Ended> lastEnded(Long campaignId) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("campaignId", campaignId)
                .addValue("zone", ZoneId.systemDefault().getId());
        return jdbc.query("""
                SELECT ls.ended_at AT TIME ZONE :zone AS ended, gs.public_id, gs.session_number, gs.title, gs.visibility
                FROM live_session ls LEFT JOIN game_session gs ON gs.id = ls.game_session_id
                WHERE ls.campaign_id = :campaignId AND ls.ended_at IS NOT NULL
                ORDER BY ls.ended_at DESC LIMIT 1
                """, params, (rs, rowNum) -> new Ended(
                rs.getObject("ended", OffsetDateTime.class).toInstant(),
                rs.getString("public_id"),
                (Integer) rs.getObject("session_number"),
                rs.getString("title"),
                "GM_ONLY".equals(rs.getString("visibility")))).stream().findFirst();
    }
}
