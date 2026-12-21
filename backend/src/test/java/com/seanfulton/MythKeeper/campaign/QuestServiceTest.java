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
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.repository.LocationRepository;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.quest.dto.QuestRequest;
import com.seanfulton.MythKeeper.campaign.quest.dto.QuestResponse;
import com.seanfulton.MythKeeper.campaign.quest.entity.Quest;
import com.seanfulton.MythKeeper.campaign.quest.entity.QuestStatus;
import com.seanfulton.MythKeeper.campaign.quest.repository.QuestRepository;
import com.seanfulton.MythKeeper.campaign.quest.service.QuestService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

@ExtendWith(MockitoExtension.class)
class QuestServiceTest {

    @Mock
    private QuestRepository repository;

    @Mock
    private NpcRepository npcRepository;

    @Mock
    private LocationRepository locationRepository;

    @Mock
    private DeletedItemService deletedItems;

    @InjectMocks
    private QuestService service;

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

    // --- Reading ---

    @Test
    void list_ordersActiveFirst_thenCompleted_thenFailed() {
        when(repository.findByCampaignOrderByTitleAsc(campaign)).thenReturn(List.of(
                quest(1L, "Alpha", QuestStatus.FAILED, Visibility.PUBLIC),
                quest(2L, "Bravo", QuestStatus.COMPLETED, Visibility.PUBLIC),
                quest(3L, "Charlie", QuestStatus.ACTIVE, Visibility.PUBLIC),
                quest(4L, "Delta", QuestStatus.ACTIVE, Visibility.PUBLIC)));

        List<String> titles = service.getQuests(asDm).stream().map(QuestResponse::getTitle).toList();

        assertEquals(List.of("Charlie", "Delta", "Bravo", "Alpha"), titles);
    }

    @Test
    void list_asPlayer_queriesPublicOnly_andHidesGmNotes() {
        when(repository.findByCampaignAndVisibilityOrderByTitleAsc(campaign, Visibility.PUBLIC))
                .thenReturn(List.of(quest(1L, "Find Gundren", QuestStatus.ACTIVE, Visibility.PUBLIC)));

        List<QuestResponse> result = service.getQuests(asPlayer);

        assertEquals(1, result.size());
        assertNull(result.get(0).getGmNotes());
        assertFalse(result.get(0).isEditable());
        verify(repository, never()).findByCampaignOrderByTitleAsc(any());
    }

    @Test
    void get_gmOnlyQuest_asPlayer_isNotFound() {
        when(repository.findByIdAndCampaign(2L, campaign))
                .thenReturn(Optional.of(quest(2L, "Secret", QuestStatus.ACTIVE, Visibility.GM_ONLY)));

        assertThrows(NotFoundException.class, () -> service.getQuest(2L, asPlayer));
    }

    @Test
    void get_asPlayer_hidesGmOnlyGiverAndLocation() {
        Quest quest = quest(1L, "Clear the manor", QuestStatus.ACTIVE, Visibility.PUBLIC);
        quest.setGiver(npc(5L, "Glasstaff", Visibility.GM_ONLY));
        quest.setLocation(location(7L, "Tresendar Manor", Visibility.GM_ONLY));
        when(repository.findByIdAndCampaign(1L, campaign)).thenReturn(Optional.of(quest));

        QuestResponse asPlayerView = service.getQuest(1L, asPlayer);
        assertNull(asPlayerView.getGiverName());
        assertNull(asPlayerView.getLocationName());

        QuestResponse asDmView = service.getQuest(1L, asDm);
        assertEquals("Glasstaff", asDmView.getGiverName());
        assertEquals("Tresendar Manor", asDmView.getLocationName());
    }

    // --- Creating ---

    @Test
    void create_defaultsToActivePublic_andLinksGiverAndLocation() {
        when(npcRepository.findByIdAndCampaign(5L, campaign))
                .thenReturn(Optional.of(npc(5L, "Sildar", Visibility.PUBLIC)));
        when(locationRepository.findByIdAndCampaign(7L, campaign))
                .thenReturn(Optional.of(location(7L, "Cragmaw Castle", Visibility.PUBLIC)));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        QuestRequest request = request("  Find Gundren ");
        request.setReward("  ");
        request.setGiverNpcId(5L);
        request.setLocationId(7L);

        QuestResponse response = service.createQuest(request, asDm, owner);

        assertEquals("Find Gundren", response.getTitle());
        assertEquals(QuestStatus.ACTIVE, response.getStatus());
        assertEquals(Visibility.PUBLIC, response.getVisibility());
        assertNull(response.getReward());
        assertEquals("Sildar", response.getGiverName());
        assertEquals("Cragmaw Castle", response.getLocationName());
    }

