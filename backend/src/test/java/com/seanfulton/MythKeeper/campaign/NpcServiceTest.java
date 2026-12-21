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
import com.seanfulton.MythKeeper.campaign.trash.DeletedItemService;
import com.seanfulton.MythKeeper.campaign.map.token.service.MapTokenService;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.image.TokenImageService;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.repository.LocationRepository;
import com.seanfulton.MythKeeper.campaign.npc.dto.NpcRequest;
import com.seanfulton.MythKeeper.campaign.npc.dto.NpcResponse;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.entity.NpcStatus;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.npc.service.NpcService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

@ExtendWith(MockitoExtension.class)
class NpcServiceTest {

    @Mock
    private NpcRepository repository;

    @Mock
    private LocationRepository locationRepository;

    @Mock
    private MapTokenService tokenService;

    @Mock
    private TokenImageService images;

    @Mock
    private DeletedItemService deletedItems;

    @InjectMocks
    private NpcService service;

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

    @Test
    void list_asPlayer_queriesPublicOnly_andHidesGmNotes() {
        when(repository.findByCampaignAndVisibilityOrderByNameAsc(campaign, Visibility.PUBLIC))
                .thenReturn(List.of(npc(5L, Visibility.PUBLIC)));

        List<NpcResponse> result = service.getNpcs(asPlayer);

        assertEquals(1, result.size());
        assertNull(result.get(0).getGmNotes());
        assertFalse(result.get(0).isEditable());
        verify(repository, never()).findByCampaignOrderByNameAsc(any());
    }

    @Test
    void list_asDm_seesAll_withGmNotes() {
        when(repository.findByCampaignOrderByNameAsc(campaign))
                .thenReturn(List.of(npc(5L, Visibility.PUBLIC), npc(6L, Visibility.GM_ONLY)));

        List<NpcResponse> result = service.getNpcs(asDm);

        assertEquals(2, result.size());
        assertEquals("Secretly a dragon", result.get(1).getGmNotes());
        assertTrue(result.get(1).isEditable());
    }

    @Test
    void update_changesTheSize_andKeepsItWhenLeftOut() {
        Npc npc = npc(5L, Visibility.PUBLIC);
        when(repository.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(npc));
        when(repository.saveAndFlush(npc)).thenReturn(npc);
        NpcRequest request = new NpcRequest();
        request.setName("Cryovain");
        request.setCreatureSize(CreatureSize.HUGE);

        assertEquals(CreatureSize.HUGE, service.updateNpc(5L, request, asDm).getCreatureSize());
        request.setCreatureSize(null);
        assertEquals(CreatureSize.HUGE, service.updateNpc(5L, request, asDm).getCreatureSize());
        verify(tokenService).npcChanged(npc); // once
    }

    @Test
    void get_gmOnlyNpc_asPlayer_isNotFound() {
        when(repository.findByIdAndCampaign(6L, campaign)).thenReturn(Optional.of(npc(6L, Visibility.GM_ONLY)));

        assertThrows(NotFoundException.class, () -> service.getNpc(6L, asPlayer));
    }

    @Test
    void get_fromAnotherCampaign_isNotFound() {
        when(repository.findByIdAndCampaign(99L, campaign)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.getNpc(99L, asOwner));
    }

    @Test
    void create_defaultsToAlivePublic_andTrims() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        NpcRequest request = request("  Sildar Hallwinter ");
        request.setTitle("   ");

        NpcResponse response = service.createNpc(request, asDm, owner);

