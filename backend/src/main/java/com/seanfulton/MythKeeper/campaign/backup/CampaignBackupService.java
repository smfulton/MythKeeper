package com.seanfulton.MythKeeper.campaign.backup;

import java.time.Clock;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.backup.CampaignBackup.Agreement;
import com.seanfulton.MythKeeper.campaign.backup.CampaignBackup.Hero;
import com.seanfulton.MythKeeper.campaign.backup.CampaignBackup.Person;
import com.seanfulton.MythKeeper.campaign.backup.CampaignBackup.Place;
import com.seanfulton.MythKeeper.campaign.backup.CampaignBackup.Session;
import com.seanfulton.MythKeeper.campaign.backup.CampaignBackup.Settings;
import com.seanfulton.MythKeeper.campaign.backup.CampaignBackup.Task;
import com.seanfulton.MythKeeper.campaign.backup.CampaignBackup.Topic;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.CompiledTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Field;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetValues;
import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.repository.SheetTemplateRepository;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.dto.CreateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.entity.LocationType;
import com.seanfulton.MythKeeper.campaign.location.repository.LocationRepository;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootCurrency;
import com.seanfulton.MythKeeper.campaign.loot.repository.LootCurrencyRepository;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.entity.NpcStatus;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.quest.entity.Quest;
import com.seanfulton.MythKeeper.campaign.quest.entity.QuestStatus;
import com.seanfulton.MythKeeper.campaign.quest.repository.QuestRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.campaign.safety.entity.SafetyTopic;
import com.seanfulton.MythKeeper.campaign.safety.repository.SafetyTopicRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.campaign.sessionzero.SessionZeroRepository;
import com.seanfulton.MythKeeper.campaign.sessionzero.SessionZeroService;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Export a campaign to a {@link CampaignBackup} (OWNER/DM: it holds GM notes), and import one as a new campaign
 * of the importer's. An import is checked as a whole before anything is made: keys must lead somewhere,
 * session numbers differ, places can't be inside themselves. Imported characters are nobody's yet.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignBackupService {

    private final CampaignService campaignService;

    private final CampaignRepository campaigns;

    private final LocationRepository locations;

    private final NpcRepository npcs;

    private final QuestRepository quests;

    private final GameSessionRepository sessions;

    private final PlayerCharacterRepository characters;

    private final SafetyTopicRepository safetyTopics;

    private final LootCurrencyRepository currencies;

    private final SheetTemplateRepository templates;

    private final SheetTemplateService sheetTemplates;

    private final SessionZeroRepository sessionZeros;

    private final SessionZeroService sessionZero;

    private final Clock clock;

    // --- Export ---

    public CampaignBackup export(CampaignAccess access) {
        access.requireOwnerOrDm();
        Campaign campaign = access.campaign();
        return new CampaignBackup(
                CampaignBackup.FORMAT,
                CampaignBackup.VERSION,
                clock.instant(),
                new Settings(campaign.getName(), campaign.getDescription(), campaign.getSystem(),
                        campaign.getMaxCharactersPerPlayer(), campaign.isPlayersCreateCharacters(), campaign.isClaimsNeedApproval(),
                        campaign.isInitiativeEnabled(), campaign.getAdvancement()),
                locations.findByCampaignOrderByNameAsc(campaign).stream()
                        .map(place -> new Place(place.getPublicId(), place.getParent() == null ? null : place.getParent().getPublicId(),
                                place.getName(), place.getType(), place.getDescription(), place.getGmNotes(), place.getVisibility()))
                        .toList(),
                npcs.findByCampaignOrderByNameAsc(campaign).stream()
                        .map(npc -> new Person(npc.getPublicId(), npc.getName(), npc.getTitle(), npc.getStatus(), npc.getCreatureSize(),
                                npc.getLocation() == null ? null : npc.getLocation().getPublicId(),
                                npc.getDescription(), npc.getGmNotes(), npc.getVisibility()))
                        .toList(),
                quests.findByCampaignOrderByTitleAsc(campaign).stream()
                        .map(quest -> new Task(quest.getTitle(), quest.getStatus(), quest.getReward(), quest.getDescription(),
                                quest.getGmNotes(), quest.getVisibility(),
                                quest.getGiver() == null ? null : quest.getGiver().getPublicId(),
                                quest.getLocation() == null ? null : quest.getLocation().getPublicId()))
                        .toList(),
                sessions.findByCampaignOrderBySessionNumberDesc(campaign).stream()
                        .sorted(Comparator.comparing(GameSession::getSessionNumber))
                        .map(session -> new Session(session.getSessionNumber(), session.getTitle(), session.getPlayedOn(),
                                session.getSummary(), session.getGmNotes(), session.getVisibility()))
                        .toList(),
                characters.findByCampaignOrderByNameAsc(campaign).stream()
                        .map(CampaignBackupService::hero)
                        .toList(),
                safetyTopics.findByCampaign(campaign).stream()
                        .map(topic -> new Topic(topic.getKind(), topic.getText()))
                        .toList(),
                currencies.findByCampaignOrderByIdAsc(campaign).stream().map(LootCurrency::getName).toList(),
                sessionZeros.findById(campaign.getId())
                        .map(zero -> new Agreement(zero.getTone(), zero.getHouseRules(), zero.getExpectations()))
                        .orElse(null));
    }

    /** A character as the file has it. */
    public static Hero hero(PlayerCharacter character) {
        return new Hero(character.getName(), character.getRace(), character.getClassName(),
                character.getLevel(), character.getXp(), character.getCreatureSize(), character.getDescription(),
                character.getSheetTemplate().getTemplateKey(), SheetTemplateService.storedValues(character));
    }

    // --- Import ---

    @Transactional
    public CampaignResponse importBackup(CampaignBackup backup, User user) {
        check(backup);
        Settings settings = backup.campaign();
        CreateCampaignRequest request = new CreateCampaignRequest();
        request.setName(settings.name().strip());
        request.setDescription(settings.description());
        request.setSystem(settings.system());
        CampaignResponse created = campaignService.createCampaign(request, user);
        Campaign campaign = campaigns.findByPublicId(created.getId()).orElseThrow();
        if (settings.maxCharactersPerPlayer() != null) {
            campaign.setMaxCharactersPerPlayer(settings.maxCharactersPerPlayer());
        }
        if (settings.playersCreateCharacters() != null) {
            campaign.setPlayersCreateCharacters(settings.playersCreateCharacters());
        }
        if (settings.claimsNeedApproval() != null) {
            campaign.setClaimsNeedApproval(settings.claimsNeedApproval());
        }
        if (settings.initiativeEnabled() != null) {
            campaign.setInitiativeEnabled(settings.initiativeEnabled());
        }
        if (settings.advancement() != null) {
            campaign.setAdvancement(settings.advancement());
        }
        campaigns.save(campaign);

        Map<String, Location> places = new HashMap<>();
        for (Place place : list(backup.locations())) {
            Location made = new Location();
            made.setCampaign(campaign);
            made.setName(place.name().strip());
            made.setType(place.type() == null ? LocationType.OTHER : place.type());
            made.setDescription(place.description());
            made.setGmNotes(place.gmNotes());
            made.setVisibility(visibility(place.visibility()));
            made.setCreatedBy(user);
            places.put(place.key(), locations.save(made));
        }
        for (Place place : list(backup.locations())) {
            if (place.parentKey() != null) {
                places.get(place.key()).setParent(places.get(place.parentKey()));
            }
        }

        Map<String, Npc> people = new HashMap<>();
        for (Person person : list(backup.npcs())) {
            Npc made = new Npc();
            made.setCampaign(campaign);
            made.setName(person.name().strip());
            made.setTitle(person.title());
            made.setStatus(person.status() == null ? NpcStatus.ALIVE : person.status());
            made.setCreatureSize(person.creatureSize() == null ? CreatureSize.MEDIUM : person.creatureSize());
            made.setLocation(person.locationKey() == null ? null : places.get(person.locationKey()));
            made.setDescription(person.description());
            made.setGmNotes(person.gmNotes());
            made.setVisibility(visibility(person.visibility()));
            made.setCreatedBy(user);
            people.put(person.key(), npcs.save(made));
        }

        for (Task task : list(backup.quests())) {
            Quest made = new Quest();
            made.setCampaign(campaign);
            made.setTitle(task.title().strip());
            made.setStatus(task.status() == null ? QuestStatus.ACTIVE : task.status());
            made.setReward(task.reward());
            made.setDescription(task.description());
            made.setGmNotes(task.gmNotes());
            made.setVisibility(visibility(task.visibility()));
            made.setGiver(task.giverKey() == null ? null : people.get(task.giverKey()));
            made.setLocation(task.locationKey() == null ? null : places.get(task.locationKey()));
            made.setCreatedBy(user);
            quests.save(made);
        }

        for (Session session : list(backup.sessions())) {
            GameSession made = new GameSession();
            made.setCampaign(campaign);
            made.setSessionNumber(session.number());
            made.setTitle(session.title().strip());
            made.setPlayedOn(session.playedOn());
            made.setSummary(session.summary());
            made.setGmNotes(session.gmNotes());
            made.setVisibility(visibility(session.visibility()));
            made.setCreatedBy(user);
            sessions.save(made);
        }

        for (Hero hero : list(backup.characters())) {
            characters.save(character(hero, campaign, user));
        }

        for (Topic topic : list(backup.safety())) {
            SafetyTopic made = new SafetyTopic();
            made.setCampaign(campaign);
            made.setKind(topic.kind());
            made.setText(topic.text().strip());
            safetyTopics.save(made);
        }

        for (String name : list(backup.currencies())) {
            LootCurrency made = new LootCurrency();
            made.setCampaign(campaign);
            made.setName(name.strip());
            currencies.save(made);
        }

        if (backup.sessionZero() != null) {
            Agreement agreement = backup.sessionZero();
            sessionZero.copy(agreement.tone(), agreement.houseRules(), agreement.expectations(), campaign, user);
        }

        campaigns.flush();
        return campaignService.toResponse(campaign, CampaignRole.OWNER);
    }

    /** Unclaimed. An unknown template becomes the basic one, without values; values a field refuses are left out. */
    private PlayerCharacter character(Hero hero, Campaign campaign, User user) {
        PlayerCharacter made = new PlayerCharacter();
        made.setCampaign(campaign);
        made.setCreatedBy(user);
        made.changeOwner(null);
        made.setName(hero.name().strip());
        made.setRace(blankToNull(hero.race()));
        made.setClassName(blankToNull(hero.className()));
        made.setLevel(hero.level() == null ? 1 : hero.level());
        made.setXp(hero.xp() == null ? 0 : hero.xp());
        made.setCreatureSize(hero.creatureSize() == null ? CreatureSize.MEDIUM : hero.creatureSize());
        made.setDescription(blankToNull(hero.description()));

        SheetTemplate template = hero.template() == null ? null : templates.findByTemplateKey(hero.template()).orElse(null);
        made.setSheetTemplate(template == null ? sheetTemplates.basic() : template);
        if (template != null && hero.sheet() != null) {
            CompiledTemplate compiled = sheetTemplates.compiled(template);
            Map<String, Object> values = new LinkedHashMap<>();
            hero.sheet().forEach((key, given) -> {
                Field field = compiled.fields().get(key);
                if (field == null || field.profile() != null || given == null) {
                    return;
                }
                try {
                    Object value = SheetValues.check(compiled, field, given);
                    if (value != null) {
                        values.put(key, value);
                    }
                } catch (BadRequestException ignored) {
                    // A value this field doesn't take is left out, as if it were never filled in.
                }
            });
            String json = SheetTemplateService.toJson(values);
            if (json.length() > 200_000) {
                throw new BadRequestException(hero.name() + "'s sheet holds too much text");
            }
            made.setSheetValues(json);
        }
        return made;
    }

    // --- Checks ---

    /** Everything that would fail halfway, found before anything is made. */
    static void check(CampaignBackup backup) {
        Set<String> placeKeys = keys(list(backup.locations()).stream().map(Place::key).toList(), "location");
        Set<String> personKeys = keys(list(backup.npcs()).stream().map(Person::key).toList(), "NPC");

        Map<String, String> parents = new HashMap<>();
        for (Place place : list(backup.locations())) {
            if (place.parentKey() != null) {
                requireKnown(placeKeys, place.parentKey(), place.name() + "'s parent location");
                parents.put(place.key(), place.parentKey());
            }
        }
        for (String start : parents.keySet()) {
            Set<String> seen = new HashSet<>();
            for (String at = start; at != null; at = parents.get(at)) {
                if (!seen.add(at)) {
                    throw new BadRequestException("A location is inside itself");
                }
            }
        }
        for (Person person : list(backup.npcs())) {
            requireKnown(placeKeys, person.locationKey(), person.name() + "'s location");
        }
        for (Task task : list(backup.quests())) {
            requireKnown(personKeys, task.giverKey(), task.title() + "'s giver");
            requireKnown(placeKeys, task.locationKey(), task.title() + "'s location");
        }
        Set<Integer> numbers = new HashSet<>();
        for (Session session : list(backup.sessions())) {
            if (!numbers.add(session.number())) {
                throw new BadRequestException("Two sessions have the number " + session.number());
            }
        }
        Set<String> names = new HashSet<>();
        for (String name : list(backup.currencies())) {
            if (name.isBlank() || !names.add(name.strip().toLowerCase())) {
                throw new BadRequestException("Currency names must differ and not be empty");
            }
        }
    }

    private static Set<String> keys(List<String> keys, String what) {
        Set<String> unique = new HashSet<>();
        for (String key : keys) {
            if (!unique.add(key)) {
                throw new BadRequestException("Two " + what + "s have the key " + key);
            }
        }
        return unique;
    }

    private static void requireKnown(Set<String> keys, String key, String what) {
        if (key != null && !keys.contains(key)) {
            throw new BadRequestException(what + " isn't in the file");
        }
    }

    private static <T> List<T> list(List<T> list) {
        return list == null ? List.of() : list.stream().filter(Objects::nonNull).toList();
    }

    private static Visibility visibility(Visibility visibility) {
        return visibility == null ? Visibility.PUBLIC : visibility;
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
