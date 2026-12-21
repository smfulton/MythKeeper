package com.seanfulton.MythKeeper.campaign.lifecycle;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.dto.CreateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.CampaignStatus;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveSessionRepository;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.repository.LocationRepository;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootCurrency;
import com.seanfulton.MythKeeper.campaign.loot.repository.LootCurrencyRepository;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.quest.entity.Quest;
import com.seanfulton.MythKeeper.campaign.quest.entity.QuestStatus;
import com.seanfulton.MythKeeper.campaign.quest.repository.QuestRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.campaign.safety.entity.SafetyTopic;
import com.seanfulton.MythKeeper.campaign.safety.repository.SafetyTopicRepository;
import com.seanfulton.MythKeeper.campaign.sessionzero.SessionZeroRepository;
import com.seanfulton.MythKeeper.campaign.sessionzero.SessionZeroService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.CampaignNotFoundException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * A campaign's life: completing or archiving it (read-only, see {@link ReadOnlyCampaignGuard}) and opening it
 * again, handing it to another member, and starting a new campaign from it.
 *
 * <p>Status and owner changes lock the campaign row first, then memberships.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignLifecycleService {

    private final CampaignService campaignService;

    private final CampaignRepository campaigns;

    private final CampaignMemberRepository members;

    private final LiveSessionRepository liveSessions;

    private final LocationRepository locations;

    private final NpcRepository npcs;

    private final QuestRepository quests;

    private final SafetyTopicRepository safetyTopics;

    private final SessionZeroRepository sessionZeros;

    private final SessionZeroService sessionZero;

    private final LootCurrencyRepository currencies;

    private final Clock clock;

    // --- Status ---

    /** Owner only. A campaign isn't put away while it is being played live. */
    @Transactional
    public CampaignResponse setStatus(Long campaignId, CampaignStatus status, User user) {
        Campaign campaign = lockAsOwner(campaignId, user);
        if (campaign.getStatus() == status) {
            return campaignService.toResponse(campaign, CampaignRole.OWNER);
        }
        if (status.isReadOnly() && liveSessions.findByCampaignAndEndedAtIsNull(campaign).isPresent()) {
            throw new ConflictException("End the live session first");
        }
        campaign.setStatus(status);
        campaign.setStatusChangedAt(clock.instant());
        return campaignService.toResponse(campaigns.saveAndFlush(campaign), CampaignRole.OWNER);
    }

    // --- Owner ---

    /** Owner only, to another member. They become the owner; the old owner stays on as a DM. */
    @Transactional
    public CampaignResponse transfer(Long campaignId, String username, User user) {
        Campaign campaign = lockAsOwner(campaignId, user);
        CampaignMember from = members.lockByCampaignAndUser(campaign, user).orElseThrow(CampaignNotFoundException::new);
        CampaignMember to = members.findByCampaignAndUser_Username(campaign, username)
                .flatMap(found -> members.lockByCampaignAndUser(campaign, found.getUser()))
                .orElseThrow(() -> new NotFoundException("Member not found"));
        if (to.getUser().getId().equals(user.getId())) {
            throw new BadRequestException("You already own this campaign");
        }
        from.setRole(CampaignRole.DM);
        to.setRole(CampaignRole.OWNER);
        campaign.setOwner(to.getUser());
        members.saveAllAndFlush(java.util.List.of(from, to));
        return campaignService.toResponse(campaigns.saveAndFlush(campaign), CampaignRole.DM);
    }

    // --- Duplicate ---

    /**
     * OWNER/DM: a new campaign of the caller's, active, with this one's settings and its prepared world:
     * locations, NPCs (without pictures), quests (all active again), lines and veils, and the kinds of money.
     * Not members, characters, sessions, maps, handouts, loot, the schedule or journals.
     */
    @Transactional
    public CampaignResponse duplicate(Long campaignId, String name, User user) {
        CampaignAccess access = campaignService.getAccess(campaignId, user);
        access.requireOwnerOrDm();
        Campaign source = access.campaign();

        CreateCampaignRequest request = new CreateCampaignRequest();
        request.setName(name == null || name.isBlank() ? copyName(source.getName()) : name.strip());
        request.setDescription(source.getDescription());
        request.setSystem(source.getSystem());
        CampaignResponse created = campaignService.createCampaign(request, user);
        Campaign copy = campaigns.findByPublicId(created.getId()).orElseThrow();

        copy.setMaxCharactersPerPlayer(source.getMaxCharactersPerPlayer());
        copy.setClaimsLocked(source.isClaimsLocked());
        copy.setClaimsNeedApproval(source.isClaimsNeedApproval());
        copy.setPlayersCreateCharacters(source.isPlayersCreateCharacters());
        copy.setInitiativeEnabled(source.isInitiativeEnabled());
        copy.setAdvancement(source.getAdvancement());
        campaigns.save(copy);

        Map<Long, Location> placeCopies = new HashMap<>();
        for (Location place : locations.findByCampaignOrderByNameAsc(source)) {
            Location made = new Location();
            made.setCampaign(copy);
            made.setName(place.getName());
            made.setType(place.getType());
            made.setDescription(place.getDescription());
            made.setGmNotes(place.getGmNotes());
            made.setVisibility(place.getVisibility());
            made.setCreatedBy(user);
            placeCopies.put(place.getId(), locations.save(made));
        }
        for (Location place : locations.findByCampaignOrderByNameAsc(source)) {
            if (place.getParent() != null) {
                placeCopies.get(place.getId()).setParent(placeCopies.get(place.getParent().getId()));
            }
        }

        Map<Long, Npc> npcCopies = new HashMap<>();
        for (Npc npc : npcs.findByCampaignOrderByNameAsc(source)) {
            Npc made = new Npc();
            made.setCampaign(copy);
            made.setName(npc.getName());
            made.setTitle(npc.getTitle());
            made.setStatus(npc.getStatus());
            made.setCreatureSize(npc.getCreatureSize());
            made.setLocation(npc.getLocation() == null ? null : placeCopies.get(npc.getLocation().getId()));
            made.setDescription(npc.getDescription());
            made.setGmNotes(npc.getGmNotes());
            made.setVisibility(npc.getVisibility());
            made.setCreatedBy(user);
            npcCopies.put(npc.getId(), npcs.save(made));
        }

        for (Quest quest : quests.findByCampaignOrderByTitleAsc(source)) {
            Quest made = new Quest();
            made.setCampaign(copy);
            made.setTitle(quest.getTitle());
            made.setStatus(QuestStatus.ACTIVE);
            made.setReward(quest.getReward());
            made.setDescription(quest.getDescription());
            made.setGmNotes(quest.getGmNotes());
            made.setVisibility(quest.getVisibility());
            made.setGiver(quest.getGiver() == null ? null : npcCopies.get(quest.getGiver().getId()));
            made.setLocation(quest.getLocation() == null ? null : placeCopies.get(quest.getLocation().getId()));
            made.setCreatedBy(user);
            quests.save(made);
        }

        for (SafetyTopic topic : safetyTopics.findByCampaign(source)) {
            SafetyTopic made = new SafetyTopic();
            made.setCampaign(copy);
            made.setKind(topic.getKind());
            made.setText(topic.getText());
            safetyTopics.save(made);
        }
        sessionZeros.findById(source.getId())
                .ifPresent(zero -> sessionZero.copy(zero.getTone(), zero.getHouseRules(), zero.getExpectations(), copy, user));

        for (LootCurrency currency : currencies.findByCampaignOrderByIdAsc(source)) {
            LootCurrency made = new LootCurrency();
            made.setCampaign(copy);
            made.setName(currency.getName());
            currencies.save(made);
        }

        campaigns.flush();
        return campaignService.toResponse(copy, CampaignRole.OWNER);
    }

    static String copyName(String name) {
        String copy = name + " (copy)";
        return copy.length() <= 255 ? copy : copy.substring(0, 255);
    }

    // --- Helpers ---

    private Campaign lockAsOwner(Long campaignId, User user) {
        Campaign campaign = campaigns.lockById(campaignId).orElseThrow(CampaignNotFoundException::new);
        CampaignMember member = members.findByCampaignAndUser(campaign, user).orElseThrow(CampaignNotFoundException::new);
        new CampaignAccess(campaign, member.getRole()).requireOwner();
        return campaign;
    }
}
