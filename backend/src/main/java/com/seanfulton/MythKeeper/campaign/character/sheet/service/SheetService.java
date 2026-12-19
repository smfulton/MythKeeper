package com.seanfulton.MythKeeper.campaign.character.sheet.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetResponse;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.UpdateSheetRequest;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.CompiledTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.FieldType;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.ProfileField;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Field;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetValues;
import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.map.token.service.MapTokenService;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Characters' sheets. Callers must already have checked that the user is a member of the campaign
 * and pass that user's role in. Editing follows PlayerCharacterService#canEdit. Every member sees an
 * unclaimed character's whole sheet, to choose one; another player's character shows only its
 * public part.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SheetService {

    /** The stored JSON. Far more than a sheet needs. */
    static final int MAX_STORED = 200_000;

    private final PlayerCharacterRepository repository;
    private final SheetTemplateService templates;
    private final MapTokenService tokenService;
    private final ApplicationEventPublisher events;

    public SheetResponse getSheet(Long characterId, Campaign campaign, User user, CampaignRole role) {
        PlayerCharacter character = repository.findByIdAndCampaign(characterId, campaign)
                .orElseThrow(SheetService::notFound);
        return map(character, user, role);
    }

    /** Changes the given fields and leaves the others, so two people can edit at once. */
    @Transactional
    public SheetResponse updateSheet(
            Long characterId, UpdateSheetRequest request, Campaign campaign, User user, CampaignRole role) {

        PlayerCharacter character = lockToEdit(characterId, campaign, user, role);
        SheetTemplate template = character.getSheetTemplate();
        SheetTemplateService.requireCurrent(template, request.templateId(), request.templateVersion());

        CompiledTemplate compiled = templates.compiled(template);
        Map<String, Object> saved = templates.values(character);
        Map<String, Object> stored = SheetTemplateService.storedValues(character);
        List<String> conflicts = new ArrayList<>();
        request.values().forEach((key, given) -> {
            Field field = compiled.fields().get(key);
            if (field == null) {
                throw new BadRequestException("This sheet has no field " + key);
            }
            Object value = SheetValues.check(compiled, field, given);
            if (request.shown() != null) {
                Merged merged = merge(field, SheetValues.check(compiled, field, request.shown().get(key)), saved.get(key), value);
                if (merged.conflict()) {
                    conflicts.add(field.label());
                    return;
                }
                value = merged.value();
            }
            if (field.profile() != null) {
                if (value == null && field.profile() == ProfileField.LEVEL) {
                    throw new BadRequestException(field.label() + " can't be empty");
                }
                SheetTemplateService.setProfileValue(character, field, value);
            } else if (value == null) {
                stored.remove(key);
            } else {
                stored.put(key, value);
            }
        });

        if (!conflicts.isEmpty()) {
            throw new ConflictException("Changed by someone else meanwhile: " + String.join(", ", conflicts)
                    + ". Nothing is saved yet. Save again to keep yours.");
        }
        setStored(character, stored);
        return map(save(character, campaign), user, role);
    }

    private record Merged(Object value, boolean conflict) {}

    /**
     * What to save when the page showed one thing and something else is saved by now. The two parts
     * of a resource are compared apart: one person may raise its maximum while another takes from it.
     */
    private static Merged merge(Field field, Object shown, Object saved, Object value) {
        if (Objects.equals(shown, saved) || Objects.equals(value, saved)) {
            return new Merged(value, false);
        }
        if (field.type() != FieldType.RESOURCE) {
            return new Merged(value, true);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (String name : List.of("current", "max")) {
            Object was = part(shown, name);
            Object is = part(saved, name);
            Object wanted = part(value, name);
            if (!Objects.equals(was, is) && !Objects.equals(wanted, is) && !Objects.equals(wanted, was)) {
                return new Merged(value, true);
            }
            Object kept = Objects.equals(wanted, was) ? is : wanted;
            if (kept != null) {
                result.put(name, kept);
            }
        }
        return new Merged(result.isEmpty() ? null : result, false);
    }

    private static Object part(Object resource, String name) {
        return resource instanceof Map<?, ?> map ? map.get(name) : null;
    }

    /**
     * Stores what play changed: the values of SheetTemplateService#values with the changes in them,
     * none of them to the profile. The caller has locked the character.
     */
    SheetResponse saveValues(PlayerCharacter character, Map<String, Object> values, Campaign campaign, User user, CampaignRole role) {
        Map<String, Object> before = templates.values(character);
        Map<String, Object> stored = SheetTemplateService.storedValues(character);
        templates.compiled(character.getSheetTemplate()).fields().keySet().forEach(key -> {
            Object value = values.get(key);
            if (Objects.equals(value, before.get(key))) {
                return;
            }
            if (value == null) {
                stored.remove(key);
            } else {
                stored.put(key, value);
            }
        });
        setStored(character, stored);
        return map(save(character, campaign), user, role);
    }

    private static void setStored(PlayerCharacter character, Map<String, Object> stored) {
        String json = SheetTemplateService.toJson(stored);
        if (json.length() > MAX_STORED) {
            throw new BadRequestException("This sheet holds too much text");
        }
        character.setSheetValues(json);
    }

    /** Another template for the character; what was filled in on this one is kept for a return. */
    @Transactional
    public SheetResponse changeTemplate(
            Long characterId, Long templateId, Campaign campaign, User user, CampaignRole role) {

        PlayerCharacter character = lockToEdit(characterId, campaign, user, role);
        SheetTemplate template = templates.get(templateId);
        if (template.getId().equals(character.getSheetTemplate().getId())) {
            return map(character, user, role);
        }
        SheetTemplateService.change(character, template);
        return map(save(character, campaign), user, role);
    }

    /** The character, locked until the transaction ends, for someone who may change it. */
    PlayerCharacter lockToEdit(Long characterId, Campaign campaign, User user, CampaignRole role) {
        PlayerCharacter character = repository.lockByIdAndCampaign(characterId, campaign)
                .orElseThrow(SheetService::notFound);
        if (!PlayerCharacterService.canEdit(character, user, role)) {
            throw new ForbiddenException("Only the player who claimed this character or a GM can change it");
        }
        return character;
    }

    private PlayerCharacter save(PlayerCharacter character, Campaign campaign) {
        PlayerCharacter saved = repository.saveAndFlush(character);
        tokenService.characterChanged(saved);
        events.publishEvent(LiveDelivery.toTable(
                new LiveEvent(LiveEvent.Type.CHARACTERS_CHANGED, campaign.getPublicId(), null, null)));
        return saved;
    }

    private SheetResponse map(PlayerCharacter character, User user, CampaignRole role) {
        SheetTemplate template = character.getSheetTemplate();
        CompiledTemplate compiled = templates.compiled(template);
        Map<String, Object> values = templates.values(character);
        Map<String, Double> computed = compiled.compute(values);
        String summary = compiled.summary(values);

        boolean editable = PlayerCharacterService.canEdit(character, user, role);
        boolean partial = !editable && character.getOwner() != null;
        if (partial) {
            values = new LinkedHashMap<>(values);
            values.keySet().removeIf(key -> !compiled.isPublic(key));
            computed = new LinkedHashMap<>(computed);
            computed.keySet().removeIf(name -> !compiled.isPublic(name));
        }

        return new SheetResponse(
                character.getPublicId(),
                character.getName(),
                character.getCampaign().getPublicId(),
                character.getCampaign().getName(),
                summary,
                new SheetResponse.Template(template.getPublicId(), template.getName(), template.getVersion(),
                        partial ? compiled.publicDefinition() : compiled.definition()),
                values,
                computed,
                editable,
                partial);
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Character not found");
    }
}
