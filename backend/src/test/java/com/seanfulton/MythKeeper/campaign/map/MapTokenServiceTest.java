package com.seanfulton.MythKeeper.campaign.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.image.TokenImageService;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.repository.CampaignMapRepository;
import com.seanfulton.MythKeeper.campaign.map.token.dto.AddTokensRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MoveTokensRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.RestoreTokenRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.UpdateTokenRequest;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;
import com.seanfulton.MythKeeper.campaign.map.token.repository.MapTokenRepository;
import com.seanfulton.MythKeeper.campaign.map.token.repository.TokenGroupRepository;
import com.seanfulton.MythKeeper.campaign.map.token.service.MapTokenService;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

@ExtendWith(MockitoExtension.class)
class MapTokenServiceTest {

    @Mock private MapTokenRepository tokenRepository;
    @Mock private TokenGroupRepository groupRepository;
    @Mock private CampaignMapRepository mapRepository;
    @Mock private PlayerCharacterRepository characterRepository;
    @Mock private NpcRepository npcRepository;
    @Mock private CampaignMemberRepository memberRepository;

    @Mock
    private com.seanfulton.MythKeeper.campaign.screen.repository.TableScreenRepository screens;
    @Mock private LiveSessionService liveSessionService;
    @Mock private SheetTemplateService sheetTemplates;
    @Mock private TokenImageService images;
    @Mock private EntityManager entityManager;
    @Mock private ApplicationEventPublisher events;

    private MapTokenService service;
    private final List<LiveDelivery> deliveries = new ArrayList<>();
    private final AtomicLong ids = new AtomicLong(100);

    private Campaign campaign;
    private CampaignMap map;
    private User gm;
    private User pip;
    private User wren;
    private PlayerCharacter pipsCharacter;
    private PlayerCharacter wrensCharacter;