    @Test
    void create_withGiverFromAnotherCampaign_isBadRequest() {
        when(npcRepository.findByIdAndCampaign(99L, campaign)).thenReturn(Optional.empty());

        QuestRequest request = request("Stolen");
        request.setGiverNpcId(99L);

        assertThrows(BadRequestException.class, () -> service.createQuest(request, asOwner, owner));
        verify(repository, never()).save(any());
    }

    @Test
    void create_withLocationFromAnotherCampaign_isBadRequest() {
        when(locationRepository.findByIdAndCampaign(99L, campaign)).thenReturn(Optional.empty());

        QuestRequest request = request("Elsewhere");
        request.setLocationId(99L);

        assertThrows(BadRequestException.class, () -> service.createQuest(request, asOwner, owner));
        verify(repository, never()).save(any());
    }

    @Test
    void create_asPlayer_isForbidden() {
        assertThrows(ForbiddenException.class, () -> service.createQuest(request("Nope"), asPlayer, owner));
        verify(repository, never()).save(any());
    }

    // --- Updating and deleting ---

    @Test
    void update_completesQuest_keepsVisibility_andClearsLinksWhenNull() {
        Quest quest = quest(1L, "Find Gundren", QuestStatus.ACTIVE, Visibility.GM_ONLY);
        quest.setGiver(npc(5L, "Sildar", Visibility.PUBLIC));
        when(repository.findByIdAndCampaign(1L, campaign)).thenReturn(Optional.of(quest));
        when(repository.saveAndFlush(quest)).thenReturn(quest);

        QuestRequest request = request("Find Gundren");
        request.setStatus(QuestStatus.COMPLETED);

        QuestResponse response = service.updateQuest(1L, request, asOwner);

        assertEquals(QuestStatus.COMPLETED, response.getStatus());
        assertEquals(Visibility.GM_ONLY, response.getVisibility());
        assertNull(quest.getGiver());
    }

    @Test
    void update_asPlayer_isForbidden() {
        assertThrows(ForbiddenException.class, () -> service.updateQuest(1L, request("x"), asPlayer));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void delete_asDm_deletes() {
        Quest quest = quest(1L, "Old", QuestStatus.FAILED, Visibility.PUBLIC);
        when(repository.findByIdAndCampaign(1L, campaign)).thenReturn(Optional.of(quest));

        service.deleteQuest(1L, asDm);

        verify(repository).delete(quest);
    }

    @Test
    void delete_asPlayer_isForbidden() {
        assertThrows(ForbiddenException.class, () -> service.deleteQuest(1L, asPlayer));
        verify(repository, never()).delete(any());
    }

    @Test
    void editable_onlyForOwnerAndDm() {
        when(repository.findByIdAndCampaign(1L, campaign))
                .thenReturn(Optional.of(quest(1L, "Q", QuestStatus.ACTIVE, Visibility.PUBLIC)));

        assertTrue(service.getQuest(1L, asOwner).isEditable());
        assertTrue(service.getQuest(1L, asDm).isEditable());
        assertFalse(service.getQuest(1L, asPlayer).isEditable());
    }

    private Quest quest(Long id, String title, QuestStatus status, Visibility visibility) {
        Quest quest = new Quest();
        quest.setId(id);
        quest.setPublicId("p" + quest.getId());
        quest.setCampaign(campaign);
        quest.setTitle(title);
        quest.setStatus(status);
        quest.setGmNotes("secret");
        quest.setVisibility(visibility);
        quest.setCreatedBy(owner);
        return quest;
    }

    private Npc npc(Long id, String name, Visibility visibility) {
        Npc npc = new Npc();
        npc.setId(id);
        npc.setPublicId("p" + npc.getId());
        npc.setCampaign(campaign);
        npc.setName(name);
        npc.setVisibility(visibility);
        return npc;
    }

    private Location location(Long id, String name, Visibility visibility) {
        Location location = new Location();
        location.setId(id);
        location.setPublicId("p" + location.getId());
        location.setCampaign(campaign);
        location.setName(name);
        location.setVisibility(visibility);
        return location;
    }

    private static QuestRequest request(String title) {
        QuestRequest request = new QuestRequest();
        request.setTitle(title);
        return request;
    }
}
