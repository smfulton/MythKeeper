package com.seanfulton.MythKeeper.campaign.search.repository;

import java.util.List;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.search.dto.SearchResultKind;

import lombok.RequiredArgsConstructor;

/**
 * One SQL query across a campaign's sessions, quests, NPCs, locations and characters.
 *
 * A row matches when either
 *   - Postgres full-text search finds every word (English stemming, so "goblins" finds "goblin"), or
 *   - every word appears somewhere as plain text (so "glass" finds "Glasstaff").
 * Ranking: exact title, then titles starting with the query, then titles containing every
 * word, then full-text relevance. When gm is false, GM_ONLY rows and GM notes are left out entirely:
 * they are neither searched nor returned.
 */
@Repository
@RequiredArgsConstructor
public class CampaignSearchRepository {

    /** Raw row: the service turns body into a snippet. */
    public record Hit(
            SearchResultKind kind,
            String id,
            String title,
            String detail,
            String body,
            Visibility visibility,
            boolean titleMatch
    ) {}

    private static final String SQL = """
            WITH docs AS (
                SELECT 'SESSION' AS kind, s.public_id,
                       'Session ' || s.session_number || ': ' || s.title AS title,
                       s.played_on::text AS detail,
                       concat_ws(E'\\n', s.summary, CASE WHEN :gm THEN s.gm_notes END) AS body,
                       s.visibility
                FROM game_session s
                WHERE s.campaign_id = :campaignId AND (:gm OR s.visibility = 'PUBLIC')

                UNION ALL
                SELECT 'QUEST', q.public_id, q.title, q.status,
                       concat_ws(E'\\n', q.reward, q.description, CASE WHEN :gm THEN q.gm_notes END),
                       q.visibility
                FROM quest q
                WHERE q.campaign_id = :campaignId AND (:gm OR q.visibility = 'PUBLIC')

                UNION ALL
                SELECT 'NPC', n.public_id, n.name, n.title,
                       concat_ws(E'\\n', n.title, n.description, CASE WHEN :gm THEN n.gm_notes END),
                       n.visibility
                FROM npc n
                WHERE n.campaign_id = :campaignId AND (:gm OR n.visibility = 'PUBLIC')

                UNION ALL
                SELECT 'LOCATION', l.public_id, l.name, l.type,
                       concat_ws(E'\\n', l.description, CASE WHEN :gm THEN l.gm_notes END),
                       l.visibility
                FROM location l
                WHERE l.campaign_id = :campaignId AND (:gm OR l.visibility = 'PUBLIC')

                UNION ALL
                SELECT 'CHARACTER', c.public_id, c.name,
                       concat_ws(' ', 'Level ' || c.level, c.race, c.class_name),
                       concat_ws(E'\\n', c.race, c.class_name, c.description),
                       'PUBLIC'
                FROM player_character c
                WHERE c.campaign_id = :campaignId
            ),
            matched AS (
                SELECT d.*,
                       to_tsvector('english', d.title || ' ' || coalesce(d.body, '')) AS doc,
                       d.title ILIKE ALL (:patterns) AS title_match,
                       lower(d.title) = lower(:query) AS title_exact,
                       d.title ILIKE :prefix AS title_prefix
                FROM docs d
            )
            SELECT kind, public_id, title, detail, body, visibility, title_match,
                   ts_rank(doc, websearch_to_tsquery('english', :query)) AS rank
            FROM matched
            WHERE doc @@ websearch_to_tsquery('english', :query)
               OR (title || ' ' || coalesce(body, '')) ILIKE ALL (:patterns)
            ORDER BY title_exact DESC, title_prefix DESC, title_match DESC, rank DESC, title
            LIMIT :limit
            """;

    private final NamedParameterJdbcTemplate jdbc;

    /**
     * @param terms the query's words, used for the plain-text match (each must appear)
     * @param gm    true for OWNER/DM: include GM_ONLY rows and GM notes
     */
    public List<Hit> search(Long campaignId, String query, List<String> terms, boolean gm, int limit) {
        String[] patterns = terms.stream().map(term -> "%" + escapeLike(term) + "%").toArray(String[]::new);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("campaignId", campaignId)
                .addValue("query", query)
                .addValue("patterns", patterns)
                .addValue("prefix", escapeLike(query) + "%")
                .addValue("gm", gm)
                .addValue("limit", limit);

        return jdbc.query(SQL, params, (rs, rowNum) -> new Hit(
                SearchResultKind.valueOf(rs.getString("kind")),
                rs.getString("public_id"),
                rs.getString("title"),
                rs.getString("detail"),
                rs.getString("body"),
                Visibility.valueOf(rs.getString("visibility")),
                rs.getBoolean("title_match")
        ));
    }

    /** ILIKE treats % and _ as wildcards; the user's text should match literally. */
    static String escapeLike(String term) {
        return term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
