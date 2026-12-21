package com.seanfulton.MythKeeper.campaign.advancement.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.advancement.dto.AdvancementModeRequest;
import com.seanfulton.MythKeeper.campaign.advancement.dto.AdvancementResponse;
import com.seanfulton.MythKeeper.campaign.advancement.dto.AwardRequest;
import com.seanfulton.MythKeeper.campaign.advancement.entity.AdvancementAward;
import com.seanfulton.MythKeeper.campaign.advancement.entity.AdvancementAward.Kind;
import com.seanfulton.MythKeeper.campaign.advancement.entity.AdvancementShare;
import com.seanfulton.MythKeeper.campaign.advancement.repository.AdvancementAwardRepository;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.entity.Advancement;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.map.token.service.MapTokenService;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.CampaignNotFoundException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Experience points and levels. Every member sees where each character stands and every award; only GMs
 * award, take an award back, and choose between XP and milestones.
 *
 * <p>An award locks the GM's membership, then its characters in id order; taking one back locks the award
 * first. A character edit locks only the character, so nothing waits in a circle.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdvancementService {

    static final int MAX_LEVEL = 30;

    static final int MAX_LEVELS_AT_ONCE = 10;

    static final long MAX_XP = 1_000_000_000_000L;

    static final String FIFTH_EDITION = "fifth-edition";

    /** The XP a 5th Edition character needs for levels 2 to 20. */
    private static final long[] FIFTH_EDITION_XP = {
            300, 900, 2_700, 6_500, 14_000, 23_000, 34_000, 48_000, 64_000,
            85_000, 100_000, 120_000, 140_000, 165_000, 195_000, 225_000, 265_000, 305_000, 355_000};

    private final AdvancementAwardRepository awards;

    private final PlayerCharacterRepository characters;

    private final CampaignMemberRepository members;

    private final CampaignRepository campaigns;

    private final LiveSessionService liveSessions;

    private final MapTokenService tokens;

    private final ApplicationEventPublisher events;

    private final Clock clock;

    public AdvancementResponse get(CampaignAccess access, User user) {
        Campaign campaign = access.campaign();
        return new AdvancementResponse(
                campaign.getAdvancement(),
                access.isOwnerOrDm(),
                characters.findByCampaignOrderByNameAsc(campaign).stream()
                        .map(character -> new AdvancementResponse.Character(
                                character.getPublicId(), character.getName(),
                                character.getOwner() == null ? null : name(character.getOwner()),
                                character.getOwner() != null && Objects.equals(character.getOwner().getId(), user.getId()),
                                character.getLevel(), character.getXp(), nextLevelAt(character)))
                        .toList(),
                awards.findTop200ByCampaignOrderByIdDesc(campaign).stream()
                        .map(award -> new AdvancementResponse.Award(
                                award.getPublicId(), award.getKind(), award.getReason(), award.getAwardedBy(), award.getCreatedAt(),
                                award.getShares().stream()
                                        .map(share -> new AdvancementResponse.Share(
                                                share.getCharacter() == null ? null : share.getCharacter().getPublicId(),
                                                share.getCharacterName(), share.getAmount()))
                                        .toList()))
                        .toList());
    }

    @Transactional
    public AdvancementResponse setMode(AdvancementModeRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lockAsGm(before, user);
        Campaign campaign = access.campaign();
        campaign.setAdvancement(request.mode());
        campaigns.saveAndFlush(campaign);
        tellTable(campaign);
        return get(access, user);
    }

    @Transactional
    public AdvancementResponse award(AwardRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lockAsGm(before, user);
        Campaign campaign = access.campaign();
        boolean xp = request.kind() == Kind.XP;
        if (xp && campaign.getAdvancement() != Advancement.XP) {
            throw new BadRequestException("This campaign advances by milestones. Switch it to XP first.");
        }
        if (!xp && request.amount() > MAX_LEVELS_AT_ONCE) {
            throw new BadRequestException("Award at most " + MAX_LEVELS_AT_ONCE + " levels at once");
        }
        if (!xp && request.split()) {
            throw new BadRequestException("Levels can't be split");
        }

        List<PlayerCharacter> chosen = lockCharacters(request.characters().stream()
                .map(AwardRequest.Recipient::characterId).toList(), campaign);
        long each = request.split() ? request.amount() / chosen.size() : request.amount();
        if (each == 0) {
            throw new BadRequestException("That is too little to split between " + chosen.size());
        }

        AdvancementAward award = new AdvancementAward();
        award.setCampaign(campaign);
        award.setKind(request.kind());
        award.setReason(blankToNull(request.reason()));
        award.setAwardedBy(name(user));
        award.setCreatedAt(clock.instant());
        for (PlayerCharacter character : chosen) {
            if (xp && character.getXp() + each > MAX_XP) {
                throw new ConflictException(character.getName() + " can't have more XP");
            }
            if (!xp && character.getLevel() + each > MAX_LEVEL) {
                throw new ConflictException(character.getName() + " can't go above level " + MAX_LEVEL);
            }
        }
        for (PlayerCharacter character : chosen) {
            if (xp) {
                character.setXp(character.getXp() + each);
            } else {
                character.setLevel(character.getLevel() + (int) each);
            }
            AdvancementShare share = new AdvancementShare();
            share.setAward(award);
            share.setCharacter(character);
            share.setCharacterName(character.getName());
            share.setAmount(each);
            award.getShares().add(share);
        }
        awards.save(award);
        characters.saveAllAndFlush(chosen);
        if (!xp) {
            chosen.forEach(tokens::characterChanged); // the sheet works things out from the level
        }

        liveSessions.announce(campaign, announcement(award, chosen, each));
        tellTable(campaign);
        return get(access, user);
    }

    /** Takes an award back from the characters still there, and forgets it. */
    @Transactional
    public AdvancementResponse takeBack(Long awardId, CampaignAccess before, User user) {
        CampaignAccess access = lockAsGm(before, user);
        Campaign campaign = access.campaign();
        AdvancementAward award = awards.lockByIdAndCampaign(awardId, campaign)
                .orElseThrow(() -> new NotFoundException("Award not found"));
        List<Long> ids = award.getShares().stream()
                .filter(share -> share.getCharacter() != null)
                .map(share -> share.getCharacter().getId())
                .toList();
        lockCharacters(ids, campaign);

        boolean levels = award.getKind() == Kind.LEVEL;
        List<PlayerCharacter> changed = new ArrayList<>();
        for (AdvancementShare share : award.getShares()) {
            PlayerCharacter character = share.getCharacter();
            if (character == null) {
                continue;
            }
            if (levels && character.getLevel() - share.getAmount() < 1) {
                throw new ConflictException(character.getName() + " is level " + character.getLevel() + " now, so "
                        + share.getAmount() + " can't be taken back");
            }
            if (!levels && character.getXp() < share.getAmount()) {
                throw new ConflictException(character.getName() + " has " + number(character.getXp()) + " XP now, so "
                        + number(share.getAmount()) + " can't be taken back");
            }
            changed.add(character);
        }
        for (AdvancementShare share : award.getShares()) {
            PlayerCharacter character = share.getCharacter();
            if (character == null) {
                continue;
            }
            if (levels) {
                character.setLevel(character.getLevel() - (int) share.getAmount());
            } else {
                character.setXp(character.getXp() - share.getAmount());
            }
        }
        characters.saveAllAndFlush(changed);
        awards.delete(award);
        awards.flush();
        if (levels) {
            changed.forEach(tokens::characterChanged);
        }
        tellTable(campaign);
        return get(access, user);
    }

    /** The XP the character needs for its next level, where its sheet's rules say so. */
    static Long nextLevelAt(PlayerCharacter character) {
        if (!FIFTH_EDITION.equals(character.getSheetTemplate().getTemplateKey())) {
            return null;
        }
        int level = character.getLevel();
        return level >= 1 && level <= FIFTH_EDITION_XP.length ? FIFTH_EDITION_XP[level - 1] : null;
    }

    // --- Locks ---

    private CampaignAccess lockAsGm(CampaignAccess before, User user) {
        CampaignMember member = members.lockByCampaignAndUser(before.campaign(), user)
                .orElseThrow(CampaignNotFoundException::new);
        CampaignAccess access = new CampaignAccess(before.campaign(), member.getRole());
        access.requireOwnerOrDm();
        return access;
    }

    /** In id order, so two awards to the same characters take turns. */
    private List<PlayerCharacter> lockCharacters(List<Long> ids, Campaign campaign) {
        Set<Long> distinct = new LinkedHashSet<>(ids);
        List<PlayerCharacter> locked = new ArrayList<>();
        distinct.stream().sorted().forEach(id -> locked.add(characters.lockByIdAndCampaign(id, campaign)
                .orElseThrow(() -> new NotFoundException("Character not found"))));
        locked.sort(Comparator.comparing(PlayerCharacter::getName, String.CASE_INSENSITIVE_ORDER));
        return locked;
    }

    // --- Telling ---

    private static String announcement(AdvancementAward award, List<PlayerCharacter> chosen, long each) {
        String who = names(chosen.stream().map(PlayerCharacter::getName).toList());
        String what = award.getKind() == Kind.LEVEL
                ? (each == 1 ? " gained a level" : " gained " + each + " levels")
                : " gained " + number(each) + " XP";
        if (chosen.size() > 1) {
            what += " each";
        }
        return who + what + (award.getReason() == null ? "." : ": " + award.getReason());
    }

    /** "Thorin", "Thorin and Lyra", "Thorin, Lyra and Mira". */
    static String names(List<String> names) {
        if (names.size() == 1) {
            return names.get(0);
        }
        return String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
    }

    /** Open pages load the characters, and with them this, again. */
    private void tellTable(Campaign campaign) {
        events.publishEvent(LiveDelivery.toTable(
                new LiveEvent(LiveEvent.Type.CHARACTERS_CHANGED, campaign.getPublicId(), null, null)));
    }

    // --- Helpers ---

    private static String name(User user) {
        return user.getDisplayName() != null ? user.getDisplayName() : user.getUsername();
    }

    private static String number(long number) {
        return String.format(Locale.ENGLISH, "%,d", number);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip().replaceAll("\\s+", " ");
    }
}
