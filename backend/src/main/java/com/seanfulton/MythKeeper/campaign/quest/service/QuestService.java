package com.seanfulton.MythKeeper.campaign.quest.service;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.trash.DeletedItemService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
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
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Quests of a campaign. Callers pass the {@link CampaignAccess} from
 * CampaignService#getAccess, so membership is already checked.
 *
 * Rules (same as sessions, NPCs and locations): OWNER and DM create, edit and delete
 * and see everything. Players see PUBLIC quests only, never GM notes, and a GM_ONLY
 * quest reads as "not found". A linked NPC or location the player can't see is left
 * out of the response.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuestService {

    /** Active quests first, then completed, then failed; alphabetical within each. */
    private static final Comparator<Quest> DISPLAY_ORDER =
            Comparator.comparing(Quest::getStatus).thenComparing(Quest::getTitle, String.CASE_INSENSITIVE_ORDER);

    private final QuestRepository repository;

    private final DeletedItemService deletedItems;

    private final NpcRepository npcRepository;

    private final LocationRepository locationRepository;

    public List<QuestResponse> getQuests(CampaignAccess access) {
        Campaign campaign = access.campaign();
        List<Quest> quests = access.isOwnerOrDm()
                ? repository.findByCampaignOrderByTitleAsc(campaign)
                : repository.findByCampaignAndVisibilityOrderByTitleAsc(campaign, Visibility.PUBLIC);

        return quests.stream().sorted(DISPLAY_ORDER).map(quest -> map(quest, access)).toList();
    }

    public QuestResponse getQuest(Long questId, CampaignAccess access) {
        return map(findVisible(questId, access), access);
    }

    @Transactional
    public QuestResponse createQuest(QuestRequest request, CampaignAccess access, User author) {
        access.requireOwnerOrDm();

        Quest quest = new Quest();
        quest.setCampaign(access.campaign());
        quest.setCreatedBy(author);
        quest.setStatus(request.getStatus() == null ? QuestStatus.ACTIVE : request.getStatus());
        quest.setVisibility(request.getVisibility() == null ? Visibility.PUBLIC : request.getVisibility());
        applyContent(quest, request, access.campaign());

        return map(repository.save(quest), access);
    }

    @Transactional
    public QuestResponse updateQuest(Long questId, QuestRequest request, CampaignAccess access) {
        access.requireOwnerOrDm();
        Quest quest = findVisible(questId, access);

        if (request.getStatus() != null) {
            quest.setStatus(request.getStatus());
        }
        if (request.getVisibility() != null) {
            quest.setVisibility(request.getVisibility());
        }
        applyContent(quest, request, access.campaign());

        return map(repository.saveAndFlush(quest), access);
    }

    @Transactional
    public void deleteQuest(Long questId, CampaignAccess access) {
        access.requireOwnerOrDm();
        Quest quest = findVisible(questId, access);
        deletedItems.questDeleted(quest);
        repository.delete(quest);
    }

    private void applyContent(Quest quest, QuestRequest request, Campaign campaign) {
        quest.setTitle(request.getTitle().trim());
        quest.setReward(blankToNull(request.getReward()));
        quest.setDescription(blankToNull(request.getDescription()));
        quest.setGmNotes(blankToNull(request.getGmNotes()));
        quest.setGiver(findGiver(request.getGiverNpcId(), campaign));
        quest.setLocation(findLocation(request.getLocationId(), campaign));
    }

    private Npc findGiver(Long npcId, Campaign campaign) {
        if (npcId == null) {
            return null;
        }
        return npcRepository.findByIdAndCampaign(npcId, campaign)
                .orElseThrow(() -> new BadRequestException("NPC not found in this campaign: " + npcId));
    }

    private Location findLocation(Long locationId, Campaign campaign) {
        if (locationId == null) {
            return null;
        }
        return locationRepository.findByIdAndCampaign(locationId, campaign)
                .orElseThrow(() -> new BadRequestException("Location not found in this campaign: " + locationId));
    }

    /** Scoped to the campaign, and hidden from players unless PUBLIC: both read as 404. */
    private Quest findVisible(Long questId, CampaignAccess access) {
        return repository.findByIdAndCampaign(questId, access.campaign())
                .filter(quest -> quest.getVisibility().isVisibleTo(access.role()))
                .orElseThrow(() -> new NotFoundException("Quest not found"));
    }

    private QuestResponse map(Quest quest, CampaignAccess access) {
        boolean gm = access.isOwnerOrDm();
        // A player never learns about a GM-only NPC or place through a quest.
        Npc giver = quest.getGiver();
        boolean showGiver = giver != null && giver.getVisibility().isVisibleTo(access.role());
        Location location = quest.getLocation();
        boolean showLocation = location != null && location.getVisibility().isVisibleTo(access.role());

        return QuestResponse.builder()
                .id(quest.getPublicId())
                .campaignId(quest.getCampaign().getPublicId())
                .title(quest.getTitle())
                .status(quest.getStatus())
                .reward(quest.getReward())
                .giverNpcId(showGiver ? giver.getPublicId() : null)
                .giverName(showGiver ? giver.getName() : null)
                .locationId(showLocation ? location.getPublicId() : null)
                .locationName(showLocation ? location.getName() : null)
                .description(quest.getDescription())
                .gmNotes(gm ? quest.getGmNotes() : null)
                .visibility(quest.getVisibility())
                .editable(gm)
                .createdAt(quest.getCreatedAt())
                .updatedAt(quest.getUpdatedAt())
                .build();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
