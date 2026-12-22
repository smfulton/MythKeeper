package com.seanfulton.MythKeeper.campaign.map.token.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetRoles;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.event.TurnChangedEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.repository.CampaignMapRepository;
import com.seanfulton.MythKeeper.dice.DiceRoller;
import com.seanfulton.MythKeeper.campaign.map.token.dto.AddTokensRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.BulkTokenRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse.Health;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MoveTokensRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.RestoreTokenRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.UpdateTokenRequest;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenGroup;
import com.seanfulton.MythKeeper.campaign.map.token.repository.MapTokenRepository;
import com.seanfulton.MythKeeper.campaign.map.token.repository.TokenGroupRepository;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.image.ImageFile;
import com.seanfulton.MythKeeper.campaign.image.TokenImage;
import com.seanfulton.MythKeeper.campaign.image.TokenImageService;
import com.seanfulton.MythKeeper.campaign.map.token.dto.CombatResponse;
import com.seanfulton.MythKeeper.campaign.screen.entity.TableScreen;
import com.seanfulton.MythKeeper.campaign.screen.repository.TableScreenRepository;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Tokens on a map. The GM places, hides, locks and removes them and may move any unlocked token;
 * a player may move only their own character's unlocked token, and set its conditions. A token
 * starts at its character's or NPC's size and keeps its own from then on.
 *
 * Who sees what: the GM sees every token with its HP. Players see a map's tokens only while that
 * map is shown in the running live session; hidden tokens are never sent to them, and HP numbers
 * only for their own character's token (everyone gets "bloodied" / "down"). Every change is pushed
 * to each reader in the version they may see: a token hidden from players arrives as removed, and
 * one revealed arrives as added. The same goes for tokens that go into the fog of war or come out of
 * it, except for the player whose token it is; see {@link TokenSight}.
 *
 * A character's or NPC's token shows their picture; enemies have their own. Whoever may see the token
 * may load it, through {@link #image}; nobody else learns that there is one.
 *
 * A character's token shows the HP and conditions of its sheet when the template has those roles, and
 * they are changed there; what the token itself holds is unused then. Other players see the
 * conditions only if the sheet shows them to everyone.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MapTokenService {

    public static final int MAX_ENEMIES_PER_ADD = 50;
    public static final int MAX_CONDITIONS = 12;
    public static final int MAX_CONDITION_LENGTH = 30;
    public static final int MAX_HP = 100_000;
    public static final int MAX_INITIATIVE = 1_000;
    public static final int MAX_TOKENS_PER_IMAGE = 100;
    public static final int MAX_BULK = 200;

    /** How far apart (as a fraction of the map's width) extra enemies are laid out. */
    private static final double ENEMY_SPACING = 0.04;

    private final MapTokenRepository tokenRepository;
    private final TokenGroupRepository groupRepository;
    private final CampaignMapRepository mapRepository;
    private final PlayerCharacterRepository characterRepository;
    private final NpcRepository npcRepository;
    private final CampaignMemberRepository memberRepository;
    private final TableScreenRepository screens;
    private final LiveSessionService liveSessionService;
    private final SheetTemplateService sheetTemplates;
    private final TokenImageService images;
    private final EntityManager entityManager;
    private final ApplicationEventPublisher events;
    /** HP rolled for enemies ("2d8+2"). */
    private final DiceRoller dice = new DiceRoller();

    public List<MapTokenResponse> list(Long mapId, CampaignAccess access, User user) {
        CampaignMap map = requireMap(mapId, access.campaign());
        boolean gm = access.isOwnerOrDm();
        if (!gm && !liveSessionService.isShownToTable(access.campaign(), map.getId())) {
            throw new NotFoundException("Map not found");
        }
        return tokenRepository.findByMapOrderByKindAscNumberAsc(map).stream()
                .filter(token -> gm || TokenSight.of(token).includes(user.getUsername()))
                .map(token -> toResponse(token, gm, user.getUsername()))
                .toList();
    }

    @Transactional
    public List<MapTokenResponse> add(Long mapId, AddTokensRequest request, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        Campaign campaign = access.campaign();
        CampaignMap map = lockMap(mapId, campaign);
        checkHp(request.hp(), request.maxHp());
        boolean hidden = Boolean.TRUE.equals(request.hidden());
        double x = clamp(request.x());
        double y = clamp(request.y());

        List<MapToken> created = new ArrayList<>();
        switch (request.kind()) {
            case PC -> {
                if (request.characterId() == null) {
                    throw new BadRequestException("Pick a character to place");
                }
                PlayerCharacter character = characterRepository.findByIdAndCampaign(request.characterId(), campaign)
                        .orElseThrow(() -> new BadRequestException("Character not found in this campaign"));
                if (tokenRepository.existsByMapAndCharacter(map, character)) {
                    throw new ConflictException(character.getName() + " is already on this map");
                }
                MapToken token = newToken(map, TokenKind.PC, x, y, hidden, request.hp(), request.maxHp());
                token.setCharacter(character);
                if (request.maxHp() != null) {
                    requireOwnHp(token);
                }
                resize(token, character.getCreatureSize(), null);
                created.add(token);
            }
            case NPC -> {
                if (request.npcId() == null) {
                    throw new BadRequestException("Pick an NPC to place");
                }
                Npc npc = npcRepository.findByIdAndCampaign(request.npcId(), campaign)
                        .orElseThrow(() -> new BadRequestException("NPC not found in this campaign"));
                if (tokenRepository.existsByMapAndNpc(map, npc)) {
                    throw new ConflictException(npc.getName() + " is already on this map");
                }
                // A GM-only NPC starts hidden, so placing it never spoils it by accident.
                MapToken token = newToken(map, TokenKind.NPC, x, y, hidden || npc.getVisibility() == Visibility.GM_ONLY,
                        request.hp(), request.maxHp());
                token.setNpc(npc);
                resize(token, npc.getCreatureSize(), null);
                created.add(token);
            }
            case ENEMY -> {
                String name = request.name() == null ? "" : request.name().strip();
                if (name.isEmpty()) {
                    throw new BadRequestException("Give the enemy a name");
                }
                int count = request.count() == null ? 1 : request.count();
                if (count < 1 || count > MAX_ENEMIES_PER_ADD) {
                    throw new BadRequestException("Add between 1 and " + MAX_ENEMIES_PER_ADD + " enemies at a time");
                }
                String suffix = count > 1 ? " " + count : "";
                if (name.length() + suffix.length() > 100) {
                    throw new BadRequestException("Name must be 100 characters or fewer");
                }
                String playerName = request.playerName() == null || request.playerName().isBlank() ? null : request.playerName().strip();
                if (playerName != null && playerName.length() + suffix.length() > 100) {
                    throw new BadRequestException("The name players see must be 100 characters or fewer");
                }
                String hpDice = request.hpDice() == null || request.hpDice().isBlank() ? null : request.hpDice().strip();
                if (hpDice != null) {
                    DiceRoller.check(hpDice);
                }
                CreatureSize size = request.creatureSize() == null ? CreatureSize.MEDIUM : request.creatureSize();
                double square = map.getGridCell() == null ? ENEMY_SPACING : map.getGridCell() / map.getWidth();
                double stepX = square * spacing(size, map);
                double stepY = stepX * map.getWidth() / map.getHeight();
                // A near-square block centred on the drop point, as far apart as they are wide.
                int columns = (int) Math.ceil(Math.sqrt(count));
                int rows = (count + columns - 1) / columns;
                TokenGroup group = null;
                if (count > 1) {
                    group = new TokenGroup();
                    group.setMap(map);
                    group.setName(name);
                    group.setColor(TokenGroup.nextColor(groupRepository.colorsOn(map)));
                    groupRepository.save(group);
                }
                for (int i = 0; i < count; i++) {
                    double ex = clamp(x + (i % columns - (columns - 1) / 2.0) * stepX);
                    double ey = clamp(y + (i / columns - (rows - 1) / 2.0) * stepY);
                    Integer maxHp = hpDice == null ? request.maxHp() : rolledHp(hpDice);
                    MapToken token = newToken(map, TokenKind.ENEMY, ex, ey, hidden, hpDice == null ? request.hp() : null, maxHp);
                    token.setGroup(group);
                    token.setName(count > 1 ? name + " " + (i + 1) : name);
                    token.setPlayerName(playerName == null ? null : count > 1 ? playerName + " " + (i + 1) : playerName);
                    token.setEnemyNormalSize(size);
                    resize(token, size, null);
                    created.add(token);
                }
            }
        }

        List<MapToken> saved = tokenRepository.saveAll(created);
        mapRepository.save(map); // the number counters
        publish(map, LiveEvent.Type.TOKEN_ADDED, saved);
        return saved.stream().map(token -> toResponse(token, true, user.getUsername())).toList();
    }

    @Transactional
    public List<MapTokenResponse> move(Long mapId, MoveTokensRequest request, CampaignAccess access, User user) {
        // Locked: what players may see of a move depends on the fog, which must not change meanwhile.
        CampaignMap map = lockMap(mapId, access.campaign());
        boolean gm = access.isOwnerOrDm();
        if (!gm && !liveSessionService.isShownToTable(access.campaign(), map.getId())) {
            throw new NotFoundException("Map not found");
        }

        Map<String, MoveTokensRequest.Move> moves = new HashMap<>();
        for (MoveTokensRequest.Move move : request.moves()) {
            moves.put(move.id(), move);
        }
        List<MapToken> tokens = tokenRepository.findByMapAndPublicIdIn(map, moves.keySet());
        if (tokens.size() != moves.size()) {
            throw new NotFoundException("Token not found on this map");
        }

        for (MapToken token : tokens) {
            if (!gm && !ownedBy(token, user) && !TokenSight.of(token).includes(user.getUsername())) {
                throw new NotFoundException("Token not found on this map");
            }
            if (!gm && (token.isHidden() || !ownedBy(token, user))) {
                throw new ForbiddenException("You can only move your own character's token");
            }
            if (token.isLocked()) {
                throw new ConflictException(token.code() + " is locked");
            }
        }
        Map<Long, TokenSight> before = sights(tokens);
        for (MapToken token : tokens) {
            MoveTokensRequest.Move move = moves.get(token.getPublicId());
            if (move.version() != null && move.version() != token.getVersion()) {
                // Two people dropped the same token; the later drop wins.
                log.info("Stale move of token {} on map {}: sent version {}, current {}",
                        token.getId(), map.getId(), move.version(), token.getVersion());
            }
            token.setX(clamp(move.x()));
            token.setY(clamp(move.y()));
            token.bumpVersion();
        }

        List<MapToken> saved = tokenRepository.saveAll(tokens);
        publish(map, LiveEvent.Type.TOKEN_MOVED, saved, before);
        tellIfTurnSightChanged(map, before);
        return saved.stream().map(token -> toResponse(token, gm, user.getUsername())).toList();
    }

    @Transactional
    public MapTokenResponse update(Long mapId, Long tokenId, UpdateTokenRequest request, CampaignAccess access, User user) {
        CampaignMap map = lockMap(mapId, access.campaign());
        boolean gm = access.isOwnerOrDm();
        if (!gm && !liveSessionService.isShownToTable(access.campaign(), map.getId())) {
            throw new NotFoundException("Map not found");
        }
        MapToken token = tokenRepository.findByIdAndMap(tokenId, map)
                .orElseThrow(() -> new NotFoundException("Token not found on this map"));

        if (!gm) {
            if (!TokenSight.of(token).includes(user.getUsername())) {
                throw new NotFoundException("Token not found on this map");
            }
            if (!ownedBy(token, user)) {
                throw new ForbiddenException("You can only change your own character's token");
            }
            boolean onlyConditions = request.name() == null && request.hidden() == null && request.locked() == null
                    && request.creatureSize() == null && request.size() == null && request.rotation() == null && request.hp() == null
                    && request.maxHp() == null && request.clearHp() == null
                    && request.initiative() == null && request.clearInitiative() == null && request.playerName() == null;
            if (!onlyConditions) {
                throw new ForbiddenException("Players can only change their token's conditions");
            }
        }

        Map<Long, TokenSight> before = sights(List.of(token));
        if (request.hp() != null || request.maxHp() != null || request.clearHp() != null) {
            requireOwnHp(token);
        }
        if (request.conditions() != null && keepsConditions(sheet(token))) {
            throw new BadRequestException(token.displayName() + "'s conditions are on its sheet. Change them there");
        }

        if (request.name() != null) {
            if (token.getKind() != TokenKind.ENEMY) {
                throw new BadRequestException("Rename the character or NPC itself");
            }
            String name = request.name().strip();
            if (name.isEmpty() || name.length() > 100) {
                throw new BadRequestException("Name must be 1 to 100 characters");
            }
            token.setName(name);
        }
        if (request.playerName() != null) {
            if (token.getKind() != TokenKind.ENEMY) {
                throw new BadRequestException("Only enemies can have a name for players");
            }
            token.setPlayerName(playerName(request.playerName()));
        }
        if (request.hidden() != null) {
            token.setHidden(request.hidden());
        }
        if (request.locked() != null) {
            token.setLocked(request.locked());
        }
        if (request.creatureSize() != null || request.size() != null) {
            resize(token, request.creatureSize() != null ? request.creatureSize() : token.getCreatureSize(), request.size());
        }
        if (request.rotation() != null) {
            token.setRotation(Math.floorMod(request.rotation(), 360));
        }
        if (Boolean.TRUE.equals(request.clearHp())) {
            token.setHp(null);
            token.setMaxHp(null);
        } else if (request.hp() != null || request.maxHp() != null) {
            Integer maxHp = request.maxHp() != null ? request.maxHp() : token.getMaxHp();
            Integer hp = request.hp() != null ? request.hp() : (token.getHp() != null ? token.getHp() : maxHp);
            checkHp(hp, maxHp);
            token.setHp(hp);
            token.setMaxHp(maxHp);
        }
        if (request.conditions() != null) {
            token.setConditionList(cleanConditions(request.conditions()));
        }
        // Hiding the acting token changes what players see; taking it out of the order ends its turn.
        boolean combatChanged = request.hidden() != null && isTurnOf(map, token);
        if (Boolean.TRUE.equals(request.clearInitiative())) {
            combatChanged |= leaveCombat(map, List.of(token));
            token.setInitiative(null);
        } else if (request.initiative() != null) {
            checkInitiative(request.initiative());
            token.setInitiative(request.initiative());
        }
        token.bumpVersion();

        MapToken saved = tokenRepository.save(token);
        publish(map, LiveEvent.Type.TOKEN_UPDATED, List.of(saved), before);
        if (combatChanged) {
            publishCombat(map);
        }
        return toResponse(saved, gm, user.getUsername());
    }

    @Transactional
    public void remove(Long mapId, Long tokenId, CampaignAccess access) {
        access.requireOwnerOrDm();
        CampaignMap map = lockMap(mapId, access.campaign());
        MapToken token = tokenRepository.findByIdAndMap(tokenId, map)
                .orElseThrow(() -> new NotFoundException("Token not found on this map"));
        boolean combatChanged = leaveCombat(map, List.of(token));
        tokenRepository.delete(token);
        publish(map, LiveEvent.Type.TOKEN_REMOVED, List.of(token));
        imagesOf(List.of(token)).forEach(images::release);
        if (combatChanged) {
            publishCombat(map);
        }
    }

    /** The picture of a token, for whoever may see the token. */
    public ImageFile image(Long mapId, Long tokenId, Long imageId, CampaignAccess access, User user) {
        CampaignMap map = requireMap(mapId, access.campaign());
        boolean gm = access.isOwnerOrDm();
        if (!gm && !liveSessionService.isShownToTable(access.campaign(), map.getId())) {
            throw new NotFoundException("Map not found");
        }
        MapToken token = tokenRepository.findByIdAndMap(tokenId, map)
                .filter(found -> gm || TokenSight.of(found).includes(user.getUsername()))
                .orElseThrow(() -> new NotFoundException("Token not found on this map"));
        return images.file(token.picture(), imageId);
    }

    /** Gives enemies one picture together, or takes theirs away with null. */
    @Transactional
    public List<MapTokenResponse> setImage(Long mapId, List<String> tokenIds, byte[] data, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        CampaignMap map = lockMap(mapId, access.campaign());
        Set<String> wanted = new LinkedHashSet<>(tokenIds);
        if (wanted.isEmpty() || wanted.size() > MAX_TOKENS_PER_IMAGE) {
            throw new BadRequestException("Pick between 1 and " + MAX_TOKENS_PER_IMAGE + " tokens");
        }
        List<MapToken> tokens = tokenRepository.findByMapAndPublicIdIn(map, wanted);
        if (tokens.size() != wanted.size()) {
            throw new NotFoundException("Token not found on this map");
        }
        if (tokens.stream().anyMatch(token -> token.getKind() != TokenKind.ENEMY)) {
            throw new BadRequestException("Change the picture of the character or NPC itself");
        }

        Set<TokenImage> previous = imagesOf(tokens);
        TokenImage image = data == null ? null : images.store(data, access.campaign());
        for (MapToken token : tokens) {
            token.setImage(image);
            token.bumpVersion();
        }
        List<MapToken> saved = tokenRepository.saveAll(tokens);
        publish(map, LiveEvent.Type.TOKEN_UPDATED, saved);
        previous.forEach(images::release);
        return saved.stream().map(token -> toResponse(token, true, user.getUsername())).toList();
    }

    /** The enemies' own pictures. Those of characters and NPCs stay when their token goes. */
    private static Set<TokenImage> imagesOf(List<MapToken> tokens) {
        return tokens.stream().map(MapToken::getImage).filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** Removes every token and starts the numbers again at 1. */
    @Transactional
    public void clear(Long mapId, CampaignAccess access) {
        access.requireOwnerOrDm();
        CampaignMap map = lockMap(mapId, access.campaign());
        List<MapToken> tokens = tokenRepository.findByMapOrderByKindAscNumberAsc(map);
        boolean combatChanged = leaveCombat(map, tokens);
        tokenRepository.deleteAll(tokens);
        groupRepository.deleteEmpty(map);
        map.setNextPcNumber(1);
        map.setNextNpcNumber(1);
        map.setNextEnemyNumber(1);
        mapRepository.save(map);
        publish(map, LiveEvent.Type.TOKEN_REMOVED, tokens);
        imagesOf(tokens).forEach(images::release);
        if (combatChanged) {
            publishCombat(map);
        }
    }

    /** The GM's undo of a removal: the token comes back with its old number. */
    @Transactional
    public MapTokenResponse restore(Long mapId, RestoreTokenRequest request, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        Campaign campaign = access.campaign();
        CampaignMap map = lockMap(mapId, campaign);
        if (request.number() < 1 || request.number() >= nextNumber(map, request.kind())
                || tokenRepository.existsByMapAndKindAndNumber(map, request.kind(), request.number())) {
            throw new ConflictException("That token can't be put back (its number is in use or was reset)");
        }
        checkHp(request.hp(), request.maxHp());

        MapToken token = new MapToken();
        token.setMap(map);
        token.setKind(request.kind());
        token.setNumber(request.number());
        switch (request.kind()) {
            case PC -> {
                PlayerCharacter character = characterRepository.findByIdAndCampaign(request.characterId(), campaign)
                        .orElseThrow(() -> new ConflictException("That character no longer exists"));
                if (tokenRepository.existsByMapAndCharacter(map, character)) {
                    throw new ConflictException(character.getName() + " is already on this map");
                }
                token.setCharacter(character);
            }
            case NPC -> {
                Npc npc = npcRepository.findByIdAndCampaign(request.npcId(), campaign)
                        .orElseThrow(() -> new ConflictException("That NPC no longer exists"));
                if (tokenRepository.existsByMapAndNpc(map, npc)) {
                    throw new ConflictException(npc.getName() + " is already on this map");
                }
                token.setNpc(npc);
            }
            case ENEMY -> {
                String name = request.name() == null ? "" : request.name().strip();
                if (name.isEmpty() || name.length() > 100) {
                    throw new BadRequestException("Name must be 1 to 100 characters");
                }
                token.setName(name);
                token.setEnemyNormalSize(request.normalSize() != null ? request.normalSize() : request.creatureSize());
                token.setImage(images.takeBack(request.imageId(), campaign));
                if (request.groupId() != null) {
                    token.setGroup(groupRepository.findByIdAndMap(request.groupId(), map).orElse(null));
                }
                token.setPlayerName(request.playerName() == null ? null : playerName(request.playerName()));
            }
        }
        token.setX(clamp(request.x()));
        token.setY(clamp(request.y()));
        resize(token, request.creatureSize(), request.size());
        token.setRotation(Math.floorMod(request.rotation(), 360));
        token.setHidden(request.hidden());
        token.setLocked(request.locked());
        // What the page showed of a sheet stays on the sheet.
        SheetRoles sheet = sheet(token);
        if (!keepsHp(sheet)) {
            token.setHp(request.hp());
            token.setMaxHp(request.maxHp());
        }
        if (!keepsConditions(sheet)) {
            token.setConditionList(request.conditions() == null ? List.of() : cleanConditions(request.conditions()));
        }
        if (request.initiative() != null) {
            checkInitiative(request.initiative());
            token.setInitiative(request.initiative());
        }

        MapToken saved = tokenRepository.save(token);
        publish(map, LiveEvent.Type.TOKEN_ADDED, List.of(saved));
        return toResponse(saved, true, user.getUsername());
    }

    /**
     * Called before a character is deleted: the database removes its tokens with it, so tell
     * everyone looking at those maps first.
     */
    @Transactional
    public void characterDeleted(PlayerCharacter character) {
        removeAll(tokenRepository.findByCharacter(character));
    }

    /**
     * Called after a character, its sheet or its player changes: that decides its tokens' name, picture,
     * HP, conditions and normal size, and who may move them and see the numbers, so everyone gets them again.
     */
    @Transactional
    public void characterChanged(PlayerCharacter character) {
        tokenRepository.bumpVersions(character);
        List<MapToken> tokens = tokenRepository.findByCharacter(character);
        tokens.forEach(entityManager::refresh); // some may have been read before
        tokens.forEach(this::sendAgain);
    }

    /** Called after an NPC's size or picture changes, for the same reason. */
    @Transactional
    public void npcChanged(Npc npc) {
        tokenRepository.bumpVersions(npc);
        List<MapToken> tokens = tokenRepository.findByNpc(npc);
        tokens.forEach(entityManager::refresh);
        tokens.forEach(this::sendAgain);
    }

    private void sendAgain(MapToken token) {
        publish(token.getMap(), LiveEvent.Type.TOKEN_UPDATED, List.of(token));
    }

    /**
     * Called after {@link #characterChanged} when a character gets another player, or none: a token in the
     * fog is gone for the player who had it, and whose turn it is may be news to either.
     */
    @Transactional
    public void ownerChanged(PlayerCharacter character, User previous) {
        for (MapToken token : tokenRepository.findByCharacter(character)) {
            CampaignMap map = token.getMap();
            if (token.isHidden() || TokenSight.of(token).everyone()
                    || !liveSessionService.isShownToTable(map.getCampaign(), map.getId())) {
                continue;
            }
            if (previous != null && readers(map.getCampaign()).players().contains(previous.getUsername())
                    && !TokenSight.of(token).includes(previous.getUsername())) {
                events.publishEvent(LiveDelivery.toUsers(LiveEvent.removed(map.getCampaign().getPublicId(),
                        map.getPublicId(), ids(List.of(token))), Set.of(previous.getUsername())));
            }
            if (isTurnOf(map, token)) {
                publishCombat(map);
            }
        }
    }

    /** Called before an NPC is deleted, for the same reason. */
    @Transactional
    public void npcDeleted(Npc npc) {
        removeAll(tokenRepository.findByNpc(npc));
    }

    private void removeAll(List<MapToken> tokens) {
        Map<Long, List<MapToken>> byMap = new HashMap<>();
        Map<Long, CampaignMap> maps = new HashMap<>();
        for (MapToken token : tokens) {
            byMap.computeIfAbsent(token.getMap().getId(), id -> new ArrayList<>()).add(token);
            maps.putIfAbsent(token.getMap().getId(), token.getMap());
        }
        List<CampaignMap> combatChanged = maps.values().stream()
                .filter(map -> leaveCombat(map, byMap.get(map.getId())))
                .toList();
        tokenRepository.deleteAll(tokens);
        byMap.forEach((mapId, list) -> publish(maps.get(mapId), LiveEvent.Type.TOKEN_REMOVED, list));
        combatChanged.forEach(this::publishCombat);
    }

    /**
     * The GM's change to many tokens at once: damage (half to those in {@code halfIds}, who saved),
     * healing, and conditions added or taken off. Tokens whose HP or conditions are on a sheet, or that
     * have no HP, are left as they are for that part. Returns the tokens that changed.
     */
    @Transactional
    public List<MapTokenResponse> bulk(Long mapId, BulkTokenRequest request, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        CampaignMap map = lockMap(mapId, access.campaign());
        Set<String> ids = request.tokenIds() == null ? Set.of() : new LinkedHashSet<>(request.tokenIds());
        if (ids.isEmpty() || ids.size() > MAX_BULK) {
            throw new BadRequestException("Pick between 1 and " + MAX_BULK + " tokens");
        }
        int damage = request.damage() == null ? 0 : request.damage();
        int heal = request.heal() == null ? 0 : request.heal();
        if (damage < 0 || heal < 0 || damage > MAX_HP || heal > MAX_HP || (damage > 0 && heal > 0)) {
            throw new BadRequestException("Damage or heal, from 0 to " + MAX_HP);
        }
        List<String> adding = request.addConditions() == null ? List.of() : cleanConditions(request.addConditions());
        List<String> taking = request.removeConditions() == null ? List.of() : cleanConditions(request.removeConditions());
        if (damage == 0 && heal == 0 && adding.isEmpty() && taking.isEmpty()) {
            throw new BadRequestException("Choose damage, healing or a condition");
        }
        Set<String> half = request.halfIds() == null ? Set.of() : Set.copyOf(request.halfIds());

        List<MapToken> found = tokenRepository.findByMapAndPublicIdIn(map, ids);
        if (found.size() != ids.size()) {
            throw new NotFoundException("Token not found on this map");
        }
        List<MapToken> changed = new ArrayList<>();
        for (MapToken token : found) {
            SheetRoles sheet = sheet(token);
            boolean touched = false;
            if ((damage > 0 || heal > 0) && !keepsHp(sheet) && token.getHp() != null && token.getMaxHp() != null) {
                int hp = token.getHp();
                int after = damage > 0
                        ? (hp > 0 ? Math.max(0, hp - (half.contains(token.getPublicId()) ? damage / 2 : damage)) : hp)
                        : Math.min(token.getMaxHp(), Math.max(0, hp) + heal);
                touched = after != hp;
                token.setHp(after);
            }
            if ((!adding.isEmpty() || !taking.isEmpty()) && !keepsConditions(sheet)) {
                List<String> before = token.conditionList();
                List<String> after = new ArrayList<>();
                for (String condition : before) {
                    if (taking.stream().noneMatch(name -> sameCondition(name, condition))) {
                        after.add(condition);
                    }
                }
                for (String condition : adding) {
                    if (after.stream().noneMatch(name -> sameCondition(name, condition)) && after.size() < MAX_CONDITIONS) {
                        after.add(condition);
                    }
                }
                if (!after.equals(before)) {
                    token.setConditionList(after);
                    touched = true;
                }
            }
            if (touched) {
                token.bumpVersion();
                changed.add(token);
            }
        }
        List<MapToken> saved = tokenRepository.saveAll(changed);
        publish(map, LiveEvent.Type.TOKEN_UPDATED, saved);
        return saved.stream().map(token -> toResponse(token, true, user.getUsername())).toList();
    }

    /** "Poisoned (2)" is Poisoned: the rounds left don't make it another condition. */
    private static boolean sameCondition(String a, String b) {
        return conditionName(a).equalsIgnoreCase(conditionName(b));
    }

    private static String conditionName(String condition) {
        return condition.replaceFirst("\\s*\\(\\d{1,3}\\)$", "").strip();
    }

    /** At least 1: a creature with no HP isn't one to add. */
    private Integer rolledHp(String expression) {
        return Math.min(MAX_HP, Math.max(1, dice.roll(expression).total()));
    }

    /** "" or blank: none, so players see the GM's name. */
    static String playerName(String given) {
        String name = given.strip();
        if (name.length() > 100) {
            throw new BadRequestException("The name players see must be 100 characters or fewer");
        }
        return name.isEmpty() ? null : name;
    }

    // --- Who gets told what ---

    /**
     * Sends a change to every GM (in full) and, if the map is shown live, to each player in the
     * version they may see.
     */
    /** Tells everyone of changed tokens and gives them back as the GM sees them. */
    List<MapTokenResponse> published(CampaignMap map, List<MapToken> tokens, Map<Long, TokenSight> before, User user) {
        Map<Long, TokenSight> sights = new HashMap<>(sights(tokens));
        sights.putAll(before);
        publish(map, LiveEvent.Type.TOKEN_UPDATED, tokens, sights);
        return tokens.stream().map(token -> toResponse(token, true, user.getUsername())).toList();
    }

    static Map<Long, TokenSight> sightsOf(List<MapToken> tokens) {
        return sights(tokens);
    }

    void publish(CampaignMap map, LiveEvent.Type type, List<MapToken> tokens) {
        publish(map, type, tokens, sights(tokens));
    }

    /** {@code before}: who knew of the tokens before a change that may have altered that. */
    private void publish(CampaignMap map, LiveEvent.Type type, List<MapToken> tokens, Map<Long, TokenSight> before) {
        if (tokens.isEmpty()) {
            return;
        }
        Campaign campaign = map.getCampaign();
        String campaignId = campaign.getPublicId();
        String mapId = map.getPublicId();
        Readers readers = readers(campaign);

        if (!readers.gms().isEmpty()) {
            LiveEvent event = type == LiveEvent.Type.TOKEN_REMOVED
                    ? LiveEvent.removed(campaignId, mapId, ids(tokens))
                    : LiveEvent.tokens(type, campaignId, mapId,
                            tokens.stream().map(token -> toResponse(token, true, null)).toList());
            events.publishEvent(LiveDelivery.toUsers(event, readers.gms()));
        }
        tellPlayers(map, type, tokens, before, readers.players());
    }

    /** {@code type} null: only tell players of tokens that they now see or no longer see. */
    private void tellPlayers(CampaignMap map, LiveEvent.Type type, List<MapToken> tokens,
                             Map<Long, TokenSight> before, Set<String> players) {
        String campaignId = map.getCampaign().getPublicId();
        String mapId = map.getPublicId();
        if (!liveSessionService.isShownToTable(map.getCampaign(), map.getId())) {
            return; // players can't see this map right now
        }

        Map<Long, TokenSight> now = sights(tokens);
        for (String player : players) {
            List<MapToken> upserts = new ArrayList<>();
            List<MapToken> added = new ArrayList<>();
            List<MapToken> gone = new ArrayList<>();
            for (MapToken token : tokens) {
                boolean visibleBefore = before.get(token.getId()).includes(player);
                boolean visibleNow = now.get(token.getId()).includes(player);
                if (type == LiveEvent.Type.TOKEN_REMOVED) {
                    if (visibleNow) {
                        gone.add(token);
                    }
                } else if (visibleNow && !visibleBefore) {
                    added.add(token); // revealed, or out of the fog
                } else if (visibleNow) {
                    if (type != null) {
                        upserts.add(token);
                    }
                } else if (visibleBefore) {
                    gone.add(token); // just hidden, or into the fog
                }
            }
            Function<List<MapToken>, List<MapTokenResponse>> view =
                    list -> list.stream().map(token -> toResponse(token, false, player)).toList();
            if (!upserts.isEmpty()) {
                events.publishEvent(LiveDelivery.toUsers(LiveEvent.tokens(type, campaignId, mapId, view.apply(upserts)), Set.of(player)));
            }
            if (!added.isEmpty()) {
                events.publishEvent(LiveDelivery.toUsers(LiveEvent.tokens(LiveEvent.Type.TOKEN_ADDED, campaignId, mapId, view.apply(added)), Set.of(player)));
            }
            if (!gone.isEmpty()) {
                events.publishEvent(LiveDelivery.toUsers(LiveEvent.removed(campaignId, mapId, ids(gone)), Set.of(player)));
            }
        }
    }

    /** Who may know of each token of the map now; take it before changing the fog, for {@link #sightsChanged}. */
    public Map<Long, TokenSight> sights(CampaignMap map) {
        return sights(tokenRepository.findByMapOrderByKindAscNumberAsc(map));
    }

    private static Map<Long, TokenSight> sights(List<MapToken> tokens) {
        return tokens.stream().collect(Collectors.toMap(MapToken::getId, TokenSight::of));
    }

    /** Called after the fog changed: players get the tokens that came out of it and lose those now in it. */
    @Transactional
    public void sightsChanged(CampaignMap map, Map<Long, TokenSight> before) {
        List<MapToken> tokens = tokenRepository.findByMapOrderByKindAscNumberAsc(map);
        tellPlayers(map, null, tokens, before, readers(map.getCampaign()).players());
        tellIfTurnSightChanged(map, before);
    }

    private void tellIfTurnSightChanged(CampaignMap map, Map<Long, TokenSight> before) {
        MapToken turn = map.getTurnToken();
        if (turn != null && before.containsKey(turn.getId()) && !before.get(turn.getId()).equals(TokenSight.of(turn))) {
            publishCombat(map);
        }
    }

    private record Readers(Set<String> gms, Set<String> players) {}

    private Readers readers(Campaign campaign) {
        Readers readers = new Readers(new LinkedHashSet<>(), new LinkedHashSet<>());
        for (CampaignMember member : memberRepository.findByCampaignOrderByJoinedAtAsc(campaign)) {
            (Visibility.isGameMaster(member.getRole()) ? readers.gms() : readers.players()).add(member.getUser().getUsername());
        }
        // A player who plays nobody.
        if (screens.existsByCampaign(campaign)) {
            readers.players().add(TableScreen.readerOf(campaign));
        }
        return readers;
    }

    // --- Helpers ---

    /** Like requireMap, but holds the map row until the transaction ends (for numbering). */
    CampaignMap lockMap(Long mapId, Campaign campaign) {
        return mapRepository.lockByIdAndCampaign(mapId, campaign)
                .orElseThrow(() -> new NotFoundException("Map not found"));
    }

    private CampaignMap requireMap(Long mapId, Campaign campaign) {
        return mapRepository.findByIdAndCampaign(mapId, campaign)
                .orElseThrow(() -> new NotFoundException("Map not found"));
    }

    private MapToken newToken(CampaignMap map, TokenKind kind, double x, double y, boolean hidden, Integer hp, Integer maxHp) {
        MapToken token = new MapToken();
        token.setMap(map);
        token.setKind(kind);
        token.setNumber(takeNumber(map, kind));
        token.setX(x);
        token.setY(y);
        token.setHidden(hidden);
        token.setMaxHp(maxHp);
        token.setHp(hp != null ? hp : maxHp);
        return token;
    }

    private static int nextNumber(CampaignMap map, TokenKind kind) {
        return switch (kind) {
            case PC -> map.getNextPcNumber();
            case NPC -> map.getNextNpcNumber();
            case ENEMY -> map.getNextEnemyNumber();
        };
    }

    private static int takeNumber(CampaignMap map, TokenKind kind) {
        int number = nextNumber(map, kind);
        switch (kind) {
            case PC -> map.setNextPcNumber(number + 1);
            case NPC -> map.setNextNpcNumber(number + 1);
            case ENEMY -> map.setNextEnemyNumber(number + 1);
        }
        return number;
    }

    static boolean ownedBy(MapToken token, User user) {
        return token.getKind() == TokenKind.PC && token.getCharacter().getOwner() != null
                && Objects.equals(token.getCharacter().getOwner().getId(), user.getId());
    }

    /**
     * How far apart, in this map's squares, tokens of a size stand side by side: a Medium one takes half of
     * a 10 ft square. The same rules as gridSquares and centres in the page's grid.ts, so they line up.
     */
    private static double spacing(CreatureSize size, CampaignMap map) {
        if (map.getGridCell() == null) {
            return size.squares();
        }
        String unit = map.getGridUnit().strip().toLowerCase(Locale.ROOT);
        double usual = unit.matches("(ft|foot|feet|')\\.?") ? 5
                : unit.matches("(m|met(er|re)s?)\\.?") ? 1.5
                : map.getGridDistance();
        double squares = size.squares() * usual / map.getGridDistance();
        return squares < 1 ? 1 / Math.floor(1 / squares + 1e-6) : Math.ceil(squares * 2 - 1e-6) / 2;
    }

    /** {@code squares} null: the usual number for that size. */
    private static void resize(MapToken token, CreatureSize size, Double squares) {
        double chosen = squares == null ? size.squares() : squares;
        if (!size.allows(chosen)) {
            throw new BadRequestException(size == CreatureSize.GARGANTUAN
                    ? "A Gargantuan token is 4 to " + CreatureSize.MAX_SQUARES + " squares wide"
                    : "That size doesn't take up that many squares");
        }
        token.resize(size, chosen);
    }

    static void checkInitiative(int initiative) {
        if (initiative < -MAX_INITIATIVE || initiative > MAX_INITIATIVE) {
            throw new BadRequestException("Initiative must be between -" + MAX_INITIATIVE + " and " + MAX_INITIATIVE);
        }
    }

    private static void checkHp(Integer hp, Integer maxHp) {
        if (maxHp != null && (maxHp < 1 || maxHp > MAX_HP)) {
            throw new BadRequestException("Max HP must be 1 to " + MAX_HP);
        }
        if (hp != null && (hp < -MAX_HP || hp > MAX_HP)) {
            throw new BadRequestException("HP must be between -" + MAX_HP + " and " + MAX_HP);
        }
        if (hp != null && maxHp == null) {
            throw new BadRequestException("Set max HP as well");
        }
    }

    static List<String> cleanConditions(List<String> conditions) {
        Set<String> clean = new LinkedHashSet<>();
        for (String condition : conditions) {
            String name = condition == null ? "" : condition.strip().replaceAll("\\s+", " ");
            if (name.isEmpty()) {
                continue;
            }
            if (name.length() > MAX_CONDITION_LENGTH) {
                throw new BadRequestException("Conditions must be " + MAX_CONDITION_LENGTH + " characters or fewer");
            }
            clean.add(name);
        }
        if (clean.size() > MAX_CONDITIONS) {
            throw new BadRequestException("At most " + MAX_CONDITIONS + " conditions per token");
        }
        return List.copyOf(clean);
    }

    // --- Combat (turns are in CombatService) ---

    /** The combat as the GM or a player may see it: players don't learn that a token they can't see is acting. */
    static CombatResponse combatFor(CampaignMap map, boolean gm, String viewerUsername) {
        MapToken turn = map.getTurnToken();
        boolean visible = turn != null && (gm || TokenSight.of(turn).includes(viewerUsername));
        return new CombatResponse(map.getPublicId(), map.getCombatRound(), visible ? turn.getPublicId() : null);
    }

    /** Tells every GM and, if the map is shown live, every player whose turn it is. */
    void publishCombat(CampaignMap map) {
        events.publishEvent(new TurnChangedEvent(map.getCampaign().getId(), map.getId()));
        Campaign campaign = map.getCampaign();
        Readers readers = readers(campaign);
        if (!readers.gms().isEmpty()) {
            events.publishEvent(LiveDelivery.toUsers(LiveEvent.combat(campaign.getPublicId(), combatFor(map, true, null)), readers.gms()));
        }
        if (!readers.players().isEmpty() && liveSessionService.isShownToTable(campaign, map.getId())) {
            // One event for everyone who may see the same: in the fog, that differs for who plays the token.
            readers.players().stream()
                    .collect(Collectors.groupingBy(player -> combatFor(map, false, player), Collectors.toSet()))
                    .forEach((combat, players) ->
                            events.publishEvent(LiveDelivery.toUsers(LiveEvent.combat(campaign.getPublicId(), combat), players)));
        }
    }

    /** Call before tokens leave the order; returns true if the combat changed (then call publishCombat). */
    private boolean leaveCombat(CampaignMap map, List<MapToken> leaving) {
        if (map.getCombatRound() == 0) {
            return false;
        }
        List<MapToken> order = TurnOrder.of(tokenRepository.findByMapOrderByKindAscNumberAsc(map));
        boolean changed = TurnOrder.leave(map, order, leaving);
        if (changed) {
            mapRepository.save(map);
        }
        return changed;
    }

    private static boolean isTurnOf(CampaignMap map, MapToken token) {
        return map.getTurnToken() != null && map.getTurnToken().getId().equals(token.getId());
    }

    private static double clamp(double value) {
        if (Double.isNaN(value)) {
            return 0.5;
        }
        return Math.max(0, Math.min(1, value));
    }

    private static List<String> ids(List<MapToken> tokens) {
        return tokens.stream().map(MapToken::getPublicId).toList();
    }

    // --- A character's sheet ---

    /** Null for a token without a character. */
    private SheetRoles sheet(MapToken token) {
        return token.getCharacter() == null ? null : sheetTemplates.roles(token.getCharacter());
    }

    private static boolean keepsHp(SheetRoles sheet) {
        return sheet != null && sheet.hasHp();
    }

    private static boolean keepsConditions(SheetRoles sheet) {
        return sheet != null && sheet.hasConditions();
    }

    private void requireOwnHp(MapToken token) {
        if (keepsHp(sheet(token))) {
            throw new BadRequestException(token.displayName() + "'s HP is on its sheet. Change it there");
        }
    }

    private static Integer whole(Double number) {
        return number == null ? null : Integer.valueOf((int) Math.round(number));
    }

    /**
     * A token for one reader: the GM sees everything; a player sees HP numbers only on their own character.
     * "Bloodied" and "down" are for everyone, also when the sheet keeps its HP private.
     */
    MapTokenResponse toResponse(MapToken token, boolean gm, String viewerUsername) {
        String owner = token.getKind() == TokenKind.PC && token.getCharacter().getOwner() != null
                ? token.getCharacter().getOwner().getUsername() : null;
        boolean own = gm || (owner != null && owner.equals(viewerUsername));

        SheetRoles sheet = sheet(token);
        Integer hp = token.getHp();
        Integer maxHp = token.getMaxHp();
        if (keepsHp(sheet)) {
            SheetRoles.Hp onSheet = sheet.hp();
            hp = whole(onSheet.current());
            maxHp = whole(onSheet.max());
        }
        List<String> conditions = token.conditionList();
        if (keepsConditions(sheet)) {
            conditions = own || sheet.conditionsArePublic() ? sheet.conditionNames() : List.of();
        }
        return new MapTokenResponse(
                token.getPublicId(),
                token.getMap().getPublicId(),
                token.getKind(),
                token.getNumber(),
                token.code(),
                gm || token.getPlayerName() == null ? token.displayName() : token.getPlayerName(),
                token.getCharacter() == null ? null : token.getCharacter().getPublicId(),
                token.getNpc() == null ? null : token.getNpc().getPublicId(),
                owner,
                token.picture() == null ? null : token.picture().getPublicId(),
                token.getX(),
                token.getY(),
                token.getCreatureSize(),
                token.getSize(),
                gm ? token.normalSize() : null,
                token.getRotation(),
                token.isHidden(),
                token.isLocked(),
                own ? hp : null,
                own ? maxHp : null,
                health(hp, maxHp),
                conditions,
                token.getInitiative(),
                gm && token.getGroup() != null ? token.getGroup().getPublicId() : null,
                gm && token.getGroup() != null ? token.getGroup().getName() : null,
                token.getGroup() != null ? token.getGroup().getColor() : null,
                gm ? token.getPlayerName() : null,
                token.getVersion()
        );
    }

    private static Health health(Integer hp, Integer max) {
        if (hp == null || max == null || max <= 0) {
            return null;
        }
        if (hp <= 0) {
            return Health.DOWN;
        }
        return hp * 2 <= max ? Health.BLOODIED : null;
    }
}
