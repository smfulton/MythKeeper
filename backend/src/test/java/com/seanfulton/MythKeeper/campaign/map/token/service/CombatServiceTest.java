package com.seanfulton.MythKeeper.campaign.map.token.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetPlayService;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.image.TokenImageService;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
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
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.dice.DiceRoller;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

class CombatServiceTest {

    private final MapTokenRepository tokens = mock(MapTokenRepository.class);
    private final CampaignMapRepository maps = mock(CampaignMapRepository.class);
    private final CampaignMemberRepository members = mock(CampaignMemberRepository.class);
    private final LiveSessionService live = mock(LiveSessionService.class);
    private final SheetTemplateService sheets = mock(SheetTemplateService.class);
    private final List<LiveDelivery> deliveries = new ArrayList<>();
    private final List<MapToken> onMap = new ArrayList<>();

    private MapTokenService tokenService;
    private CombatService service;
    private Campaign campaign;
    private CampaignMap map;
    private User gm;
    private User pip;
    private MapToken rogue;
    private MapToken goblin;
    private MapToken ogre;

    @BeforeEach
    void setUp() {
        ApplicationEventPublisher events = event -> {
            if (event instanceof LiveDelivery delivery) {
                deliveries.add(delivery);
            }
        };
        tokenService = new MapTokenService(tokens, mock(com.seanfulton.MythKeeper.campaign.map.token.repository.TokenGroupRepository.class), maps, mock(PlayerCharacterRepository.class), mock(NpcRepository.class),
                members, mock(com.seanfulton.MythKeeper.campaign.screen.repository.TableScreenRepository.class), live, sheets, mock(TokenImageService.class), mock(EntityManager.class), events);
        service = new CombatService(tokens, maps, live, tokenService, new DiceRoller(), sheets, mock(SheetPlayService.class));

        gm = user(1L, "gwen");
        pip = user(2L, "pip");
        campaign = new Campaign();
        campaign.setId(10L);
        campaign.setPublicId("camp");
        map = new CampaignMap();
        map.setId(5L);
        map.setPublicId("map");
        map.setCampaign(campaign);

        rogue = token(1L, TokenKind.PC, 1);
        PlayerCharacter character = new PlayerCharacter();
        character.setName("Rogue");
        character.setOwner(pip);
        rogue.setCharacter(character);
        goblin = token(2L, TokenKind.ENEMY, 1);
        ogre = token(3L, TokenKind.ENEMY, 2);

        lenient().when(maps.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(map));
        lenient().when(maps.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(map));
        lenient().when(tokens.findByMapOrderByKindAscNumberAsc(map)).thenAnswer(call -> List.copyOf(onMap));
        lenient().when(tokens.findByIdAndMap(any(), any())).thenAnswer(call ->
                onMap.stream().filter(token -> token.getId().equals(call.getArgument(0))).findFirst());
        lenient().when(tokens.findByMapAndPublicIdIn(any(), anyCollection())).thenAnswer(call -> onMap.stream()
                .filter(token -> call.<Collection<String>>getArgument(1).contains(token.getPublicId())).toList());
        lenient().when(tokens.save(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(tokens.saveAll(anyList())).thenAnswer(call -> call.getArgument(0));
        lenient().when(members.findByCampaignOrderByJoinedAtAsc(campaign))
                .thenReturn(List.of(member(gm, CampaignRole.OWNER), member(pip, CampaignRole.PLAYER)));
        shown(true);
    }

    // --- Rolling ---

    @Test
    void gm_rollsForEach_andPlayersSeeTheScores() {
        List<MapTokenResponse> rolled = service.roll(5L, roll("5", "t1", "t2", "t3"), gmAccess(), gm);

        assertEquals(List.of(5, 5, 5), rolled.stream().map(MapTokenResponse::initiative).toList());
        assertEquals(5, eventsFor("pip").get(0).tokens().get(0).initiative());
    }

    @Test
    void withoutDice_aCharacterRollsItsSheets_andTheOthers1d20() {
        lenient().when(sheets.initiative(rogue.getCharacter())).thenReturn("1d2+100");

        service.roll(5L, roll(" ", "t1", "t2"), gmAccess(), gm);
        assertTrue(rogue.getInitiative() > 100);
        assertTrue(goblin.getInitiative() <= 20);

        service.roll(5L, roll("7", "t1"), gmAccess(), gm);
        assertEquals(7, rogue.getInitiative());

        // A sheet that says nothing.
        lenient().when(sheets.initiative(rogue.getCharacter())).thenReturn(null);
        service.roll(5L, roll(null, "t1"), gmAccess(), gm);
        assertTrue(rogue.getInitiative() <= 20);
    }

    @Test
    void player_rollsOnce_forTheirOwnCharacterOnly() {
        service.roll(5L, roll("1d20+3", "t1"), playerAccess(), pip);
        assertTrue(rogue.getInitiative() >= 4 && rogue.getInitiative() <= 23);

        assertThrows(ConflictException.class, () -> service.roll(5L, roll(null, "t1"), playerAccess(), pip));
        assertThrows(ForbiddenException.class, () -> service.roll(5L, roll(null, "t2"), playerAccess(), pip));
        goblin.setHidden(true);
        assertThrows(NotFoundException.class, () -> service.roll(5L, roll(null, "t2"), playerAccess(), pip));
    }

    @Test
    void roll_refusesUnknownTokens_hugeScores_andCampaignsWithoutInitiative() {
        assertThrows(NotFoundException.class, () -> service.roll(5L, roll(null, "nope"), gmAccess(), gm));
        assertThrows(BadRequestException.class, () -> service.roll(5L, roll("5000", "t1"), gmAccess(), gm));
        campaign.setInitiativeEnabled(false);
        assertThrows(ConflictException.class, () -> service.roll(5L, roll(null, "t1"), gmAccess(), gm));
        assertThrows(ConflictException.class, () -> service.start(5L, gmAccess()));
    }

    // --- Turns ---

    @Test
    void turns_goFromHighToLow_tiesToPlayers_andThenANewRound() {
        order(12, 12, 20);

        assertEquals(new CombatResponse("map", 1, "t3"), service.start(5L, gmAccess()));
        assertEquals("t1", next("t3").turnTokenId());
        assertEquals("t2", next("t1").turnTokenId());
        assertEquals(new CombatResponse("map", 2, "t3"), next("t2"));

        assertEquals(new CombatResponse("map", 1, "t2"), service.previous(5L, gmAccess()));
    }

    @Test
    void start_needsScores_andRunsOnce() {
        assertThrows(ConflictException.class, () -> service.start(5L, gmAccess()));
        order(3, 2, 1);
        assertThrows(ForbiddenException.class, () -> service.start(5L, playerAccess()));
        service.start(5L, gmAccess());
        assertThrows(ConflictException.class, () -> service.start(5L, gmAccess()));
        assertThrows(ConflictException.class, () -> service.previous(5L, gmAccess()));
    }

    @Test
    void player_endsOnlyTheirOwnTurn_andADoubleClickSkipsNobody() {
        order(10, 5, 1);
        service.start(5L, gmAccess());

        assertEquals("t2", service.next(5L, new NextTurnRequest("t1"), playerAccess(), pip).turnTokenId());
        assertThrows(ForbiddenException.class, () -> service.next(5L, new NextTurnRequest("t1"), playerAccess(), pip));
        assertThrows(ConflictException.class, () -> next("t1"));
        assertEquals(2L, map.getTurnToken().getId());
    }

    @Test
    void hiddenTurn_isNotNamedToPlayers() {
        order(1, 5, 10);
        ogre.setHidden(true);
        service.start(5L, gmAccess());

        assertEquals("t3", last(eventsFor("gwen")).combat().turnTokenId());
        assertNull(last(eventsFor("pip")).combat().turnTokenId());
        assertNull(service.get(5L, playerAccess(), pip).turnTokenId());
        shown(false);
        assertThrows(NotFoundException.class, () -> service.get(5L, playerAccess(), pip));
    }

    @Test
    void timedConditions_countDownWhenTheTurnEnds() {
        order(10, 5, 1);
        rogue.setConditionList(List.of("Poisoned (2)", "Prone", "Stunned (1)"));
        service.start(5L, gmAccess());

        next("t1");
        assertEquals(List.of("Poisoned (1)", "Prone"), rogue.conditionList());
        next("t2");
        next("t3");
        next("t1");
        assertEquals(List.of("Prone"), rogue.conditionList());
    }

    // --- Leaving the order ---

    @Test
    void removingTheActingToken_passesTheTurnOn() {
        order(10, 5, 1);
        service.start(5L, gmAccess());

        tokenService.remove(5L, 1L, gmAccess());
        assertEquals(2L, map.getTurnToken().getId());
        assertEquals("t2", last(eventsFor("pip")).combat().turnTokenId());

        onMap.remove(rogue);
        next("t2");
        tokenService.remove(5L, 3L, gmAccess());
        assertEquals(2L, map.getTurnToken().getId());
        assertEquals(2, map.getCombatRound(), "after the last one comes a new round");
    }

    @Test
    void removingEveryone_orEnding_stopsTheCombat() {
        order(null, 5, null);
        service.start(5L, gmAccess());
        tokenService.remove(5L, 2L, gmAccess());
        assertEquals(0, map.getCombatRound());
        assertNull(map.getTurnToken());

        order(3, 2, 1);
        service.start(5L, gmAccess());
        service.end(5L, gmAccess());
        assertEquals(new CombatResponse("map", 0, null), service.get(5L, gmAccess(), gm));
        assertTrue(onMap.stream().allMatch(token -> token.getInitiative() == null));
        assertThrows(ConflictException.class, () -> next(null));
        assertFalse(deliveries.isEmpty());
    }

    private CombatResponse next(String seen) {
        return service.next(5L, new NextTurnRequest(seen), gmAccess(), gm);
    }

    private void order(Integer rogueScore, Integer goblinScore, Integer ogreScore) {
        rogue.setInitiative(rogueScore);
        goblin.setInitiative(goblinScore);
        ogre.setInitiative(ogreScore);
    }

    private static RollInitiativeRequest roll(String dice, String... ids) {
        return new RollInitiativeRequest(List.of(ids), dice);
    }

    private List<LiveEvent> eventsFor(String username) {
        return deliveries.stream().filter(d -> d.usernames().contains(username)).map(LiveDelivery::event).toList();
    }

    private static LiveEvent last(List<LiveEvent> list) {
        return list.get(list.size() - 1);
    }

    private void shown(boolean shown) {
        lenient().when(live.isShownToTable(campaign, 5L)).thenReturn(shown);
    }

    private CampaignAccess gmAccess() {
        return new CampaignAccess(campaign, CampaignRole.OWNER);
    }

    private CampaignAccess playerAccess() {
        return new CampaignAccess(campaign, CampaignRole.PLAYER);
    }

    private MapToken token(Long id, TokenKind kind, int number) {
        MapToken token = new MapToken();
        token.setId(id);
        token.setPublicId("t" + id);
        token.setMap(map);
        token.setKind(kind);
        token.setNumber(number);
        token.setName("Enemy " + number);
        onMap.add(token);
        return token;
    }

    private CampaignMember member(User user, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setCampaign(campaign);
        member.setUser(user);
        member.setRole(role);
        return member;
    }

    private static User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setDisplayName(username);
        return user;
    }
}
