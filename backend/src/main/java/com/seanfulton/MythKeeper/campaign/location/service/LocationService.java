package com.seanfulton.MythKeeper.campaign.location.service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.trash.DeletedItemService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.location.dto.LocationRequest;
import com.seanfulton.MythKeeper.campaign.location.dto.LocationResponse;
import com.seanfulton.MythKeeper.campaign.location.dto.LocationResponse.NpcSummary;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.entity.LocationType;
import com.seanfulton.MythKeeper.campaign.location.repository.LocationRepository;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Locations of a campaign, stored as a tree (parent_id). Callers pass the
 * {@link CampaignAccess} from CampaignService#getAccess, so membership is already checked.
 *
 * Rules (same as sessions and NPCs): OWNER and DM create, edit and delete and see
 * everything. Players see PUBLIC locations only and never GM notes; a GM_ONLY location
 * reads as "not found". A PUBLIC location under a GM_ONLY one is still shown to players,
 * attached to its nearest visible ancestor.
 *
 * Tree rules: a parent must be in the same campaign, and a location can't be moved inside
 * itself or its own descendants. Deleting a location moves its children up one level and
 * clears the location of any NPCs placed there.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LocationService {

    private final LocationRepository repository;

    private final DeletedItemService deletedItems;

    private final NpcRepository npcRepository;

    public List<LocationResponse> getLocations(CampaignAccess access) {
        View view = view(access);
        return view.visible().stream().map(view::map).toList();
    }

    public LocationResponse getLocation(Long locationId, CampaignAccess access) {
        View view = view(access);
        return view.map(view.findVisible(locationId));
    }

    @Transactional
    public LocationResponse createLocation(LocationRequest request, CampaignAccess access, User author) {
        access.requireOwnerOrDm();

        Location location = new Location();
        location.setCampaign(access.campaign());
        location.setCreatedBy(author);
        location.setParent(findParent(request.getParentId(), access.campaign()));
        location.setType(request.getType() == null ? LocationType.OTHER : request.getType());
        location.setVisibility(request.getVisibility() == null ? Visibility.PUBLIC : request.getVisibility());
        applyContent(location, request);

        Long id = repository.save(location).getId();
        return getLocation(id, access);
    }

    @Transactional
    public LocationResponse updateLocation(Long locationId, LocationRequest request, CampaignAccess access) {
        access.requireOwnerOrDm();
        Location location = find(locationId, access.campaign());

        Location parent = findParent(request.getParentId(), access.campaign());
        requireNoCycle(location, parent);
        location.setParent(parent);

        if (request.getType() != null) {
            location.setType(request.getType());
        }
        if (request.getVisibility() != null) {
            location.setVisibility(request.getVisibility());
        }
        applyContent(location, request);

        repository.saveAndFlush(location);
        return getLocation(locationId, access);
    }

    @Transactional
    public void deleteLocation(Long locationId, CampaignAccess access) {
        access.requireOwnerOrDm();
        Location location = find(locationId, access.campaign());
        deletedItems.locationDeleted(location);

        repository.reparentChildren(location, location.getParent());
        // NPCs placed here are unlinked by the database (ON DELETE SET NULL).
        repository.delete(location);
    }

    /** Loads the parent named in a request; it must belong to the same campaign. */
    private Location findParent(Long parentId, Campaign campaign) {
        if (parentId == null) {
            return null;
        }
        return repository.findByIdAndCampaign(parentId, campaign)
                .orElseThrow(() -> new BadRequestException("Parent location not found in this campaign: " + parentId));
    }

    /** Walks up from the new parent; reaching the location itself would create a loop. */
    static void requireNoCycle(Location location, Location newParent) {
        Set<Long> seen = new HashSet<>();
        for (Location current = newParent; current != null; current = current.getParent()) {
            if (Objects.equals(current.getId(), location.getId()) || !seen.add(current.getId())) {
                throw new BadRequestException("A location can't be placed inside itself or one of its own sub-locations");
            }
        }
    }

    private void applyContent(Location location, LocationRequest request) {
        location.setName(request.getName().trim());
        location.setDescription(blankToNull(request.getDescription()));
        location.setGmNotes(blankToNull(request.getGmNotes()));
    }

    /** Scoped to the campaign: an id from another campaign reads as 404. Ignores visibility (GM-only writes). */
    private Location find(Long locationId, Campaign campaign) {
        return repository.findByIdAndCampaign(locationId, campaign)
                .orElseThrow(() -> new NotFoundException("Location not found"));
    }

    private View view(CampaignAccess access) {
        Campaign campaign = access.campaign();
        List<Location> all = repository.findByCampaignOrderByNameAsc(campaign);
        List<Npc> npcs = access.isOwnerOrDm()
                ? npcRepository.findByCampaignOrderByNameAsc(campaign)
                : npcRepository.findByCampaignAndVisibilityOrderByNameAsc(campaign, Visibility.PUBLIC);
        return new View(access, all, npcs);
    }

    /** The whole campaign tree as one caller sees it. */
    private static final class View {

        private final CampaignAccess access;
        private final Map<Long, Location> byId;
        private final Map<Long, List<NpcSummary>> npcsByLocation;
        private final List<Location> all;

        View(CampaignAccess access, List<Location> all, List<Npc> visibleNpcs) {
            this.access = access;
            this.all = all;
            this.byId = all.stream().collect(Collectors.toMap(Location::getId, Function.identity()));
            this.npcsByLocation = visibleNpcs.stream()
                    .filter(npc -> npc.getLocation() != null)
                    .collect(Collectors.groupingBy(
                            npc -> npc.getLocation().getId(),
                            Collectors.mapping(npc -> new NpcSummary(npc.getPublicId(), npc.getName(), npc.getStatus()),
                                    Collectors.toList())));
        }

        List<Location> visible() {
            return all.stream().filter(this::isVisible).toList();
        }

        Location findVisible(Long id) {
            Location location = byId.get(id);
            if (location == null || !isVisible(location)) {
                throw new NotFoundException("Location not found");
            }
            return location;
        }

        boolean isVisible(Location location) {
            return location.getVisibility().isVisibleTo(access.role());
        }

        /** Nearest ancestor the caller can see (the parent itself for the OWNER/DM). */
        String visibleParentId(Location location) {
            Set<Long> seen = new HashSet<>();
            Location current = parentOf(location);
            while (current != null && seen.add(current.getId())) {
                if (isVisible(current)) {
                    return current.getPublicId();
                }
                current = parentOf(current);
            }
            return null;
        }

        private Location parentOf(Location location) {
            return location.getParent() == null ? null : byId.get(location.getParent().getId());
        }

        LocationResponse map(Location location) {
            boolean gm = access.isOwnerOrDm();
            return LocationResponse.builder()
                    .id(location.getPublicId())
                    .campaignId(access.campaign().getPublicId())
                    .parentId(visibleParentId(location))
                    .name(location.getName())
                    .type(location.getType())
                    .description(location.getDescription())
                    .gmNotes(gm ? location.getGmNotes() : null)
                    .visibility(location.getVisibility())
                    .npcs(npcsByLocation.getOrDefault(location.getId(), List.of()))
                    .editable(gm)
                    .createdAt(location.getCreatedAt())
                    .updatedAt(location.getUpdatedAt())
                    .build();
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
