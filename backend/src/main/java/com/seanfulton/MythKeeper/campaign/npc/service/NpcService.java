package com.seanfulton.MythKeeper.campaign.npc.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.trash.DeletedItemService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.image.ImageFile;
import com.seanfulton.MythKeeper.campaign.image.TokenImage;
import com.seanfulton.MythKeeper.campaign.image.TokenImageService;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.repository.LocationRepository;
import com.seanfulton.MythKeeper.campaign.npc.dto.NpcRequest;
import com.seanfulton.MythKeeper.campaign.npc.dto.NpcResponse;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.entity.NpcStatus;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import com.seanfulton.MythKeeper.campaign.map.token.service.MapTokenService;

import lombok.RequiredArgsConstructor;

/**
 * NPCs of a campaign. Callers pass the {@link CampaignAccess} from
 * CampaignService#getAccess, so membership is already checked.
 *
 * Rules (same as the session log): OWNER and DM create, edit and delete NPCs and see
 * everything. Players see PUBLIC NPCs only, never GM notes, and a GM_ONLY NPC reads as
 * "not found" to them so its existence isn't revealed.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NpcService {

    private final NpcRepository repository;

    private final MapTokenService tokenService;

    private final TokenImageService images;

    private final DeletedItemService deletedItems;

    private final LocationRepository locationRepository;

    public List<NpcResponse> getNpcs(CampaignAccess access) {
        Campaign campaign = access.campaign();
        List<Npc> npcs = access.isOwnerOrDm()
                ? repository.findByCampaignOrderByNameAsc(campaign)
                : repository.findByCampaignAndVisibilityOrderByNameAsc(campaign, Visibility.PUBLIC);

        return npcs.stream().map(npc -> map(npc, access)).toList();
    }

    public NpcResponse getNpc(Long npcId, CampaignAccess access) {
        return map(findVisible(npcId, access), access);
    }

    @Transactional
    public NpcResponse createNpc(NpcRequest request, CampaignAccess access, User author) {
        access.requireOwnerOrDm();

        Npc npc = new Npc();
        npc.setCampaign(access.campaign());
        npc.setCreatedBy(author);
        npc.setStatus(request.getStatus() == null ? NpcStatus.ALIVE : request.getStatus());
        npc.setCreatureSize(request.getCreatureSize() == null ? CreatureSize.MEDIUM : request.getCreatureSize());
        npc.setVisibility(request.getVisibility() == null ? Visibility.PUBLIC : request.getVisibility());
        applyContent(npc, request, access.campaign());

        return map(repository.save(npc), access);
    }

    @Transactional
    public NpcResponse updateNpc(Long npcId, NpcRequest request, CampaignAccess access) {
        access.requireOwnerOrDm();
        Npc npc = lock(npcId, access);

        if (request.getStatus() != null) {
            npc.setStatus(request.getStatus());
        }
        if (request.getVisibility() != null) {
            npc.setVisibility(request.getVisibility());
        }
        boolean resized = request.getCreatureSize() != null && request.getCreatureSize() != npc.getCreatureSize();
        if (resized) {
            npc.setCreatureSize(request.getCreatureSize());
        }
        applyContent(npc, request, access.campaign());

        Npc saved = repository.saveAndFlush(npc);
        if (resized) {
            tokenService.npcChanged(saved);
        }
        return map(saved, access);
    }

    @Transactional
    public void deleteNpc(Long npcId, CampaignAccess access) {
        access.requireOwnerOrDm();
        Npc npc = lock(npcId, access);
        deletedItems.npcDeleted(npc);
        tokenService.npcDeleted(npc);
        repository.delete(npc);
        repository.flush();
        // Kept a day, for Recently deleted.
        images.release(npc.getImage());
    }

    /** The picture, for members who may see the NPC. */
    public ImageFile image(Long npcId, Long imageId, CampaignAccess access) {
        return images.file(findVisible(npcId, access).getImage(), imageId);
    }

    /** Gives the NPC a picture, or takes it away with null. Its tokens show it at once. */
    @Transactional
    public NpcResponse setImage(Long npcId, byte[] data, CampaignAccess access) {
        access.requireOwnerOrDm();
        Npc npc = lock(npcId, access);
        TokenImage previous = npc.getImage();
        npc.setImage(data == null ? null : images.store(data, access.campaign()));

        Npc saved = repository.saveAndFlush(npc);
        tokenService.npcChanged(saved);
        images.delete(previous);
        return map(saved, access);
    }

    private void applyContent(Npc npc, NpcRequest request, Campaign campaign) {
        npc.setName(request.getName().trim());
        npc.setLocation(findLocation(request.getLocationId(), campaign));
        npc.setTitle(blankToNull(request.getTitle()));
        npc.setDescription(blankToNull(request.getDescription()));
        npc.setGmNotes(blankToNull(request.getGmNotes()));
    }

    private Location findLocation(Long locationId, Campaign campaign) {
        if (locationId == null) {
            return null;
        }
        return locationRepository.findByIdAndCampaign(locationId, campaign)
                .orElseThrow(() -> new BadRequestException("Location not found in this campaign: " + locationId));
    }

    /** Scoped to the campaign, and hidden from players unless PUBLIC: both read as 404. */
    private Npc findVisible(Long npcId, CampaignAccess access) {
        return repository.findByIdAndCampaign(npcId, access.campaign())
                .filter(npc -> npc.getVisibility().isVisibleTo(access.role()))
                .orElseThrow(() -> new NotFoundException("NPC not found"));
    }

    /** For a change by a GM, who sees every NPC. */
    private Npc lock(Long npcId, CampaignAccess access) {
        return repository.lockByIdAndCampaign(npcId, access.campaign())
                .orElseThrow(() -> new NotFoundException("NPC not found"));
    }

    private NpcResponse map(Npc npc, CampaignAccess access) {
        boolean gm = access.isOwnerOrDm();
        User author = npc.getCreatedBy();
        // A player never learns the name of a GM-only location through an NPC.
        Location location = npc.getLocation();
        boolean showLocation = location != null && location.getVisibility().isVisibleTo(access.role());

        return NpcResponse.builder()
                .id(npc.getPublicId())
                .campaignId(npc.getCampaign().getPublicId())
                .name(npc.getName())
                .title(npc.getTitle())
                .status(npc.getStatus())
                .creatureSize(npc.getCreatureSize())
                .imageId(npc.getImage() == null ? null : npc.getImage().getPublicId())
                .locationId(showLocation ? location.getPublicId() : null)
                .locationName(showLocation ? location.getName() : null)
                .description(npc.getDescription())
                .gmNotes(gm ? npc.getGmNotes() : null)
                .visibility(npc.getVisibility())
                .createdByUsername(author == null ? null : author.getUsername())
                .editable(gm)
                .createdAt(npc.getCreatedAt())
                .updatedAt(npc.getUpdatedAt())
                .build();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
