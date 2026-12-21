package com.seanfulton.MythKeeper.campaign.character.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.dto.CharacterSettings;
import com.seanfulton.MythKeeper.campaign.character.dto.ClaimStatus;
import com.seanfulton.MythKeeper.campaign.character.dto.CreatePlayerCharacterRequest;
import com.seanfulton.MythKeeper.campaign.character.dto.PlayerCharacterResponse;
import com.seanfulton.MythKeeper.campaign.character.dto.UpdatePlayerCharacterRequest;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.image.ImageFile;
import com.seanfulton.MythKeeper.campaign.image.TokenImage;
import com.seanfulton.MythKeeper.campaign.image.TokenImageService;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.loot.service.LootService;
import com.seanfulton.MythKeeper.campaign.map.token.service.MapTokenService;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.CampaignNotFoundException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Player characters inside a campaign. Callers must already have checked that the user
 * is a member of the campaign (see CampaignService#getAccess) and pass that user's role in.
 *
 * <ul>
 *   <li>Every member can view every character.</li>
 *   <li>GMs (OWNER and DM) make characters for the party: unclaimed, or straight for a member.
 *       They can edit, assign, reserve, release and delete any character.</li>
 *   <li>A player claims an unclaimed character, up to the campaign's limit. From then on only that
 *       player and the GMs can edit or release it. Releasing puts it back, edits kept.</li>
 *   <li>A player can delete only a character they made themselves and still play.</li>
 * </ul>
 * Changes lock the character's row (after the membership's, where both are needed), so
 * simultaneous claims, edits and removals take turns.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlayerCharacterService {

    private final PlayerCharacterRepository repository;

    private final MapTokenService tokenService;

    private final TokenImageService images;

    private final LiveSessionService liveSessionService;

    private final LootService loot;

    private final CampaignMemberRepository memberRepository;

    private final CampaignRepository campaignRepository;

    private final ApplicationEventPublisher events;
    private final SheetTemplateService sheetTemplates;

    @Transactional
    public PlayerCharacterResponse createCharacter(
            CreatePlayerCharacterRequest request,
            Campaign campaign,
            User user,
            CampaignRole role
    ) {
        String ownerUsername = blankToNull(request.getOwnerUsername());
        User owner;

        if (Visibility.isGameMaster(role)) {
            owner = ownerUsername == null ? null : lockMember(campaign, ownerUsername);
        } else {
            if (ownerUsername != null && !ownerUsername.equals(user.getUsername())) {
                throw new ForbiddenException("Only a GM can make a character for someone else");
            }
            if (!campaign.isPlayersCreateCharacters()) {
                throw new ForbiddenException("In this campaign the GM makes the characters; claim one of theirs");
            }
            lockMembership(campaign, user);
            requireRoom(campaign, user);
            owner = user;
        }

        PlayerCharacter character = new PlayerCharacter();
        character.setCampaign(campaign);
        character.setCreatedBy(user);
        character.setSheetTemplate(request.getSheetTemplateId() == null
                ? sheetTemplates.basic() : sheetTemplates.get(request.getSheetTemplateId()));
        character.changeOwner(owner);
        character.setName(request.getName().trim());
        character.setRace(blankToNull(request.getRace()));
        character.setClassName(blankToNull(request.getClassName()));
        character.setLevel(request.getLevel() == null ? 1 : request.getLevel());
        character.setCreatureSize(request.getCreatureSize() == null ? CreatureSize.MEDIUM : request.getCreatureSize());
        character.setDescription(blankToNull(request.getDescription()));

        return changed(repository.save(character), user, role);
    }

    public List<PlayerCharacterResponse> getCharacters(
            Campaign campaign,
            User user,
            CampaignRole role
    ) {
        boolean canClaim = canClaimAnother(campaign, user, role);
        return repository.findByCampaignOrderByNameAsc(campaign)
                .stream()
                .map(character -> map(character, user, role, canClaim))
                .toList();
    }

    /**
     * The characters the user plays across every campaign they still belong to, for the
     * My Characters page.
     */
    public List<PlayerCharacterResponse> getCharactersForUser(User user) {
        List<CampaignMember> memberships = memberRepository.findMembershipsForUser(user);
        if (memberships.isEmpty()) {
            return List.of();
        }

        Map<Long, CampaignRole> roles = memberships.stream()
                .collect(Collectors.toMap(m -> m.getCampaign().getId(), CampaignMember::getRole));
        List<Campaign> campaigns = memberships.stream().map(CampaignMember::getCampaign).toList();

        return repository.findByOwnerAndCampaignInOrderByNameAsc(user, campaigns).stream()
                .map(character -> map(character, user, roles.get(character.getCampaign().getId()), false))
                .toList();
    }

    public PlayerCharacterResponse getCharacter(
            Long characterId,
            Campaign campaign,
            User user,
            CampaignRole role
    ) {
        PlayerCharacter character = repository.findByIdAndCampaign(characterId, campaign)
                .orElseThrow(() -> notFound(characterId));
        return map(character, user, role, canClaimAnother(campaign, user, role));
    }

    @Transactional
    public PlayerCharacterResponse updateCharacter(
            Long characterId,
            UpdatePlayerCharacterRequest request,
            Campaign campaign,
            User user,
            CampaignRole role
    ) {
        PlayerCharacter character = lock(characterId, campaign);
        if (!canEdit(character, user, role)) {
            throw new ForbiddenException("Only the player who claimed this character or a GM can change it");
        }

        character.setName(request.getName().trim());
        character.setRace(blankToNull(request.getRace()));
        character.setClassName(blankToNull(request.getClassName()));
        character.setLevel(request.getLevel());
        character.setDescription(blankToNull(request.getDescription()));
        if (request.getCreatureSize() != null) {
            character.setCreatureSize(request.getCreatureSize());
        }

        PlayerCharacter saved = repository.saveAndFlush(character);
        tokenService.characterChanged(saved); // its name, its size, and what the sheet works out from its level
        return changed(saved, user, role);
    }

    @Transactional
    public void deleteCharacter(
            Long characterId,
            Campaign campaign,
            User user,
            CampaignRole role
    ) {
        PlayerCharacter character = lock(characterId, campaign);
        if (!canDelete(character, user, role)) {
            throw new ForbiddenException(canEdit(character, user, role)
                    ? "Only a GM can delete a character you didn't make. You can release it instead."
                    : "Only a GM, or the player who made and plays this character, can delete it");
        }
        loot.returnToStash(character);
        tokenService.characterDeleted(character);
        repository.delete(character);
        images.delete(character.getImage());
        tellTable(campaign);
    }

    /** The picture. Every member sees every character, so its picture too. */
    public ImageFile image(Long characterId, Long imageId, Campaign campaign) {
        PlayerCharacter character = repository.findByIdAndCampaign(characterId, campaign)
                .orElseThrow(() -> notFound(characterId));
        return images.file(character.getImage(), imageId);
    }

    /** Gives the character a picture, or takes it away with null. Its tokens show it at once. */
    @Transactional
    public PlayerCharacterResponse setImage(
            Long characterId, byte[] data, Campaign campaign, User user, CampaignRole role) {
        PlayerCharacter character = lock(characterId, campaign);
        if (!canEdit(character, user, role)) {
            throw new ForbiddenException("Only the player who claimed this character or a GM can change it");
        }
        TokenImage previous = character.getImage();
        character.setImage(data == null ? null : images.store(data, campaign));

        PlayerCharacter saved = repository.saveAndFlush(character);
        tokenService.characterChanged(saved);
        images.delete(previous);
        return changed(saved, user, role);
    }

    // --- Claiming ---

    /**
     * A player takes an unclaimed character. If the GM approves claims, this only asks for it
     * (status PENDING), unless the GM had reserved it for this player.
     */
    @Transactional
    public PlayerCharacterResponse claim(Long characterId, Campaign campaign, User user, CampaignRole role) {
        if (Visibility.isGameMaster(role)) {
            throw new ForbiddenException("GMs assign characters instead of claiming them");
        }
        if (campaign.isClaimsLocked()) {
            throw new ConflictException("The GM has locked claims for now");
        }
        lockMembership(campaign, user);
        PlayerCharacter character = lock(characterId, campaign);

        if (isSame(character.getOwner(), user)) {
            throw new ConflictException("You already play " + character.getName());
        }
        if (character.getOwner() != null) {
            throw new ConflictException(character.getName() + " was already claimed by " + name(character.getOwner()));
        }
        if (isSame(character.getClaimRequestedBy(), user)) {
            throw new ConflictException("You already asked for " + character.getName() + "; the GM has to approve it");
        }
        if (character.getClaimRequestedBy() != null) {
            throw new ConflictException(
                    name(character.getClaimRequestedBy()) + " already asked for " + character.getName());
        }
        boolean reservedForMe = isSame(character.getReservedFor(), user);
        if (character.getReservedFor() != null && !reservedForMe) {
            throw new ConflictException(character.getName() + " is reserved for another player");
        }
        requireRoom(campaign, user);

        if (campaign.isClaimsNeedApproval() && !reservedForMe) {
            character.setClaimRequestedBy(user);
            return changed(repository.saveAndFlush(character), user, role);
        }
        return changeOwner(character, user, name(user) + " claimed " + character.getName() + ".", user, role);
    }

    /**
     * Puts a claimed character back in the pool, or withdraws the player's own pending claim.
     * The claimer can do it unless claims are locked; a GM always can.
     */
    @Transactional
    public PlayerCharacterResponse release(Long characterId, Campaign campaign, User user, CampaignRole role) {
        PlayerCharacter character = lock(characterId, campaign);
        boolean gm = Visibility.isGameMaster(role);

        if (isSame(character.getClaimRequestedBy(), user)) {
            character.setClaimRequestedBy(null);
            return changed(repository.saveAndFlush(character), user, role);
        }
        if (!gm && !isSame(character.getOwner(), user)) {
            throw new ForbiddenException("Only the player who claimed this character or a GM can release it");
        }
        if (character.getOwner() == null) {
            throw new ConflictException(character.getName() + " isn't claimed");
        }
        if (!gm && campaign.isClaimsLocked()) {
            throw new ConflictException("The GM has locked claims for now");
        }
        return changeOwner(character, null, name(user) + " released " + character.getName() + ".", user, role);
    }

    /** GM: gives the character to a member, whatever the limit says, or to nobody. */
    @Transactional
    public PlayerCharacterResponse assign(
            Long characterId, String username, Campaign campaign, User user, CampaignRole role) {
        requireGm(role);
        if (blankToNull(username) == null) {
            return release(characterId, campaign, user, role);
        }
        User member = lockMember(campaign, username);
        PlayerCharacter character = lock(characterId, campaign);
        if (isSame(character.getOwner(), member)) {
            return map(character, user, role, false);
        }
        return changeOwner(character, member, name(member) + " now plays " + character.getName() + ".", user, role);
    }

    /** GM: lets only this member claim the character, or (null) anyone again. */
    @Transactional
    public PlayerCharacterResponse reserve(
            Long characterId, String username, Campaign campaign, User user, CampaignRole role) {
        requireGm(role);
        User member = blankToNull(username) == null ? null : lockMember(campaign, username);
        PlayerCharacter character = lock(characterId, campaign);
        if (character.getOwner() != null) {
            throw new ConflictException("Release " + character.getName() + " before reserving it");
        }
        character.setReservedFor(member);
        if (member != null && !isSame(character.getClaimRequestedBy(), member)) {
            character.setClaimRequestedBy(null);
        }
        return changed(repository.saveAndFlush(character), user, role);
    }

    /** GM: accepts or declines a pending claim. */
    @Transactional
    public PlayerCharacterResponse answerClaim(
            Long characterId, boolean approve, Campaign campaign, User user, CampaignRole role) {
        requireGm(role);
        PlayerCharacter character = lock(characterId, campaign);
        User player = character.getClaimRequestedBy();
        if (player == null) {
            throw new ConflictException("Nobody is waiting for " + character.getName() + " any more");
        }
        if (!approve) {
            character.setClaimRequestedBy(null);
            return changed(repository.saveAndFlush(character), user, role);
        }
        return changeOwner(character, player, name(player) + " claimed " + character.getName() + ".", user, role);
    }

    /** When a member leaves: their characters, reservations and pending claims are given up. */
    @Transactional
    public void releaseAllOf(Campaign campaign, User member) {
        List<PlayerCharacter> characters = repository.lockAllTiedTo(campaign, member);
        if (characters.isEmpty()) {
            return;
        }
        for (PlayerCharacter character : characters) {
            if (isSame(character.getOwner(), member)) {
                character.changeOwner(null);
                tokenService.characterChanged(character);
                continue;
            }
            if (isSame(character.getReservedFor(), member)) {
                character.setReservedFor(null);
            }
            if (isSame(character.getClaimRequestedBy(), member)) {
                character.setClaimRequestedBy(null);
            }
        }
        repository.saveAll(characters);
        tellTable(campaign);
    }

    // --- Settings ---

    @Transactional
    public CharacterSettings updateSettings(CharacterSettings settings, Campaign campaign, CampaignRole role) {
        requireGm(role);
        campaign.setMaxCharactersPerPlayer(settings.maxPerPlayer());
        campaign.setClaimsLocked(settings.claimsLocked());
        campaign.setClaimsNeedApproval(settings.claimsNeedApproval());
        campaign.setPlayersCreateCharacters(settings.playersCreate());
        Campaign saved = campaignRepository.save(campaign);
        tellTable(saved);
        return CharacterSettings.of(saved);
    }

    // --- Rules ---

    public static boolean canEdit(PlayerCharacter character, User user, CampaignRole role) {
        return Visibility.isGameMaster(role) || isSame(character.getOwner(), user);
    }

    static boolean canDelete(PlayerCharacter character, User user, CampaignRole role) {
        return Visibility.isGameMaster(role)
                || (isSame(character.getOwner(), user) && isSame(character.getCreatedBy(), user));
    }

    private static boolean canRelease(PlayerCharacter character, User user, CampaignRole role) {
        if (isSame(character.getClaimRequestedBy(), user)) {
            return true;
        }
        return character.getOwner() != null && (Visibility.isGameMaster(role)
                || (isSame(character.getOwner(), user) && !character.getCampaign().isClaimsLocked()));
    }

    /** Whether the user could claim some character now, before looking at which one. */
    private boolean canClaimAnother(Campaign campaign, User user, CampaignRole role) {
        return !Visibility.isGameMaster(role)
                && !campaign.isClaimsLocked()
                && repository.countTakenBy(campaign, user) < campaign.getMaxCharactersPerPlayer();
    }

    private void requireRoom(Campaign campaign, User user) {
        int max = campaign.getMaxCharactersPerPlayer();
        if (repository.countTakenBy(campaign, user) >= max) {
            throw new ConflictException(max == 1
                    ? "You already have a character in this campaign (or a claim waiting). Release it to take another."
                    : "You already have " + max + " characters in this campaign, the most the GM allows");
        }
    }

    private static void requireGm(CampaignRole role) {
        if (!Visibility.isGameMaster(role)) {
            throw new ForbiddenException("Only the campaign owner or DM can perform this action");
        }
    }

    // --- Locks ---

    private void lockMembership(Campaign campaign, User user) {
        memberRepository.lockByCampaignAndUser(campaign, user)
                .orElseThrow(CampaignNotFoundException::new);
    }

    private User lockMember(Campaign campaign, String username) {
        User member = memberRepository.findByCampaignAndUser_Username(campaign, username.trim())
                .map(CampaignMember::getUser)
                .orElseThrow(() -> new BadRequestException("Not a member of this campaign: " + username.trim()));
        lockMembership(campaign, member);
        return member;
    }

    private PlayerCharacter lock(Long characterId, Campaign campaign) {
        // Scoped by campaign so an id from another campaign reads as "not found".
        return repository.lockByIdAndCampaign(characterId, campaign).orElseThrow(() -> notFound(characterId));
    }

    // --- Helpers ---

    private PlayerCharacterResponse changeOwner(
            PlayerCharacter character, User owner, String announcement, User user, CampaignRole role) {
        User previous = character.getOwner();
        character.changeOwner(owner);
        PlayerCharacter saved = repository.saveAndFlush(character);
        tokenService.characterChanged(saved);
        tokenService.ownerChanged(saved, previous);
        liveSessionService.announce(saved.getCampaign(), announcement);
        return changed(saved, user, role);
    }

    private PlayerCharacterResponse changed(PlayerCharacter character, User user, CampaignRole role) {
        tellTable(character.getCampaign());
        return map(character, user, role, canClaimAnother(character.getCampaign(), user, role));
    }

    /** Open live pages load the characters and the "speak as" choices again. */
    private void tellTable(Campaign campaign) {
        events.publishEvent(LiveDelivery.toTable(
                new LiveEvent(LiveEvent.Type.CHARACTERS_CHANGED, campaign.getPublicId(), null, null)));
    }

    private static NotFoundException notFound(Long characterId) {
        return new NotFoundException("Character not found");
    }

    private static boolean isSame(User a, User b) {
        return a != null && b != null && Objects.equals(a.getId(), b.getId());
    }

    private static String username(User user) {
        return user == null ? null : user.getUsername();
    }

    private static String name(User user) {
        if (user == null) {
            return null;
        }
        return user.getDisplayName() != null ? user.getDisplayName() : user.getUsername();
    }

    private PlayerCharacterResponse map(
            PlayerCharacter character, User user, CampaignRole role, boolean canClaim) {
        User owner = character.getOwner();
        User reservedFor = character.getReservedFor();
        User requestedBy = character.getClaimRequestedBy();
        return PlayerCharacterResponse.builder()
                .id(character.getPublicId())
                .campaignId(character.getCampaign().getPublicId())
                .campaignName(character.getCampaign().getName())
                .name(character.getName())
                .race(character.getRace())
                .className(character.getClassName())
                .level(character.getLevel())
                .xp(character.getXp())
                .creatureSize(character.getCreatureSize())
                .imageId(character.getImage() == null ? null : character.getImage().getPublicId())
                .description(character.getDescription())
                .summary(sheetTemplates.summary(character))
                .claimStatus(owner != null ? ClaimStatus.CLAIMED
                        : requestedBy != null ? ClaimStatus.PENDING : ClaimStatus.UNCLAIMED)
                .ownerUsername(username(owner))
                .ownerDisplayName(name(owner))
                .claimedAt(character.getClaimedAt())
                .reservedForUsername(username(reservedFor))
                .reservedForDisplayName(name(reservedFor))
                .requestedByUsername(username(requestedBy))
                .requestedByDisplayName(name(requestedBy))
                .editable(canEdit(character, user, role))
                .claimable(canClaim && owner == null && requestedBy == null
                        && (reservedFor == null || isSame(reservedFor, user)))
                .canRelease(canRelease(character, user, role))
                .canDelete(canDelete(character, user, role))
                .createdAt(character.getCreatedAt())
                .updatedAt(character.getUpdatedAt())
                .build();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
