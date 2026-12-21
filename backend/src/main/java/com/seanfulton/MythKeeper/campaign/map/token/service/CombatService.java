package com.seanfulton.MythKeeper.campaign.map.token.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetPlayService;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.repository.CampaignMapRepository;
import com.seanfulton.MythKeeper.campaign.map.token.dto.CombatResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.NextTurnRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.RollInitiativeRequest;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;
import com.seanfulton.MythKeeper.campaign.map.token.repository.MapTokenRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.dice.DiceRoll;
import com.seanfulton.MythKeeper.dice.DiceRoller;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Initiative and turns on a map. Every token with an initiative score is in the order. The GM rolls
 * for anyone, starts and ends the combat and moves the turn both ways; a player rolls once for their
 * own character and ends their own turn. Timed conditions count down when their token's turn ends.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CombatService {

    private static final String DEFAULT_DICE = "1d20";

    private final MapTokenRepository tokenRepository;
    private final CampaignMapRepository mapRepository;
    private final LiveSessionService liveSessionService;
    private final MapTokenService tokenService;
    private final DiceRoller diceRoller;
    private final SheetTemplateService sheetTemplates;
    private final SheetPlayService sheetPlay;

    public CombatResponse get(Long mapId, CampaignAccess access, User user) {
        CampaignMap map = mapRepository.findByIdAndCampaign(mapId, access.campaign())
                .orElseThrow(() -> new NotFoundException("Map not found"));
        requireVisible(map, access);
        return MapTokenService.combatFor(map, access.isOwnerOrDm(), user.getUsername());
    }

    /** The player whose character acts, and knows it: {@link #playersTurn}. */
    public record PlayersTurn(Long tokenId, String characterName, User player) {}

    /** Empty unless the table sees this combat and the player whose turn it is sees their token in it. */
    public Optional<PlayersTurn> playersTurn(Long mapId) {
        return mapRepository.findById(mapId)
                .filter(map -> map.getCombatRound() > 0 && map.getTurnToken() != null
                        && liveSessionService.isShownToTable(map.getCampaign(), mapId))
                .map(CampaignMap::getTurnToken)
                .filter(token -> token.getKind() == TokenKind.PC && token.getCharacter().getOwner() != null
                        && TokenSight.of(token).includes(token.getCharacter().getOwner().getUsername()))
                .map(token -> new PlayersTurn(token.getId(), token.getCharacter().getName(), token.getCharacter().getOwner()));
    }

    @Transactional
    public List<MapTokenResponse> roll(Long mapId, RollInitiativeRequest request, CampaignAccess access, User user) {
        CampaignMap map = lockMap(mapId, access);
        requireVisible(map, access);
        requireEnabled(access.campaign());
        boolean gm = access.isOwnerOrDm();

        Set<String> wanted = new HashSet<>(request.tokenIds());
        List<MapToken> tokens = tokenRepository.findByMapAndPublicIdIn(map, wanted);
        if (tokens.size() != wanted.size() || (!gm && !tokens.stream().allMatch(token -> TokenSight.of(token).includes(user.getUsername())))) {
            throw new NotFoundException("Token not found on this map");
        }
        if (!gm) {
            for (MapToken token : tokens) {
                if (!MapTokenService.ownedBy(token, user)) {
                    throw new ForbiddenException("You can only roll for your own character");
                }
                if (token.getInitiative() != null) {
                    throw new ConflictException("You already rolled; your GM can change it");
                }
            }
        }

        String given = request.dice() == null || request.dice().isBlank() ? null : request.dice().strip();
        boolean shown = liveSessionService.isShownToTable(access.campaign(), map.getId());
        // A group rolls once and acts together.
        Map<Long, DiceRoll> byGroup = new HashMap<>();
        for (MapToken token : tokens) {
            String dice = given != null ? given : ownDice(token);
            DiceRoll roll = gm && token.getGroup() != null
                    ? byGroup.computeIfAbsent(token.getGroup().getId(), id -> diceRoller.roll(dice))
                    : diceRoller.roll(dice);
            MapTokenService.checkInitiative(roll.total());
            token.setInitiative(roll.total());
            token.bumpVersion();
            if (shown && token.getKind() == TokenKind.PC && TokenSight.of(token).everyone()) {
                liveSessionService.announce(access.campaign(),
                        token.displayName() + " rolled " + roll.total() + " for initiative (" + roll.expression() + ").");
            }
        }
        List<MapToken> saved = tokenRepository.saveAll(tokens);
        tokenService.publish(map, LiveEvent.Type.TOKEN_UPDATED, saved);
        return saved.stream().map(token -> tokenService.toResponse(token, gm, user.getUsername())).toList();
    }

    /** What the character's sheet says, or 1d20 for everyone and everything else. */
    private String ownDice(MapToken token) {
        String dice = token.getCharacter() == null ? null : sheetTemplates.initiative(token.getCharacter());
        return dice == null ? DEFAULT_DICE : dice;
    }

    @Transactional
    public CombatResponse start(Long mapId, CampaignAccess access) {
        access.requireOwnerOrDm();
        CampaignMap map = lockMap(mapId, access);
        requireEnabled(access.campaign());
        if (map.getCombatRound() > 0) {
            throw new ConflictException("Combat is already running on this map");
        }
        List<MapToken> order = order(map);
        if (order.isEmpty()) {
            throw new ConflictException("Roll initiative for someone first");
        }
        map.setCombatRound(1);
        map.setTurnToken(order.get(0));
        announce(map, "Combat started.");
        return changed(map);
    }

    /** "End turn": the GM, or the player whose character is acting. */
    @Transactional
    public CombatResponse next(Long mapId, NextTurnRequest request, CampaignAccess access, User user) {
        CampaignMap map = lockMap(mapId, access);
        requireVisible(map, access);
        requireRunning(map);
        boolean gm = access.isOwnerOrDm();
        MapToken current = map.getTurnToken();
        if (!gm && (current == null || current.isHidden() || !MapTokenService.ownedBy(current, user))) {
            throw new ForbiddenException("It isn't your turn");
        }
        // Two people (or a double click) ending the same turn must not skip the one after it.
        if (current != null && request.turnTokenId() != null && !current.getPublicId().equals(request.turnTokenId())) {
            throw new ConflictException("The turn has already moved on");
        }

        List<MapToken> order = order(map);
        List<MapToken> acting = current == null ? List.of() : TurnOrder.turnOf(order, current);
        TurnOrder.next(map, order);
        // A character's conditions count down on its sheet, if that keeps them; a group's all together.
        if (current != null && (current.getCharacter() == null || !sheetPlay.endTurn(current.getCharacter(), access, user))) {
            List<MapToken> ticked = new ArrayList<>();
            for (MapToken token : acting.isEmpty() ? List.of(current) : acting) {
                List<String> before = token.conditionList();
                List<String> after = TurnOrder.tick(before);
                if (!after.equals(before)) {
                    token.setConditionList(after);
                    token.bumpVersion();
                    ticked.add(token);
                }
            }
            if (!ticked.isEmpty()) {
                tokenService.publish(map, LiveEvent.Type.TOKEN_UPDATED, tokenRepository.saveAll(ticked));
            }
        }
        saveAndTell(map);
        return MapTokenService.combatFor(map, gm, user.getUsername());
    }

    /** The GM's way back from a turn ended too early. Conditions that counted down stay as they are. */
    @Transactional
    public CombatResponse previous(Long mapId, CampaignAccess access) {
        access.requireOwnerOrDm();
        CampaignMap map = lockMap(mapId, access);
        requireRunning(map);
        if (!TurnOrder.previous(map, order(map))) {
            throw new ConflictException("This is the first turn");
        }
        return changed(map);
    }

    /** Ends the combat and clears everyone's initiative, ready for the next one. */
    @Transactional
    public void end(Long mapId, CampaignAccess access) {
        access.requireOwnerOrDm();
        CampaignMap map = lockMap(mapId, access);
        boolean running = map.getCombatRound() > 0;
        List<MapToken> order = order(map);
        TurnOrder.end(map);
        for (MapToken token : order) {
            token.setInitiative(null);
            token.bumpVersion();
        }
        List<MapToken> saved = tokenRepository.saveAll(order);
        tokenService.publish(map, LiveEvent.Type.TOKEN_UPDATED, saved);
        if (running) {
            announce(map, "Combat ended.");
        }
        saveAndTell(map);
    }

    /** Saves the combat, tells everyone and answers the GM. */
    private CombatResponse changed(CampaignMap map) {
        saveAndTell(map);
        return MapTokenService.combatFor(map, true, null);
    }

    private void saveAndTell(CampaignMap map) {
        mapRepository.save(map);
        tokenService.publishCombat(map);
    }

    private void announce(CampaignMap map, String text) {
        if (liveSessionService.isShownToTable(map.getCampaign(), map.getId())) {
            liveSessionService.announce(map.getCampaign(), text);
        }
    }

    private List<MapToken> order(CampaignMap map) {
        return TurnOrder.of(tokenRepository.findByMapOrderByKindAscNumberAsc(map));
    }

    /** One change of the turn at a time: holds the map row until the transaction ends. */
    private CampaignMap lockMap(Long mapId, CampaignAccess access) {
        return mapRepository.lockByIdAndCampaign(mapId, access.campaign())
                .orElseThrow(() -> new NotFoundException("Map not found"));
    }

    private void requireVisible(CampaignMap map, CampaignAccess access) {
        if (!access.isOwnerOrDm() && !liveSessionService.isShownToTable(access.campaign(), map.getId())) {
            throw new NotFoundException("Map not found");
        }
    }

    private static void requireEnabled(Campaign campaign) {
        if (!campaign.isInitiativeEnabled()) {
            throw new ConflictException("Initiative is turned off in this campaign");
        }
    }

    private static void requireRunning(CampaignMap map) {
        if (map.getCombatRound() == 0) {
            throw new ConflictException("No combat is running on this map");
        }
    }
}