        assertEquals("Sildar Hallwinter", response.getName());
        assertNull(response.getTitle());
        assertEquals(NpcStatus.ALIVE, response.getStatus());
        assertEquals(Visibility.PUBLIC, response.getVisibility());
        assertEquals("owner", response.getCreatedByUsername());
    }

    @Test
    void create_asPlayer_isForbidden() {
        assertThrows(ForbiddenException.class, () -> service.createNpc(request("Nope"), asPlayer, owner));
        verify(repository, never()).save(any());
    }

    @Test
    void update_changesStatus_andKeepsVisibilityWhenNull() {
        Npc npc = npc(6L, Visibility.GM_ONLY);
        when(repository.lockByIdAndCampaign(6L, campaign)).thenReturn(Optional.of(npc));
        when(repository.saveAndFlush(npc)).thenReturn(npc);

        NpcRequest request = request("Glasstaff");
        request.setStatus(NpcStatus.DEAD);

        NpcResponse response = service.updateNpc(6L, request, asOwner);

        assertEquals("Glasstaff", response.getName());
        assertEquals(NpcStatus.DEAD, response.getStatus());
        assertEquals(Visibility.GM_ONLY, response.getVisibility());
    }

    @Test
    void update_asPlayer_isForbidden() {
        assertThrows(ForbiddenException.class, () -> service.updateNpc(5L, request("x"), asPlayer));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void delete_asDm_deletes() {
        Npc npc = npc(5L, Visibility.PUBLIC);
        when(repository.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(npc));

        service.deleteNpc(5L, asDm);

        // Its tokens are taken off the table (with events) before the database cascades.
        verify(tokenService).npcDeleted(npc);
        verify(repository).delete(npc);
    }

    @Test
    void delete_asPlayer_isForbidden() {
        assertThrows(ForbiddenException.class, () -> service.deleteNpc(5L, asPlayer));
        verify(repository, never()).delete(any());
    }

    // --- Location link ---

    @Test
    void create_withLocationInCampaign_linksIt() {
        Location inn = location(3L, "Stonehill Inn", Visibility.PUBLIC);
        when(locationRepository.findByIdAndCampaign(3L, campaign)).thenReturn(Optional.of(inn));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        NpcRequest request = request("Toblen");
        request.setLocationId(3L);

        NpcResponse response = service.createNpc(request, asOwner, owner);

        assertEquals("p3", response.getLocationId());
        assertEquals("Stonehill Inn", response.getLocationName());
    }

    @Test
    void create_withLocationFromAnotherCampaign_isBadRequest() {
        when(locationRepository.findByIdAndCampaign(99L, campaign)).thenReturn(Optional.empty());

        NpcRequest request = request("Lost");
        request.setLocationId(99L);

        assertThrows(BadRequestException.class, () -> service.createNpc(request, asOwner, owner));
        verify(repository, never()).save(any());
    }

    @Test
    void get_asPlayer_hidesGmOnlyLocationName() {
        Npc npc = npc(5L, Visibility.PUBLIC);
        npc.setLocation(location(2L, "Redbrand Hideout", Visibility.GM_ONLY));
        when(repository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(npc));

        NpcResponse response = service.getNpc(5L, asPlayer);

        assertNull(response.getLocationId());
        assertNull(response.getLocationName());
    }

    @Test
    void update_withNullLocation_clearsIt() {
        Npc npc = npc(5L, Visibility.PUBLIC);
        npc.setLocation(location(3L, "Stonehill Inn", Visibility.PUBLIC));
        when(repository.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(npc));
        when(repository.saveAndFlush(npc)).thenReturn(npc);

        NpcResponse response = service.updateNpc(5L, request("Toblen"), asDm);

        assertNull(npc.getLocation());
        assertNull(response.getLocationId());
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

    private Npc npc(Long id, Visibility visibility) {
        Npc npc = new Npc();
        npc.setId(id);
        npc.setPublicId("p" + npc.getId());
        npc.setCampaign(campaign);
        npc.setName("NPC " + id);
        npc.setDescription("A stranger");
        npc.setGmNotes("Secretly a dragon");
        npc.setVisibility(visibility);
        npc.setCreatedBy(owner);
        return npc;
    }

    private static NpcRequest request(String name) {
        NpcRequest request = new NpcRequest();
        request.setName(name);
        return request;
    }
}
