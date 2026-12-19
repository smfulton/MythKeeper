package com.seanfulton.MythKeeper.campaign.character.sheet.service;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetRollRequest;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetRollRequest.Edge;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetRollResponse;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.CompiledTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.FieldType;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Column;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Critical;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Field;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Roll;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Rolls;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetValues;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveMessageResponse;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.dice.DiceRoll;
import com.seanfulton.MythKeeper.dice.DiceRoller;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Rolls from a character's sheet into the live chat, for those who may edit it: its player and the
 * GMs. The request says which value; the dice are worked out here from what is saved.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SheetRollService {

    private static final Rolls NO_RULES = new Rolls(null, null);

    private final PlayerCharacterRepository repository;
    private final SheetTemplateService templates;
    private final LiveSessionService liveSessionService;

    /** A roll, with its label and its dice before advantage or a critical hit. */
    private record Ready(Roll roll, String label, String dice, boolean isDamage) {}

    @Transactional
    public SheetRollResponse roll(Long characterId, SheetRollRequest request, CampaignAccess access, User user) {
        PlayerCharacter character = repository.findByIdAndCampaign(characterId, access.campaign())
                .orElseThrow(() -> new NotFoundException("Character not found"));
        if (!PlayerCharacterService.canEdit(character, user, access.role())) {
            throw new ForbiddenException("You can only roll from your own character's sheet");
        }
        SheetTemplateService.requireCurrent(character.getSheetTemplate(), request.templateId(), request.templateVersion());

        CompiledTemplate template = templates.compiled(character.getSheetTemplate());
        Rolls rules = template.definition().rolls() == null ? NO_RULES : template.definition().rolls();
        Ready ready = ready(template, templates.values(character), request);
        if (ready.dice() == null) {
            throw new BadRequestException(ready.label() + " has nothing to roll");
        }

        String dice = ready.dice();
        String label = ready.label();
        if (request.edge() != null && request.edge() != Edge.NONE) {
            if (rules.advantage() == null) {
                throw new BadRequestException("This sheet's game has no advantage or disadvantage");
            }
            dice = DiceRoller.withEdge(dice, rules.advantage(), request.edge() == Edge.ADVANTAGE);
        }
        if (Boolean.TRUE.equals(request.critical())) {
            if (!ready.isDamage() || rules.critical() == null) {
                throw new BadRequestException(ready.label() + " has no critical damage");
            }
            dice = switch (rules.critical().damage()) {
                case DOUBLE_DICE -> DiceRoller.withDoubleDice(dice);
            };
            label += " · Critical hit";
        }

        LiveAudience audience = (request.mode() == null ? SheetRollRequest.Mode.EVERYONE : request.mode()).audience();
        LiveMessageResponse message = liveSessionService.rollFor(character, label, dice, audience, access, user);
        boolean critical = ready.roll().damage() != null
                && isCritical(message.rollDetail().rolls().getFirst(), rules.critical());
        return new SheetRollResponse(message, critical);
    }

    private static Ready ready(CompiledTemplate template, Map<String, Object> values, SheetRollRequest request) {
        Field field = template.fields().get(request.field());
        if (field == null) {
            throw cantRoll();
        }
        if (field.type() != FieldType.LIST) {
            Roll roll = field.roll();
            if (roll == null || request.column() != null) {
                throw cantRoll();
            }
            return new Ready(roll, roll.label() == null ? field.label() : roll.label(),
                    template.dice(roll, values, Map.of()), false);
        }

        Column column = field.columns().stream()
                .filter(candidate -> candidate.key().equals(request.column()) && candidate.roll() != null)
                .findFirst().orElseThrow(SheetRollService::cantRoll);
        Map<String, Object> row = savedRow(template, field, values, request.row());
        boolean isDamage = field.columns().stream()
                .anyMatch(other -> other.roll() != null && column.key().equals(other.roll().damage()));
        return new Ready(column.roll(), template.rollLabel(column, row), template.dice(column.roll(), values, row), isDamage);
    }

    /** The saved row that is the same as the one on the page. Rows have no key, and may have moved. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> savedRow(
            CompiledTemplate template, Field list, Map<String, Object> values, Map<String, Object> shown) {
        if (shown == null) {
            throw new BadRequestException("Choose a row to roll");
        }
        // Read like a saved one, so that equal numbers are equal.
        Object given = SheetValues.check(template, list, List.of(shown));
        if (given != null && values.get(list.key()) instanceof List<?> rows) {
            Object wanted = ((List<?>) given).getFirst();
            for (Object row : rows) {
                if (row.equals(wanted)) {
                    return (Map<String, Object>) row;
                }
            }
        }
        throw new ConflictException("This sheet has changed, so nothing was rolled. Try again.");
    }

    private static boolean isCritical(DiceRoll roll, Critical rule) {
        return rule != null && roll.terms().stream()
                .filter(term -> term.dice() != null)
                .findFirst()
                .map(term -> term.dice().stream().anyMatch(die -> die.kept() && die.value() >= rule.from()))
                .orElse(false);
    }

    private static BadRequestException cantRoll() {
        return new BadRequestException("That can't be rolled on this sheet");
    }
}
