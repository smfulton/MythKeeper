package com.seanfulton.MythKeeper.campaign;

import static com.seanfulton.MythKeeper.campaign.TestData.campaign;
import static com.seanfulton.MythKeeper.campaign.TestData.user;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.seanfulton.MythKeeper.campaign.trash.DeletedItemService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveSessionRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.session.dto.GameSessionRequest;
import com.seanfulton.MythKeeper.campaign.session.dto.GameSessionResponse;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.campaign.session.service.GameSessionService;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

@ExtendWith(MockitoExtension.class)
class GameSessionServiceTest {

    @Mock
    private GameSessionRepository repository;

    @Mock
    private LiveSessionRepository liveSessionRepository;

    @Mock
    private EntityManager entityManager;

    @Mock
    private DeletedItemService deletedItems;

    @InjectMocks
    private GameSessionService service;

    private User owner;
    private Campaign campaign;
    private CampaignAccess asOwner;
    private CampaignAccess asDm;
    private CampaignAccess asPlayer;

    @BeforeEach
    void setUp() {
        owner = user(1L, "owner");
        campaign = campaign(10L, owner);
        asOwner = new CampaignAccess(campaign, CampaignRole.OWNER);
        asDm = new CampaignAccess(campaign, CampaignRole.DM);
        asPlayer = new CampaignAccess(campaign, CampaignRole.PLAYER);
    }

    // --- Visibility rule ---

    @Test
    void visibility_publicForEveryone_gmOnlyForOwnerAndDm() {
        for (CampaignRole role : CampaignRole.values()) {
            assertTrue(Visibility.PUBLIC.isVisibleTo(role));
        }
        assertTrue(Visibility.GM_ONLY.isVisibleTo(CampaignRole.OWNER));
        assertTrue(Visibility.GM_ONLY.isVisibleTo(CampaignRole.DM));
        assertFalse(Visibility.GM_ONLY.isVisibleTo(CampaignRole.PLAYER));
    }

    // --- Reading ---

    @Test
    void list_asPlayer_queriesPublicOnly_andHidesGmNotes() {
        GameSession session = session(5L, 1, Visibility.PUBLIC);
        when(repository.findByCampaignAndVisibilityOrderBySessionNumberDesc(campaign, Visibility.PUBLIC))
                .thenReturn(List.of(session));

        List<GameSessionResponse> result = service.getSessions(asPlayer);

        assertEquals(1, result.size());
        assertNull(result.get(0).getGmNotes());
        assertFalse(result.get(0).isEditable());
        verify(repository, never()).findByCampaignOrderBySessionNumberDesc(any());
    }

    @Test
    void list_asDm_seesAll_withGmNotes() {
        when(repository.findByCampaignOrderBySessionNumberDesc(campaign))
                .thenReturn(List.of(session(6L, 2, Visibility.GM_ONLY), session(5L, 1, Visibility.PUBLIC)));

        List<GameSessionResponse> result = service.getSessions(asDm);

        assertEquals(2, result.size());
        assertEquals("secret", result.get(0).getGmNotes());
        assertTrue(result.get(0).isEditable());
    }

    @Test
    void get_gmOnlySession_asPlayer_isNotFound() {
        when(repository.findByIdAndCampaign(6L, campaign))
                .thenReturn(Optional.of(session(6L, 2, Visibility.GM_ONLY)));

        assertThrows(NotFoundException.class, () -> service.getSession(6L, asPlayer));
    }

    @Test
    void get_fromAnotherCampaign_isNotFound() {
        when(repository.findByIdAndCampaign(99L, campaign)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.getSession(99L, asOwner));
    }

    @Test
    void get_withDeletedAuthor_mapsNullAuthor() {
        GameSession session = session(5L, 1, Visibility.PUBLIC);
        session.setCreatedBy(null);
        when(repository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(session));

        GameSessionResponse response = service.getSession(5L, asPlayer);

        assertNull(response.getCreatedByUsername());
    }

    // --- Creating ---

    @Test
    void create_withoutNumber_takesNextNumber_andDefaultsToPublic() {
        when(repository.findMaxSessionNumber(campaign)).thenReturn(3);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GameSessionResponse response = service.createSession(request("  The Crow Road  "), asDm, owner);

        assertEquals(4, response.getSessionNumber());
        assertEquals("The Crow Road", response.getTitle());
        assertEquals(Visibility.PUBLIC, response.getVisibility());
        assertNull(response.getSummary());
        assertEquals("owner", response.getCreatedByUsername());
    }

    @Test
    void create_withTakenNumber_isConflict() {
        GameSessionRequest request = request("Duplicate");
        request.setSessionNumber(2);
        when(repository.existsByCampaignAndSessionNumber(campaign, 2)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.createSession(request, asOwner, owner));
        verify(repository, never()).save(any());
    }

    @Test
    void create_asPlayer_isForbidden() {
        assertThrows(ForbiddenException.class, () -> service.createSession(request("Nope"), asPlayer, owner));
        verify(repository, never()).save(any());
    }

    // --- Updating and deleting ---

    @Test
    void update_changesContent_andKeepsNumberAndVisibilityWhenNull() {
        GameSession session = session(5L, 1, Visibility.GM_ONLY);
        when(repository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(session));
        when(repository.saveAndFlush(session)).thenReturn(session);

        GameSessionRequest request = request("Renamed");
        request.setPlayedOn(LocalDate.of(2026, 12, 1));
        request.setGmNotes("   ");

        GameSessionResponse response = service.updateSession(5L, request, asOwner);

        assertEquals("Renamed", response.getTitle());
        assertEquals(1, response.getSessionNumber());
        assertEquals(Visibility.GM_ONLY, response.getVisibility());
        assertNull(response.getGmNotes());
        assertEquals(LocalDate.of(2026, 12, 1), response.getPlayedOn());
    }

    @Test
    void update_toTakenNumber_isConflict() {
        when(repository.findByIdAndCampaign(5L, campaign))
                .thenReturn(Optional.of(session(5L, 1, Visibility.PUBLIC)));
        when(repository.existsByCampaignAndSessionNumberAndIdNot(campaign, 2, 5L)).thenReturn(true);

        GameSessionRequest request = request("Clash");
        request.setSessionNumber(2);

        assertThrows(ConflictException.class, () -> service.updateSession(5L, request, asDm));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void update_asPlayer_isForbidden() {
        assertThrows(ForbiddenException.class, () -> service.updateSession(5L, request("x"), asPlayer));
    }

    @Test
    void delete_asDm_deletes() {
        GameSession session = session(5L, 1, Visibility.PUBLIC);
        when(repository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(session));

        service.deleteSession(5L, asDm);

        verify(repository).delete(session);
    }

    @Test
    void delete_asPlayer_isForbidden() {
        assertThrows(ForbiddenException.class, () -> service.deleteSession(5L, asPlayer));
        verify(repository, never()).delete(any());
    }

    private GameSession session(Long id, int number, Visibility visibility) {
        GameSession session = new GameSession();
        session.setId(id);
        session.setPublicId("p" + session.getId());
        session.setCampaign(campaign);
        session.setSessionNumber(number);
        session.setTitle("Session " + number);
        session.setSummary("What happened");
        session.setGmNotes("secret");
        session.setVisibility(visibility);
        session.setCreatedBy(owner);
        return session;
    }

    private static GameSessionRequest request(String title) {
        GameSessionRequest request = new GameSessionRequest();
        request.setTitle(title);
        return request;
    }
}