    @BeforeEach
    void setUp() {
        service = new MapTokenService(tokenRepository, groupRepository, mapRepository, characterRepository, npcRepository,
                memberRepository, screens, liveSessionService, sheetTemplates, images, entityManager, events);

        gm = user(1L, "gwen");
        pip = user(3L, "pip");
        wren = user(4L, "wren");
        campaign = new Campaign();
        campaign.setId(10L);
        campaign.setPublicId("p" + campaign.getId());
        map = new CampaignMap();
        map.setId(5L);
        map.setPublicId("p" + map.getId());
        map.setCampaign(campaign);
        map.setWidth(1000);
        map.setHeight(500);

        pipsCharacter = character(20L, "Pip's Rogue", pip);
        wrensCharacter = character(21L, "Wren the Bold", wren);

        lenient().when(mapRepository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(map));
        lenient().when(mapRepository.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(map));
        lenient().doAnswer(inv -> deliveries.add(inv.getArgument(0))).when(events).publishEvent(any(Object.class));
        lenient().when(tokenRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<MapToken> list = inv.getArgument(0);
            list.forEach(this::assignId);
            return list;
        });
        lenient().when(tokenRepository.save(any())).thenAnswer(inv -> assignId(inv.getArgument(0)));
        lenient().when(memberRepository.findByCampaignOrderByJoinedAtAsc(campaign)).thenReturn(List.of(
                member(gm, CampaignRole.OWNER), member(pip, CampaignRole.PLAYER), member(wren, CampaignRole.PLAYER)));
    }

    // --- Placing and numbering ---

    @Test
    void addEnemies_numbersThem_namesThem_andLaysThemOut() {
        List<MapTokenResponse> goblins = service.add(5L, enemies("Goblin", 3, 7), gmAccess(), gm);

        assertEquals(List.of("E1", "E2", "E3"), goblins.stream().map(MapTokenResponse::code).toList());
        assertEquals(List.of("Goblin 1", "Goblin 2", "Goblin 3"), goblins.stream().map(MapTokenResponse::name).toList());
        assertEquals(7, goblins.get(0).hp()); // hp starts at max
        // A block of two by two, centred where they were dropped.
        assertEquals(0.5, (goblins.get(0).x() + goblins.get(1).x()) / 2, 1e-9);
        assertEquals(goblins.get(0).x(), goblins.get(2).x(), 1e-9);
        assertTrue(goblins.get(2).y() > goblins.get(0).y());
        // Added together, they are a group the GM sees.
        assertEquals(List.of("Goblin", "Goblin", "Goblin"), goblins.stream().map(MapTokenResponse::groupName).toList());
        assertEquals(1, goblins.stream().map(MapTokenResponse::groupId).distinct().count());
        assertEquals(4, map.getNextEnemyNumber());
        verify(mapRepository).save(map);
    }

    @Test
    void numbers_areNotReused_untilTheMapIsCleared() {
        service.add(5L, enemies("Orc", 2, (Integer) null), gmAccess(), gm);
        MapToken e2 = token(TokenKind.ENEMY, 2);
        when(tokenRepository.findByIdAndMap(e2.getId(), map)).thenReturn(Optional.of(e2));
        service.remove(5L, e2.getId(), gmAccess());

        assertEquals("E3", service.add(5L, enemies("Orc", 1, (Integer) null), gmAccess(), gm).get(0).code());

        when(tokenRepository.findByMapOrderByKindAscNumberAsc(map)).thenReturn(List.of());
        service.clear(5L, gmAccess());
        assertEquals("E1", service.add(5L, enemies("Orc", 1, (Integer) null), gmAccess(), gm).get(0).code());
    }

    @Test
    void add_problems() {
        assertThrows(ForbiddenException.class, () -> service.add(5L, enemies("Goblin", 1, (Integer) null), playerAccess(), pip));
        assertThrows(BadRequestException.class, () -> service.add(5L, enemies(" ", 1, (Integer) null), gmAccess(), gm));
        assertThrows(BadRequestException.class, () -> service.add(5L, enemies("Goblin", 51, (Integer) null), gmAccess(), gm));
        assertThrows(BadRequestException.class, () -> service.add(5L,
                new AddTokensRequest(TokenKind.ENEMY, null, null, "Goblin", 1, 0.5, 0.5, 5, null, null, null, null, null), gmAccess(), gm));
        when(characterRepository.findByIdAndCampaign(20L, campaign)).thenReturn(Optional.of(pipsCharacter));
        when(tokenRepository.existsByMapAndCharacter(map, pipsCharacter)).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.add(5L, pc(20L), gmAccess(), gm));
        when(mapRepository.lockByIdAndCampaign(99L, campaign)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.add(99L, enemies("Goblin", 1, (Integer) null), gmAccess(), gm));
        assertTrue(deliveries.isEmpty());
    }

    @Test
    void gmOnlyNpc_startsHidden() {
        Npc villain = new Npc();
        villain.setId(30L);
        villain.setPublicId("p" + villain.getId());
        villain.setName("Glasstaff");
        villain.setVisibility(Visibility.GM_ONLY);
        when(npcRepository.findByIdAndCampaign(30L, campaign)).thenReturn(Optional.of(villain));

        MapTokenResponse token = service.add(5L,
                new AddTokensRequest(TokenKind.NPC, null, 30L, null, null, 0.2, 0.2, null, null, false, null, null, null), gmAccess(), gm).get(0);

        assertEquals("N1", token.code());
        assertTrue(token.hidden());
    }

    // --- What players see ---

    @Test
    void players_seeTokens_onlyOnTheShownMap_neverHidden_andHpOnlyOnTheirOwn() {
        MapToken goblin = token(TokenKind.ENEMY, 1);
        goblin.setHp(3);
        goblin.setMaxHp(7);
        MapToken lurker = token(TokenKind.ENEMY, 2);
        lurker.setHidden(true);
        MapToken mine = pcToken(pipsCharacter, 1);
        mine.setHp(10);
        mine.setMaxHp(12);
        MapToken wrens = pcToken(wrensCharacter, 2);
        wrens.setHp(0);
        wrens.setMaxHp(9);
        when(tokenRepository.findByMapOrderByKindAscNumberAsc(map)).thenReturn(List.of(mine, wrens, goblin, lurker));

        assertThrows(NotFoundException.class, () -> service.list(5L, playerAccess(), pip));

        when(liveSessionService.isShownToTable(campaign, 5L)).thenReturn(true);
        List<MapTokenResponse> seen = service.list(5L, playerAccess(), pip);

        assertEquals(List.of("P1", "P2", "E1"), seen.stream().map(MapTokenResponse::code).toList());
        assertEquals(10, seen.get(0).hp()); // own token
        assertNull(seen.get(1).hp());       // someone else's
        assertNull(seen.get(1).maxHp());
        assertEquals(MapTokenResponse.Health.DOWN, seen.get(1).health());
        assertNull(seen.get(2).hp());       // enemy
        assertEquals(MapTokenResponse.Health.BLOODIED, seen.get(2).health());

        List<MapTokenResponse> gmView = service.list(5L, gmAccess(), gm);
        assertEquals(4, gmView.size());
        assertEquals(3, gmView.get(2).hp());
    }

    @Test
    void changes_toAMapNotShown_goOnlyToGms() {
        service.add(5L, enemies("Goblin", 1, 7), gmAccess(), gm);

        assertEquals(1, deliveries.size());
        assertEquals(Set.of("gwen"), deliveries.get(0).usernames());
        assertEquals(7, deliveries.get(0).event().tokens().get(0).hp());
    }

    @Test
    void changes_toTheShownMap_reachPlayers_withoutHpNumbers() {
        when(liveSessionService.isShownToTable(campaign, 5L)).thenReturn(true);

        service.add(5L, enemies("Goblin", 1, 7), gmAccess(), gm);

        LiveDelivery toPip = forUser("pip").get(0);
        assertFalse(toPip.toTable());
        assertEquals(LiveEvent.Type.TOKEN_ADDED, toPip.event().type());
        assertNull(toPip.event().tokens().get(0).hp());
        assertEquals(1, forUser("wren").size());
        assertEquals(7, forUser("gwen").get(0).event().tokens().get(0).hp());
    }

    @Test
    void hiddenTokens_neverReachPlayers_andRevealArrivesAsAdded_hideAsRemoved() {
        when(liveSessionService.isShownToTable(campaign, 5L)).thenReturn(true);
        service.add(5L, new AddTokensRequest(TokenKind.ENEMY, null, null, "Ogre", 1, 0.5, 0.5, null, null, true, null, null, null), gmAccess(), gm);
        assertTrue(forUser("pip").isEmpty());

        MapToken ogre = token(TokenKind.ENEMY, 1);
        ogre.setHidden(true);
        when(tokenRepository.findByIdAndMap(ogre.getId(), map)).thenReturn(Optional.of(ogre));

        // A hidden token's other changes stay with the GM.
        service.update(5L, ogre.getId(), new UpdateTokenRequest(null, null, true, null, null, null, null, null, null, null, null, null, null), gmAccess(), gm);
        assertTrue(forUser("pip").isEmpty());

        service.update(5L, ogre.getId(), new UpdateTokenRequest(null, false, null, null, null, null, null, null, null, null, null, null, null), gmAccess(), gm);
        assertEquals(LiveEvent.Type.TOKEN_ADDED, forUser("pip").get(0).event().type());

        service.update(5L, ogre.getId(), new UpdateTokenRequest(null, true, null, null, null, null, null, null, null, null, null, null, null), gmAccess(), gm);
        LiveDelivery hidden = forUser("pip").get(1);
        assertEquals(LiveEvent.Type.TOKEN_REMOVED, hidden.event().type());
        assertEquals(List.of(ogre.getPublicId()), hidden.event().removedTokenIds());

        // Removing a hidden token: players never knew it, so they hear nothing.
        service.remove(5L, ogre.getId(), gmAccess());
        assertEquals(2, forUser("pip").size());
    }

    // --- Moving ---

    @Test
    void player_movesOwnUnlockedToken_onlyOnTheShownMap() {
        MapToken mine = pcToken(pipsCharacter, 1);
        when(tokenRepository.findByMapAndPublicIdIn(any(), anyCollection())).thenReturn(List.of(mine));

        assertThrows(NotFoundException.class, () -> service.move(5L, moves(mine, 0.3, 0.4), playerAccess(), pip));

        when(liveSessionService.isShownToTable(campaign, 5L)).thenReturn(true);
        MapTokenResponse moved = service.move(5L, moves(mine, 0.3, 1.7), playerAccess(), pip).get(0);

        assertEquals(0.3, moved.x());
        assertEquals(1.0, moved.y()); // kept on the map
        assertEquals(1, moved.version());
        assertEquals(LiveEvent.Type.TOKEN_MOVED, forUser("wren").get(0).event().type());
    }

    @Test
    void player_cantMoveOthers_lockedOrHidden() {
        when(liveSessionService.isShownToTable(campaign, 5L)).thenReturn(true);
        MapToken wrens = pcToken(wrensCharacter, 2);
        when(tokenRepository.findByMapAndPublicIdIn(any(), anyCollection())).thenReturn(List.of(wrens));
        assertThrows(ForbiddenException.class, () -> service.move(5L, moves(wrens, 0.3, 0.3), playerAccess(), pip));

        MapToken goblin = token(TokenKind.ENEMY, 1);
        when(tokenRepository.findByMapAndPublicIdIn(any(), anyCollection())).thenReturn(List.of(goblin));
        assertThrows(ForbiddenException.class, () -> service.move(5L, moves(goblin, 0.3, 0.3), playerAccess(), pip));

        MapToken mine = pcToken(pipsCharacter, 1);
        mine.setLocked(true);
        when(tokenRepository.findByMapAndPublicIdIn(any(), anyCollection())).thenReturn(List.of(mine));
        assertThrows(ConflictException.class, () -> service.move(5L, moves(mine, 0.3, 0.3), playerAccess(), pip));

        mine.setLocked(false);
        mine.setHidden(true);
        assertThrows(ForbiddenException.class, () -> service.move(5L, moves(mine, 0.3, 0.3), playerAccess(), pip));
        verify(tokenRepository, never()).saveAll(anyList());
    }

    @Test
    void gm_movesSeveralTogether_evenWithAStaleVersion_butNotLocked() {
        MapToken a = token(TokenKind.ENEMY, 1);
        MapToken b = token(TokenKind.ENEMY, 2);
        b.setVersion(4);
        when(tokenRepository.findByMapAndPublicIdIn(any(), anyCollection())).thenReturn(List.of(a, b));

        List<MapTokenResponse> moved = service.move(5L, new MoveTokensRequest(List.of(
                new MoveTokensRequest.Move(a.getPublicId(), 0.1, 0.1, 0L),
                new MoveTokensRequest.Move(b.getPublicId(), 0.2, 0.2, 1L))), gmAccess(), gm);

        assertEquals(2, moved.size());
        assertEquals(0.2, moved.get(1).x()); // the later drop wins
        assertEquals(5, moved.get(1).version());

        b.setLocked(true);
        when(tokenRepository.findByMapAndPublicIdIn(any(), anyCollection())).thenReturn(List.of(b));
        assertThrows(ConflictException.class, () -> service.move(5L, moves(b, 0.5, 0.5), gmAccess(), gm));
    }

    @Test
    void move_ofATokenNotOnThisMap_isNotFound() {
        when(tokenRepository.findByMapAndPublicIdIn(any(), anyCollection())).thenReturn(List.of());
        assertThrows(NotFoundException.class, () -> service.move(5L,
                new MoveTokensRequest(List.of(new MoveTokensRequest.Move("p999", 0.1, 0.1, null))), gmAccess(), gm));
    }

    // --- Changing ---

    @Test
    void player_setsConditions_onOwnTokenOnly() {
        when(liveSessionService.isShownToTable(campaign, 5L)).thenReturn(true);
        MapToken mine = pcToken(pipsCharacter, 1);
        when(tokenRepository.findByIdAndMap(mine.getId(), map)).thenReturn(Optional.of(mine));

        MapTokenResponse updated = service.update(5L, mine.getId(),
                new UpdateTokenRequest(null, null, null, null, null, null, null, null, null, List.of(" Prone ", "prone", "Prone", "", "Concentrating"), null, null, null),
                playerAccess(), pip);
        assertEquals(List.of("Prone", "prone", "Concentrating"), updated.conditions());

        assertThrows(ForbiddenException.class, () -> service.update(5L, mine.getId(),
                new UpdateTokenRequest(null, null, null, null, null, null, 99, null, null, null, null, null, null), playerAccess(), pip));

        MapToken wrens = pcToken(wrensCharacter, 2);
        when(tokenRepository.findByIdAndMap(wrens.getId(), map)).thenReturn(Optional.of(wrens));
        assertThrows(ForbiddenException.class, () -> service.update(5L, wrens.getId(),
                new UpdateTokenRequest(null, null, null, null, null, null, null, null, null, List.of("Prone"), null, null, null), playerAccess(), pip));
    }

    @Test
    void gm_setsHp_andHealthFollows() {
        MapToken goblin = token(TokenKind.ENEMY, 1);
        when(tokenRepository.findByIdAndMap(goblin.getId(), map)).thenReturn(Optional.of(goblin));

        MapTokenResponse full = service.update(5L, goblin.getId(), hp(null, 8), gmAccess(), gm);
        assertEquals(8, full.hp());
        assertNull(full.health());
        assertEquals(MapTokenResponse.Health.BLOODIED, service.update(5L, goblin.getId(), hp(4, null), gmAccess(), gm).health());
        assertEquals(MapTokenResponse.Health.DOWN, service.update(5L, goblin.getId(), hp(-2, null), gmAccess(), gm).health());

        MapTokenResponse cleared = service.update(5L, goblin.getId(),
                new UpdateTokenRequest(null, null, null, null, null, null, null, null, true, null, null, null, null), gmAccess(), gm);
        assertNull(cleared.maxHp());
        assertThrows(BadRequestException.class, () -> service.update(5L, goblin.getId(), hp(3, 0), gmAccess(), gm));
        assertThrows(BadRequestException.class, () -> service.update(5L, goblin.getId(),
                new UpdateTokenRequest(null, null, null, null, 7.0, null, null, null, null, null, null, null, null), gmAccess(), gm));
        assertThrows(BadRequestException.class, () -> service.update(5L, goblin.getId(),
                new UpdateTokenRequest(null, null, null, null, null, null, null, null, null, List.of("x".repeat(31)), null, null, null), gmAccess(), gm));
    }

    // --- Sizes ---

    @Test
    void newTokens_startAtTheirCharactersNpcsOrChosenSize() {
        pipsCharacter.setCreatureSize(CreatureSize.SMALL);
        when(characterRepository.findByIdAndCampaign(20L, campaign)).thenReturn(Optional.of(pipsCharacter));
        MapTokenResponse rogue = service.add(5L, pc(20L), gmAccess(), gm).get(0);
        assertEquals(CreatureSize.SMALL, rogue.creatureSize());
        assertEquals(1, rogue.size());

        Npc dragon = new Npc();
        dragon.setId(30L);
        dragon.setName("Cryovain");
        dragon.setCreatureSize(CreatureSize.GARGANTUAN);
        when(npcRepository.findByIdAndCampaign(30L, campaign)).thenReturn(Optional.of(dragon));
        MapTokenResponse npc = service.add(5L,
                new AddTokensRequest(TokenKind.NPC, null, 30L, null, null, 0.2, 0.2, null, null, false, null, null, null), gmAccess(), gm).get(0);
        assertEquals(CreatureSize.GARGANTUAN, npc.creatureSize());
        assertEquals(4, npc.size());

        map.setGridCell(100.0); // a tenth of the map's width
        List<MapTokenResponse> rats = service.add(5L, enemies("Rat", 2, CreatureSize.TINY), gmAccess(), gm);
        assertEquals(0.5, rats.get(0).size());
        assertEquals(0.05, rats.get(1).x() - rats.get(0).x(), 1e-9); // two to a square
        assertEquals(0.3, spacing(service.add(5L, enemies("Giant", 2, CreatureSize.HUGE), gmAccess(), gm)), 1e-9);
        map.setGridDistance(10); // feet to a square
        assertEquals(0.05, spacing(service.add(5L, enemies("Orc", 2, CreatureSize.MEDIUM), gmAccess(), gm)), 1e-9);
        assertEquals(0.15, spacing(service.add(5L, enemies("Giant", 2, CreatureSize.HUGE), gmAccess(), gm)), 1e-9);
        assertEquals(CreatureSize.MEDIUM, service.add(5L, enemies("Orc", 1, (CreatureSize) null), gmAccess(), gm).get(0).creatureSize());
    }

    @Test
    void gm_resizesAToken_withinWhatTheSizeAllows() {
        MapToken token = pcToken(pipsCharacter, 1);
        when(tokenRepository.findByIdAndMap(token.getId(), map)).thenReturn(Optional.of(token));

        double[] usual = {0.5, 1, 1, 2, 3, 4};
        for (CreatureSize size : CreatureSize.values()) {
            MapTokenResponse resized = resize(token, size, null);
            assertEquals(size, resized.creatureSize());
            assertEquals(usual[size.ordinal()], resized.size());
            assertEquals(CreatureSize.MEDIUM, resized.normalSize());
        }
        assertEquals(6, resize(token, CreatureSize.GARGANTUAN, 6.0).size());
        assertEquals(5, resize(token, null, 5.0).size()); // keeps the name

        assertThrows(BadRequestException.class, () -> resize(token, CreatureSize.GARGANTUAN, 7.0));
        assertThrows(BadRequestException.class, () -> resize(token, CreatureSize.GARGANTUAN, 4.5));
        assertThrows(BadRequestException.class, () -> resize(token, CreatureSize.TINY, 1.0));
        assertThrows(BadRequestException.class, () -> resize(token, CreatureSize.LARGE, Double.NaN));
        assertEquals(CreatureSize.MEDIUM, pipsCharacter.getCreatureSize()); // only the token changed
    }

    @Test
    void player_cantResizeATokenEvenTheirOwn_norLearnItsNormalSize() {
        when(liveSessionService.isShownToTable(campaign, 5L)).thenReturn(true);
        MapToken mine = pcToken(pipsCharacter, 1);
        when(tokenRepository.findByIdAndMap(mine.getId(), map)).thenReturn(Optional.of(mine));
        for (UpdateTokenRequest request : List.of(size(CreatureSize.HUGE, null), size(null, 1.0))) {
            assertThrows(ForbiddenException.class, () -> service.update(5L, mine.getId(), request, playerAccess(), pip));
        }
        assertEquals(CreatureSize.MEDIUM, mine.getCreatureSize());

        resize(mine, CreatureSize.LARGE, null);
        assertEquals(CreatureSize.LARGE, forUser("pip").get(0).event().tokens().get(0).creatureSize());
        assertNull(forUser("pip").get(0).event().tokens().get(0).normalSize());
        assertEquals(CreatureSize.MEDIUM, forUser("gwen").get(0).event().tokens().get(0).normalSize());
    }

    @Test
    void characterChanged_leavesItsTokens_butTellsTheGmTheirNormalSize() {
        MapToken token = pcToken(pipsCharacter, 1);
        when(tokenRepository.findByCharacter(pipsCharacter)).thenReturn(List.of(token));
        pipsCharacter.setCreatureSize(CreatureSize.SMALL);

        service.characterChanged(pipsCharacter);

        MapTokenResponse sent = forUser("gwen").get(0).event().tokens().get(0);
        assertEquals(CreatureSize.MEDIUM, sent.creatureSize());
        assertEquals(CreatureSize.SMALL, sent.normalSize());
    }

    // --- Undo ---

    @Test
    void restore_putsATokenBack_withItsNumber_unlessTaken() {
        map.setNextEnemyNumber(4);
        when(tokenRepository.existsByMapAndKindAndNumber(map, TokenKind.ENEMY, 2)).thenReturn(false);

        MapTokenResponse back = service.restore(5L, restore(2), gmAccess(), gm);
        assertEquals("E2", back.code());
        assertEquals(List.of("Prone"), back.conditions());
        assertEquals(CreatureSize.GARGANTUAN, back.creatureSize());
        assertEquals(5, back.size());
        assertEquals(CreatureSize.HUGE, back.normalSize());

        when(tokenRepository.existsByMapAndKindAndNumber(map, TokenKind.ENEMY, 3)).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.restore(5L, restore(3), gmAccess(), gm));
        assertThrows(ConflictException.class, () -> service.restore(5L, restore(4), gmAccess(), gm)); // never handed out
        assertThrows(ForbiddenException.class, () -> service.restore(5L, restore(2), playerAccess(), pip));
    }

    // --- Helpers ---

    private RestoreTokenRequest restore(int number) {
        return new RestoreTokenRequest(TokenKind.ENEMY, number, null, null, "Goblin " + number,
                0.4, 0.4, CreatureSize.GARGANTUAN, 5, CreatureSize.HUGE, 0, false, false, 3, 7, List.of("Prone"), null, null, null, null);
    }

    private MapTokenResponse resize(MapToken token, CreatureSize size, Double squares) {
        return service.update(5L, token.getId(), size(size, squares), gmAccess(), gm);
    }

    private static UpdateTokenRequest size(CreatureSize size, Double squares) {
        return new UpdateTokenRequest(null, null, null, size, squares, null, null, null, null, null, null, null, null);
    }

    private static double spacing(List<MapTokenResponse> tokens) {
        return tokens.get(1).x() - tokens.get(0).x();
    }

    private static AddTokensRequest enemies(String name, int count, CreatureSize size) {
        return new AddTokensRequest(TokenKind.ENEMY, null, null, name, count, 0.5, 0.5, null, null, null, size, null, null);
    }

    private static UpdateTokenRequest hp(Integer hp, Integer maxHp) {
        return new UpdateTokenRequest(null, null, null, null, null, null, hp, maxHp, null, null, null, null, null);
    }

    private static MoveTokensRequest moves(MapToken token, double x, double y) {
        return new MoveTokensRequest(List.of(new MoveTokensRequest.Move(token.getPublicId(), x, y, token.getVersion())));
    }

    private static AddTokensRequest enemies(String name, int count, Integer maxHp) {
        return new AddTokensRequest(TokenKind.ENEMY, null, null, name, count, 0.5, 0.5, null, maxHp, null, null, null, null);
    }

    private static AddTokensRequest pc(Long characterId) {
        return new AddTokensRequest(TokenKind.PC, characterId, null, null, null, 0.5, 0.5, null, null, null, null, null, null);
    }

    private List<LiveDelivery> forUser(String username) {
        return deliveries.stream().filter(d -> d.usernames().contains(username)).toList();
    }

    private MapToken assignId(MapToken token) {
        if (token.getId() == null) {
            token.setId(ids.incrementAndGet());
            token.setPublicId("p" + token.getId());
        }
        return token;
    }

    private MapToken token(TokenKind kind, int number) {
        MapToken token = new MapToken();
        token.setId(ids.incrementAndGet());
        token.setPublicId("p" + token.getId());
        token.setMap(map);
        token.setKind(kind);
        token.setNumber(number);
        token.setName("Enemy " + number);
        token.setX(0.5);
        token.setY(0.5);
        return token;
    }

    private MapToken pcToken(PlayerCharacter character, int number) {
        MapToken token = token(TokenKind.PC, number);
        token.setName(null);
        token.setCharacter(character);
        return token;
    }

    private PlayerCharacter character(Long id, String name, User owner) {
        PlayerCharacter character = new PlayerCharacter();
        character.setId(id);
        character.setPublicId("p" + character.getId());
        character.setName(name);
        character.setOwner(owner);
        character.setCampaign(campaign);
        return character;
    }

    // --- Deleting a character or NPC ---

    @Test
    void characterDeleted_removesItsTokens_andTellsTheTable() {
        when(liveSessionService.isShownToTable(campaign, 5L)).thenReturn(true);
        MapToken pipToken = pcToken(pipsCharacter, 1);
        when(tokenRepository.findByCharacter(pipsCharacter)).thenReturn(List.of(pipToken));

        service.characterDeleted(pipsCharacter);

        verify(tokenRepository).deleteAll(List.of(pipToken));
        assertTrue(deliveries.stream().allMatch(d -> d.event().type() == LiveEvent.Type.TOKEN_REMOVED));
        assertTrue(deliveries.stream().anyMatch(d -> d.usernames().contains("wren")
                && d.event().removedTokenIds().contains(pipToken.getPublicId())), "players see it go");
    }

    @Test
    void characterChanged_sendsTheTokenAgain_withHpOnlyForTheNewPlayer() {
        when(liveSessionService.isShownToTable(campaign, 5L)).thenReturn(true);
        MapToken token = token(TokenKind.PC, 1);
        token.setCharacter(pipsCharacter);
        token.setMaxHp(10);
        token.setHp(7);
        when(tokenRepository.findByCharacter(pipsCharacter)).thenReturn(List.of(token));
        pipsCharacter.changeOwner(wren);

        service.characterChanged(pipsCharacter);

        assertEquals(3, deliveries.size());
        for (LiveDelivery delivery : deliveries) {
            MapTokenResponse sent = delivery.event().tokens().get(0);
            assertEquals("wren", sent.ownerUsername());
            assertEquals(delivery.usernames().contains("pip") ? null : Integer.valueOf(7), sent.hp());
        }

        deliveries.clear();
        token.setHidden(true);
        service.characterChanged(pipsCharacter);
        assertEquals(List.of(java.util.Set.of("gwen")), deliveries.stream().map(LiveDelivery::usernames).toList());
    }

    @Test
    void characterDeleted_withNoTokens_sendsNothing() {
        when(tokenRepository.findByCharacter(pipsCharacter)).thenReturn(List.of());
        service.characterDeleted(pipsCharacter);
        assertTrue(deliveries.isEmpty());
    }

    private CampaignAccess gmAccess() {
        return new CampaignAccess(campaign, CampaignRole.OWNER);
    }

    private CampaignAccess playerAccess() {
        return new CampaignAccess(campaign, CampaignRole.PLAYER);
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
        user.setDisplayName(username.toUpperCase());
        return user;
    }
}
