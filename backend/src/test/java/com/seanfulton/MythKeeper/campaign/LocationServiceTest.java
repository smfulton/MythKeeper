package com.seanfulton.MythKeeper.campaign;

import static com.seanfulton.MythKeeper.campaign.TestData.campaign;
import static com.seanfulton.MythKeeper.campaign.TestData.user;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.seanfulton.MythKeeper.campaign.trash.DeletedItemService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.location.dto.LocationRequest;
import com.seanfulton.MythKeeper.campaign.location.dto.LocationResponse;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.entity.LocationType;
import com.seanfulton.MythKeeper.campaign.location.repository.LocationRepository;
import com.seanfulton.MythKeeper.campaign.location.service.LocationService;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

@ExtendWith(MockitoExtension.class)
class LocationServiceTest {

    @Mock
    private LocationRepository repository;

    @Mock
    private NpcRepository npcRepository;

    @Mock
    private DeletedItemService deletedItems;

    @InjectMocks
    private LocationService service;

    private User owner;
    private Campaign campaign;
    private CampaignAccess asOwner;
    private CampaignAccess asDm;
    private CampaignAccess asPlayer;

    // Sword Coast (public) > Phandalin (GM only) > Stonehill Inn (public)
    private Location coast;
    private Location phandalin;
    private Location inn;

    @BeforeEach
    void setUp() {
        owner = user(1L, "owner");
        campaign = campaign(10L, owner);
        asOwner = new CampaignAccess(campaign, CampaignRole.OWNER);
        asDm = new CampaignAccess(campaign, CampaignRole.DM);
        asPlayer = new CampaignAccess(campaign, CampaignRole.PLAYER);

        coast = location(1L, "Sword Coast", null, Visibility.PUBLIC);
        phandalin = location(2L, "Phandalin", coast, Visibility.GM_ONLY);
        inn = location(3L, "Stonehill Inn", phandalin, Visibility.PUBLIC);
    }

    // --- Reading ---

    @Test
    void list_asPlayer_hidesGmOnly_andAttachesChildToNearestVisibleAncestor() {
        stubTree(List.of());
        when(npcRepository.findByCampaignAndVisibilityOrderByNameAsc(campaign, Visibility.PUBLIC))
                .thenReturn(List.of());

        Map<String, LocationResponse> result = byName(service.getLocations(asPlayer));

        assertEquals(2, result.size());
        assertFalse(result.containsKey("Phandalin"));
        assertEquals("p1", result.get("Stonehill Inn").getParentId());
        assertNull(result.get("Sword Coast").getGmNotes());
        assertFalse(result.get("Sword Coast").isEditable());
    }

    @Test
    void list_asDm_seesWholeTree_withRealParents_andGmNotes() {
        stubTree(List.of());
        when(npcRepository.findByCampaignOrderByNameAsc(campaign)).thenReturn(List.of());

        Map<String, LocationResponse> result = byName(service.getLocations(asDm));

        assertEquals(3, result.size());
        assertEquals("p2", result.get("Stonehill Inn").getParentId());
        assertEquals("secret", result.get("Phandalin").getGmNotes());
        assertTrue(result.get("Phandalin").isEditable());
    }

    @Test
    void list_groupsVisibleNpcsUnderTheirLocation() {
        Npc toblen = new Npc();
        toblen.setId(7L);
        toblen.setPublicId("p" + toblen.getId());
        toblen.setName("Toblen");
        toblen.setLocation(inn);
        stubTree(List.of());
        when(npcRepository.findByCampaignAndVisibilityOrderByNameAsc(campaign, Visibility.PUBLIC))
                .thenReturn(List.of(toblen));

        Map<String, LocationResponse> result = byName(service.getLocations(asPlayer));

        assertEquals(1, result.get("Stonehill Inn").getNpcs().size());
        assertEquals("Toblen", result.get("Stonehill Inn").getNpcs().get(0).name());
        assertTrue(result.get("Sword Coast").getNpcs().isEmpty());
    }

    @Test
    void get_gmOnlyLocation_asPlayer_isNotFound() {
        stubTree(List.of());
        when(npcRepository.findByCampaignAndVisibilityOrderByNameAsc(campaign, Visibility.PUBLIC))
                .thenReturn(List.of());

        assertThrows(NotFoundException.class, () -> service.getLocation(2L, asPlayer));
    }

    // --- Creating ---

