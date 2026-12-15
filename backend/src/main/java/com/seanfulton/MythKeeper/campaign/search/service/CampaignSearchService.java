package com.seanfulton.MythKeeper.campaign.search.service;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.search.dto.SearchResult;
import com.seanfulton.MythKeeper.campaign.search.repository.CampaignSearchRepository;
import com.seanfulton.MythKeeper.campaign.search.repository.CampaignSearchRepository.Hit;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;

import lombok.RequiredArgsConstructor;

/**
 * Searches one campaign. Callers pass the {@link CampaignAccess}, so membership is
 * already checked; OWNER/DM also search GM-only items and GM notes, players don't.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignSearchService {

    public static final int MIN_QUERY_LENGTH = 2;

    public static final int MAX_QUERY_LENGTH = 100;

    static final int MAX_RESULTS = 30;

    /** Ignore extra words past this, so one request can't build a huge pattern list. */
    static final int MAX_TERMS = 8;

    static final int SNIPPET_LENGTH = 160;

    private final CampaignSearchRepository repository;

    public List<SearchResult> search(String rawQuery, CampaignAccess access) {
        String query = rawQuery == null ? "" : rawQuery.strip().replaceAll("\\s+", " ");
        if (query.length() < MIN_QUERY_LENGTH) {
            throw new BadRequestException("Search needs at least " + MIN_QUERY_LENGTH + " characters");
        }
        if (query.length() > MAX_QUERY_LENGTH) {
            throw new BadRequestException("Search must be " + MAX_QUERY_LENGTH + " characters or fewer");
        }

        List<String> terms = terms(query);
        return repository.search(access.campaign().getId(), query, terms, access.isOwnerOrDm(), MAX_RESULTS)
                .stream()
                .map(hit -> toResult(hit, terms))
                .toList();
    }

    /** Words of the query, without the quotes and minus signs that web-search syntax allows. */
    static List<String> terms(String query) {
        return Arrays.stream(query.split(" "))
                .map(word -> word.replaceAll("^[-\"]+|\"+$", ""))
                .filter(word -> !word.isBlank())
                .limit(MAX_TERMS)
                .toList();
    }

    private static SearchResult toResult(Hit hit, List<String> terms) {
        return new SearchResult(
                hit.kind(),
                hit.id(),
                hit.title(),
                hit.detail(),
                snippet(hit.body(), terms),
                hit.visibility()
        );
    }

    /**
     * About SNIPPET_LENGTH characters of the body around the first word found, on one line
     * (separate fields and paragraphs joined with " · "),
     * with "…" where text was cut. Starts at the beginning when no word appears literally
     * (a stemmed full-text match). Null for an empty body.
     */
    static String snippet(String body, List<String> terms) {
        if (body == null || body.isBlank()) {
            return null;
        }
        String text = body.strip()
                .replaceAll("\\s*\\n\\s*", " · ")
                .replaceAll("\\s+", " ");
        if (text.length() <= SNIPPET_LENGTH) {
            return text;
        }

        String lower = text.toLowerCase(Locale.ROOT);
        int hit = terms.stream()
                .mapToInt(term -> lower.indexOf(term.toLowerCase(Locale.ROOT)))
                .filter(index -> index >= 0)
                .min()
                .orElse(0);

        int start = Math.max(0, Math.min(hit - SNIPPET_LENGTH / 3, text.length() - SNIPPET_LENGTH));
        // Don't start or end mid-word.
        if (start > 0) {
            int space = text.indexOf(' ', start);
            start = space >= 0 && space < hit ? space + 1 : start;
        }
        int end = Math.min(text.length(), start + SNIPPET_LENGTH);
        if (end < text.length()) {
            int space = text.lastIndexOf(' ', end);
            end = space > start ? space : end;
        }

        return (start > 0 ? "…" : "") + text.substring(start, end) + (end < text.length() ? "…" : "");
    }
}
