package com.seanfulton.MythKeeper.campaign.character.service;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.dto.CreatePlayerCharacterRequest;
import com.seanfulton.MythKeeper.campaign.character.dto.PlayerCharacterResponse;
import com.seanfulton.MythKeeper.campaign.character.dto.UpdatePlayerCharacterRequest;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Player characters inside a campaign. Callers must already have checked that the user
 * is a member of the campaign (see CampaignService#getCampaignEntityForUser) and pass
 * that user's role in.
 *
 * Rules: any member can create and view characters; a character can be edited or
 * deleted by its owner, or by the campaign's OWNER or DM.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlayerCharacterService {

    private final PlayerCharacterRepository repository;

    @Transactional
    public PlayerCharacterResponse createCharacter(
            CreatePlayerCharacterRequest request,
            Campaign campaign,
            User owner,
            CampaignRole role
    ) {
        PlayerCharacter character = new PlayerCharacter();
        character.setCampaign(campaign);
        character.setOwner(owner);
        character.setName(request.getName().trim());
        character.setRace(blankToNull(request.getRace()));
        character.setClassName(blankToNull(request.getClassName()));
        character.setLevel(request.getLevel() == null ? 1 : request.getLevel());
        character.setDescription(blankToNull(request.getDescription()));

        return map(repository.save(character), owner, role);
    }

    public List<PlayerCharacterResponse> getCharacters(
            Campaign campaign,
            User user,
            CampaignRole role
    ) {
        return repository.findByCampaignOrderByNameAsc(campaign)
                .stream()
                .map(character -> map(character, user, role))
                .toList();
    }

    public PlayerCharacterResponse getCharacter(
            Long characterId,
            Campaign campaign,
            User user,
            CampaignRole role
    ) {
        return map(find(characterId, campaign), user, role);
    }

    @Transactional
    public PlayerCharacterResponse updateCharacter(
            Long characterId,
            UpdatePlayerCharacterRequest request,
            Campaign campaign,
            User user,
            CampaignRole role
    ) {
        PlayerCharacter character = find(characterId, campaign);
        requireCanEdit(character, user, role);

        character.setName(request.getName().trim());
        character.setRace(blankToNull(request.getRace()));
        character.setClassName(blankToNull(request.getClassName()));
        character.setLevel(request.getLevel());
        character.setDescription(blankToNull(request.getDescription()));

        return map(repository.saveAndFlush(character), user, role);
    }

    @Transactional
    public void deleteCharacter(
            Long characterId,
            Campaign campaign,
            User user,
            CampaignRole role
    ) {
        PlayerCharacter character = find(characterId, campaign);
        requireCanEdit(character, user, role);
        repository.delete(character);
    }

    static boolean canEdit(PlayerCharacter character, User user, CampaignRole role) {
        return role == CampaignRole.OWNER
                || role == CampaignRole.DM
                || Objects.equals(character.getOwner().getId(), user.getId());
    }

    private PlayerCharacter find(Long characterId, Campaign campaign) {
        // Scoped by campaign so an id from another campaign reads as "not found".
        return repository.findByIdAndCampaign(characterId, campaign)
                .orElseThrow(() -> new NotFoundException("Character not found: " + characterId));
    }

    private void requireCanEdit(PlayerCharacter character, User user, CampaignRole role) {
        if (!canEdit(character, user, role)) {
            throw new ForbiddenException(
                    "Only the character's owner, the campaign owner, or the DM can change this character"
            );
        }
    }

    private PlayerCharacterResponse map(PlayerCharacter character, User user, CampaignRole role) {
        return PlayerCharacterResponse.builder()
                .id(character.getId())
                .campaignId(character.getCampaign().getId())
                .name(character.getName())
                .race(character.getRace())
                .className(character.getClassName())
                .level(character.getLevel())
                .description(character.getDescription())
                .ownerUsername(character.getOwner().getUsername())
                .ownerDisplayName(character.getOwner().getDisplayName())
                .editable(canEdit(character, user, role))
                .createdAt(character.getCreatedAt())
                .updatedAt(character.getUpdatedAt())
                .build();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