    @Test
    void create_underParent_defaultsToOtherAndPublic() {
        when(repository.findByIdAndCampaign(1L, campaign)).thenReturn(Optional.of(coast));
        when(repository.save(any())).thenAnswer(inv -> {
            Location saved = inv.getArgument(0);
            saved.setId(4L);
            saved.setPublicId("p" + saved.getId());
            when(repository.findByCampaignOrderByNameAsc(campaign)).thenReturn(List.of(coast, saved));
            return saved;
        });
        when(npcRepository.findByCampaignOrderByNameAsc(campaign)).thenReturn(List.of());

        LocationRequest request = request("  Neverwinter ");
        request.setParentId(1L);

        LocationResponse response = service.createLocation(request, asDm, owner);

        assertEquals("Neverwinter", response.getName());
        assertEquals("p1", response.getParentId());
        assertEquals(LocationType.OTHER, response.getType());
        assertEquals(Visibility.PUBLIC, response.getVisibility());
    }

    @Test
    void create_withParentFromAnotherCampaign_isBadRequest() {
        when(repository.findByIdAndCampaign(99L, campaign)).thenReturn(Optional.empty());

        LocationRequest request = request("Elsewhere");
        request.setParentId(99L);

        assertThrows(BadRequestException.class, () -> service.createLocation(request, asOwner, owner));
        verify(repository, never()).save(any());
    }

    @Test
    void create_asPlayer_isForbidden() {
        assertThrows(ForbiddenException.class, () -> service.createLocation(request("Nope"), asPlayer, owner));
        verify(repository, never()).save(any());
    }

    // --- Moving ---

    @Test
    void update_moveIntoOwnDescendant_isBadRequest() {
        when(repository.findByIdAndCampaign(1L, campaign)).thenReturn(Optional.of(coast));
        when(repository.findByIdAndCampaign(3L, campaign)).thenReturn(Optional.of(inn));

        LocationRequest request = request("Sword Coast");
        request.setParentId(3L);

        assertThrows(BadRequestException.class, () -> service.updateLocation(1L, request, asOwner));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void update_moveIntoItself_isBadRequest() {
        when(repository.findByIdAndCampaign(2L, campaign)).thenReturn(Optional.of(phandalin));

        LocationRequest request = request("Phandalin");
        request.setParentId(2L);

        assertThrows(BadRequestException.class, () -> service.updateLocation(2L, request, asOwner));
    }

    @Test
    void update_moveToTopLevel_keepsTypeWhenNull() {
        inn.setType(LocationType.BUILDING);
        when(repository.findByIdAndCampaign(3L, campaign)).thenReturn(Optional.of(inn));
        stubTree(List.of());
        when(npcRepository.findByCampaignOrderByNameAsc(campaign)).thenReturn(List.of());

        LocationResponse response = service.updateLocation(3L, request("Stonehill Inn"), asDm);

        assertNull(inn.getParent());
        assertNull(response.getParentId());
        assertEquals(LocationType.BUILDING, response.getType());
    }

    // --- Deleting ---

    @Test
    void delete_movesChildrenUpALevel_thenDeletes() {
        when(repository.findByIdAndCampaign(2L, campaign)).thenReturn(Optional.of(phandalin));

        service.deleteLocation(2L, asDm);

        InOrder order = inOrder(repository);
        order.verify(repository).reparentChildren(phandalin, coast);
        order.verify(repository).delete(phandalin);
    }

    @Test
    void delete_asPlayer_isForbidden() {
        assertThrows(ForbiddenException.class, () -> service.deleteLocation(2L, asPlayer));
        verify(repository, never()).delete(any());
    }

    @Test
    void update_moveUnderUnrelatedLocation_isAllowed() {
        Location waterdeep = location(9L, "Waterdeep", null, Visibility.PUBLIC);
        when(repository.findByIdAndCampaign(3L, campaign)).thenReturn(Optional.of(inn));
        when(repository.findByIdAndCampaign(9L, campaign)).thenReturn(Optional.of(waterdeep));
        stubTree(List.of(waterdeep));
        when(npcRepository.findByCampaignOrderByNameAsc(campaign)).thenReturn(List.of());

        LocationRequest request = request("Stonehill Inn");
        request.setParentId(9L);

        LocationResponse response = service.updateLocation(3L, request, asOwner);

        assertSame(waterdeep, inn.getParent());
        assertEquals("p9", response.getParentId());
    }

    private void stubTree(List<Location> extra) {
        List<Location> all = new java.util.ArrayList<>(List.of(coast, inn, phandalin));
        all.addAll(extra);
        when(repository.findByCampaignOrderByNameAsc(campaign)).thenReturn(all);
    }

    private Location location(Long id, String name, Location parent, Visibility visibility) {
        Location location = new Location();
        location.setId(id);
        location.setPublicId("p" + location.getId());
        location.setCampaign(campaign);
        location.setName(name);
        location.setParent(parent);
        location.setGmNotes("secret");
        location.setVisibility(visibility);
        return location;
    }

    private static LocationRequest request(String name) {
        LocationRequest request = new LocationRequest();
        request.setName(name);
        return request;
    }

    private static Map<String, LocationResponse> byName(List<LocationResponse> responses) {
        return responses.stream().collect(Collectors.toMap(LocationResponse::getName, Function.identity()));
    }
}
