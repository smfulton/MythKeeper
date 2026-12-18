package com.seanfulton.MythKeeper.campaign.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.search.dto.SearchResult;
import com.seanfulton.MythKeeper.campaign.search.dto.SearchResultKind;
import com.seanfulton.MythKeeper.campaign.search.repository.CampaignSearchRepository;
import com.seanfulton.MythKeeper.campaign.search.repository.CampaignSearchRepository.Hit;
import com.seanfulton.MythKeeper.campaign.search.service.CampaignSearchService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;

@ExtendWith(MockitoExtension.class)
class CampaignSearchServiceTest {

    @Mock
    private CampaignSearchRepository repository;

    @InjectMocks
    private CampaignSearchService service;

    private Campaign campaign;

    @BeforeEach
    void setUp() {
        campaign = new Campaign();
        campaign.setId(10L);
        campaign.setPublicId("p" + campaign.getId());
    }

    @Test
    void player_searchesWithoutGmContent_dm_andOwnerWithIt() {
        when(repository.search(anyLong(), anyString(), anyList(), anyBoolean(), anyInt())).thenReturn(List.of());

        service.search("goblin", new CampaignAccess(campaign, CampaignRole.PLAYER));
        verify(repository).search(eq(10L), eq("goblin"), eq(List.of("goblin")), eq(false), anyInt());

        service.search("goblin", new CampaignAccess(campaign, CampaignRole.DM));
        service.search("goblin", new CampaignAccess(campaign, CampaignRole.OWNER));
        verify(repository, org.mockito.Mockito.times(2)).search(eq(10L), eq("goblin"), anyList(), eq(true), anyInt());
    }

    @Test
    void query_isTrimmedAndSpacesCollapsed_andSplitIntoTerms() {
        when(repository.search(anyLong(), anyString(), anyList(), anyBoolean(), anyInt())).thenReturn(List.of());

        service.search("   red    \"brand\"  -ruffians ", new CampaignAccess(campaign, CampaignRole.DM));

        verify(repository).search(eq(10L), eq("red \"brand\" -ruffians"), eq(List.of("red", "brand", "ruffians")),
                eq(true), anyInt());
    }

    @Test
    void tooShortOrTooLong_isBadRequest_withoutQuerying() {
        CampaignAccess access = new CampaignAccess(campaign, CampaignRole.DM);

        assertThrows(BadRequestException.class, () -> service.search(" a ", access));
        assertThrows(BadRequestException.class, () -> service.search(null, access));
        assertThrows(BadRequestException.class, () -> service.search("x".repeat(101), access));
        verify(repository, never()).search(anyLong(), anyString(), anyList(), anyBoolean(), anyInt());
    }

    @Test
    void result_carriesHitFields_andShortBodyIsTheWholeSnippet() {
        when(repository.search(anyLong(), anyString(), anyList(), anyBoolean(), anyInt())).thenReturn(List.of(
                new Hit(SearchResultKind.NPC, "p5", "Glasstaff", "Wizard", "Leader of\nthe Redbrands.",
                        Visibility.GM_ONLY, true)));

        SearchResult result = service.search("glass", new CampaignAccess(campaign, CampaignRole.DM)).get(0);

        assertEquals(SearchResultKind.NPC, result.kind());
        assertEquals("Glasstaff", result.title());
        assertEquals("Wizard", result.detail());
        assertEquals("Leader of · the Redbrands.", result.snippet());
        assertEquals(Visibility.GM_ONLY, result.visibility());
    }

    @Test
    void longBody_snippetIsCutAroundTheMatch_withEllipses() {
        String body = "Lorem ipsum dolor sit amet. ".repeat(20) + "The dragon Venomfang lairs here. "
                + "Consectetur adipiscing elit. ".repeat(20);
        when(repository.search(anyLong(), anyString(), anyList(), anyBoolean(), anyInt())).thenReturn(List.of(
                new Hit(SearchResultKind.LOCATION, "p7", "Thundertree", "SETTLEMENT", body, Visibility.PUBLIC, false)));

        String snippet = service.search("venomfang", new CampaignAccess(campaign, CampaignRole.PLAYER)).get(0).snippet();

        assertTrue(snippet.contains("Venomfang"), snippet);
        assertTrue(snippet.startsWith("…") && snippet.endsWith("…"), snippet);
        assertTrue(snippet.length() <= 162, "length " + snippet.length());
    }

    @Test
    void emptyBody_hasNoSnippet() {
        when(repository.search(anyLong(), anyString(), anyList(), anyBoolean(), anyInt())).thenReturn(List.of(
                new Hit(SearchResultKind.QUEST, "p1", "Find Gundren", "ACTIVE", "", Visibility.PUBLIC, true)));

        assertNull(service.search("gundren", new CampaignAccess(campaign, CampaignRole.PLAYER)).get(0).snippet());
    }
}
