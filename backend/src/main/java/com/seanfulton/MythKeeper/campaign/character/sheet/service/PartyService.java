package com.seanfulton.MythKeeper.campaign.character.sheet.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.PartyMemberResponse;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetRoles;
import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/** What a GM needs to know of every character at the table, and a player of their own, whatever the game. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PartyService {

    private final PlayerCharacterRepository repository;
    private final SheetTemplateService templates;

    /** The characters the user may change, so nothing private reaches another player. */
    public List<PartyMemberResponse> party(CampaignAccess access, User user) {
        return repository.findByCampaignOrderByNameAsc(access.campaign()).stream()
                .filter(character -> PlayerCharacterService.canEdit(character, user, access.role()))
                .map(this::map)
                .toList();
    }

    private PartyMemberResponse map(PlayerCharacter character) {
        SheetTemplate template = character.getSheetTemplate();
        SheetRoles roles = templates.roles(character);
        List<SheetDefinition.Rest> rests = templates.compiled(template).definition().rests();
        return new PartyMemberResponse(
                character.getPublicId(),
                character.getName(),
                character.getCampaign().getPublicId(),
                new PartyMemberResponse.Template(template.getPublicId(), template.getName(), template.getVersion()),
                templates.summary(character),
                roles.defense(),
                roles.hp(),
                !roles.hasConditions() ? null : new PartyMemberResponse.Conditions(roles.conditionField(),
                        roles.conditionList().name(), roles.conditionList().rounds(), roles.conditionRows()),
                rests == null ? List.of() : rests.stream()
                        .map(rest -> new PartyMemberResponse.Rest(rest.key(), rest.label())).toList());
    }
}
