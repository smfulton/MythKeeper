package com.seanfulton.MythKeeper.campaign.character.sheet.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetPlayRequest;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetPlayRequest.Action;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetResponse;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetRestRequest;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetRestResponse;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.CompiledTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.FieldType;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Column;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Field;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Rest;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetPlay;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetPlay.Recovery;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetRoles;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetValues;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;

/**
 * What changes on a sheet during play, with or without a live session, for those who may edit it.
 * The character is locked and the result worked out from what is saved, so two changes at the same
 * moment both count and nobody overwrites what they haven't seen.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SheetPlayService {

    private final PlayerCharacterRepository repository;
    private final SheetTemplateService templates;
    private final SheetService sheets;
    private final EntityManager entityManager;

    @Transactional
    public SheetResponse play(Long characterId, SheetPlayRequest request, CampaignAccess access, User user) {
        PlayerCharacter character = sheets.lockToEdit(characterId, access.campaign(), user, access.role());
        SheetTemplateService.requireCurrent(character.getSheetTemplate(), request.templateId(), request.templateVersion());

        CompiledTemplate template = templates.compiled(character.getSheetTemplate());
        Map<String, Object> values = templates.values(character);
        Field field = template.fields().get(request.field());
        if (field == null || (request.column() != null && field.type() != FieldType.LIST)) {
            throw cantPlay();
        }
        Column column = request.column() == null ? null : CompiledTemplate.column(field, request.column());
        if ((request.column() != null && column == null) || !SheetPlay.inPlay(field, column)) {
            throw cantPlay();
        }

        SheetPlay play = new SheetPlay(template, values);
        switch (request.action()) {
            case CHANGE -> change(play, template, values, field, column, request);
            case SET -> {
                if (field.type() != FieldType.NUMBER && field.type() != FieldType.TEXT && field.type() != FieldType.CHECKBOX) {
                    throw cantPlay();
                }
                Object value = SheetValues.check(template, field, request.value());
                Object saved = values.get(field.key());
                if (!Objects.equals(saved, value) && !Objects.equals(saved, SheetValues.check(template, field, request.shown()))) {
                    throw changed();
                }
                play.putValue(field, value);
            }
            case ADD_ROW, REMOVE_ROW -> {
                if (field.type() != FieldType.LIST || column != null || request.row() == null) {
                    throw cantPlay();
                }
                if (request.action() == Action.ADD_ROW) {
                    if (SheetValues.check(template, field, List.of(request.row())) == null) {
                        throw new BadRequestException("Fill in something to add to " + field.label());
                    }
                    play.addRow(field, request.row());
                } else {
                    play.removeRow(field, savedRow(template, field, values, request.row()));
                }
            }
        }
        return sheets.saveValues(character, values, access.campaign(), user, access.role());
    }

    private static void change(SheetPlay play, CompiledTemplate template, Map<String, Object> values,
            Field field, Column column, SheetPlayRequest request) {
        Double amount = request.amount();
        if (amount == null || amount == 0) {
            throw new BadRequestException("Enter how much " + field.label() + " changes");
        }
        Map<String, Object> before = Map.copyOf(values);
        String label = field.label();
        if (column != null) {
            if (request.row() == null) {
                throw cantPlay();
            }
            play.changeCell(field, column, savedRow(template, field, values, request.row()), amount);
            label = column.label();
        } else if (field.type() == FieldType.RESOURCE || field.type() == FieldType.TRACK || field.type() == FieldType.NUMBER) {
            play.change(field, amount);
        } else {
            throw cantPlay();
        }
        // Someone else may have used the last one.
        if (before.equals(values)) {
            throw new ConflictException(label + (amount < 0 ? ": there is nothing left to take" : ": it can't go higher"));
        }
    }

    /** What the rest would give back now. Only for those who may take it. */
    public SheetRestResponse preview(Long characterId, String restKey, CampaignAccess access, User user) {
        PlayerCharacter character = repository.findByIdAndCampaign(characterId, access.campaign())
                .orElseThrow(() -> new NotFoundException("Character not found"));
        if (!PlayerCharacterService.canEdit(character, user, access.role())) {
            throw new ForbiddenException("Only the player who claimed this character or a GM can rest with it");
        }
        CompiledTemplate template = templates.compiled(character.getSheetTemplate());
        Rest rest = rest(template, restKey);
        return new SheetRestResponse(rest.key(), rest.label(),
                new SheetPlay(template, templates.values(character)).recoveries(rest));
    }

    @Transactional
    public SheetResponse rest(Long characterId, String restKey, SheetRestRequest request, CampaignAccess access, User user) {
        PlayerCharacter character = sheets.lockToEdit(characterId, access.campaign(), user, access.role());
        SheetTemplateService.requireCurrent(character.getSheetTemplate(), request.templateId(), request.templateVersion());

        CompiledTemplate template = templates.compiled(character.getSheetTemplate());
        Map<String, Object> values = templates.values(character);
        SheetPlay play = new SheetPlay(template, values);
        List<Recovery> changes = play.recoveries(rest(template, restKey));
        if (!changes.equals(request.shown())) {
            throw changed();
        }
        for (int i = 0; i < changes.size(); i++) {
            if (request.skip() == null || !request.skip().contains(i)) {
                play.recover(changes.get(i));
            }
        }
        return sheets.saveValues(character, values, access.campaign(), user, access.role());
    }

    /**
     * The character's turn in a combat has ended: its timed conditions have a round less. The caller has
     * checked that the user may end the turn. Returns false when the sheet doesn't keep the conditions.
     */
    @Transactional
    public boolean endTurn(PlayerCharacter character, CampaignAccess access, User user) {
        // It was read before it is locked here, and may have been changed in between.
        entityManager.refresh(character, LockModeType.PESSIMISTIC_WRITE);
        Map<String, Object> values = templates.values(character);
        SheetRoles roles = new SheetRoles(templates.compiled(character.getSheetTemplate()), values);
        if (!roles.hasConditions()) {
            return false;
        }
        if (roles.endTurn()) {
            sheets.saveValues(character, values, access.campaign(), user, access.role());
        }
        return true;
    }

    private static Rest rest(CompiledTemplate template, String key) {
        List<Rest> rests = template.definition().rests();
        return (rests == null ? List.<Rest>of() : rests).stream()
                .filter(rest -> rest.key().equals(key))
                .findFirst().orElseThrow(() -> new NotFoundException("This sheet has no such rest"));
    }

    private static int savedRow(CompiledTemplate template, Field list, Map<String, Object> values, Map<String, Object> shown) {
        int row = SheetValues.rowLike(template, list, values, shown);
        if (row < 0) {
            throw changed();
        }
        return row;
    }

    private static ConflictException changed() {
        return new ConflictException("This sheet has changed meanwhile, so nothing was done. Look again and try again.");
    }

    private static BadRequestException cantPlay() {
        return new BadRequestException("That can't be changed on this sheet without editing it");
    }
}
