package com.seanfulton.MythKeeper.campaign.sample;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.backup.CampaignBackup;
import com.seanfulton.MythKeeper.campaign.backup.CampaignBackupService;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.handout.dto.ShowHandoutRequest;
import com.seanfulton.MythKeeper.campaign.handout.entity.Handout;
import com.seanfulton.MythKeeper.campaign.handout.service.HandoutService;
import com.seanfulton.MythKeeper.campaign.journal.dto.JournalEntryRequest;
import com.seanfulton.MythKeeper.campaign.journal.service.JournalService;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.repository.LocationRepository;
import com.seanfulton.MythKeeper.campaign.loot.dto.AddLootItemRequest;
import com.seanfulton.MythKeeper.campaign.loot.dto.ChangeLootMoneyRequest;
import com.seanfulton.MythKeeper.campaign.loot.dto.LootHolder;
import com.seanfulton.MythKeeper.campaign.loot.dto.LootNameRequest;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootCurrency;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootTreasure;
import com.seanfulton.MythKeeper.campaign.loot.service.LootService;
import com.seanfulton.MythKeeper.campaign.map.dto.MapGrid;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.entity.GridDiagonals;
import com.seanfulton.MythKeeper.campaign.map.fog.MapFogService;
import com.seanfulton.MythKeeper.campaign.map.fog.PaintFogRequest;
import com.seanfulton.MythKeeper.campaign.map.fog.SetFogRequest;
import com.seanfulton.MythKeeper.campaign.map.service.CampaignMapService;
import com.seanfulton.MythKeeper.campaign.map.token.dto.AddTokensRequest;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;
import com.seanfulton.MythKeeper.campaign.map.token.service.MapTokenService;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.sample.SampleFile.Board;
import com.seanfulton.MythKeeper.campaign.sample.SampleFile.Hoard;
import com.seanfulton.MythKeeper.campaign.sample.SampleFile.Item;
import com.seanfulton.MythKeeper.campaign.sample.SampleFile.Paper;
import com.seanfulton.MythKeeper.campaign.sample.SampleFile.Piece;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/**
 * "The Drowned Bell": a whole campaign to look around in, made for whoever asks. It is imported like a campaign
 * file, and the rest goes through the same services a GM's own clicks do.
 */
@Service
@RequiredArgsConstructor
public class SampleCampaignService {

    private static final String FOLDER = "sample/";

    private static final int COLUMNS = 20;

    private static final int ROWS = 14;

    private final CampaignBackupService backups;
    private final CampaignService campaignService;
    private final CampaignMemberRepository members;
    private final LocationRepository locations;
    private final NpcRepository npcs;
    private final PlayerCharacterRepository characters;
    private final GameSessionRepository sessions;
    private final CampaignMapService maps;
    private final MapFogService fog;
    private final MapTokenService tokens;
    private final HandoutService handouts;
    private final LootService loot;
    private final JournalService journals;
    private final JsonMapper mapper;
    private final EntityManager em;
    private final Clock clock;

    /** The one this user has already, or a new one. */
    @Transactional
    public CampaignResponse open(User user) {
        Optional<Campaign> existing = members.findMembershipsForUser(user).stream()
                .map(CampaignMember::getCampaign)
                .filter(campaign -> campaign.isSample() && campaign.getOwner().getId().equals(user.getId()))
                .findFirst();
        return existing.map(campaign -> campaignService.toResponse(campaign, CampaignRole.OWNER)).orElseGet(() -> create(user));
    }

    private CampaignResponse create(User user) {
        SampleFile file = mapper.readValue(bytes("campaign.json"), SampleFile.class);
        Campaign campaign = byPublicId(Campaign.class, backups.importBackup(dated(file), user).getId());
        campaign.setSample(true);
        CampaignAccess access = new CampaignAccess(campaign, CampaignRole.OWNER);

        Map<String, Long> places = ids(locations.findByCampaignOrderByNameAsc(campaign), Location::getName, Location::getId);
        Map<String, Long> people = ids(npcs.findByCampaignOrderByNameAsc(campaign), Npc::getName, Npc::getId);
        Map<String, Long> heroes = ids(characters.findByCampaignOrderByNameAsc(campaign), PlayerCharacter::getName, PlayerCharacter::getId);
        for (Board board : file.maps()) {
            addMap(board, places, people, heroes, access, user);
        }
        for (Paper paper : file.handouts()) {
            String id = handouts.create(paper.title(), paper.body(), paper.file() == null ? null : bytes(paper.file()), access).id();
            if (paper.shown()) {
                handouts.show(byPublicId(Handout.class, id).getId(), new ShowHandoutRequest(true, null), access);
            }
        }
        addLoot(file.loot(), heroes, access, user);
        Map<Integer, Long> logs = ids(sessions.findByCampaignOrderBySessionNumberDesc(campaign), GameSession::getSessionNumber, GameSession::getId);
        file.journal().forEach(entry -> journals.create(
                new JournalEntryRequest(entry.title(), entry.body(), entry.shared(), known(logs, entry.session())), access, user));
        em.flush();
        return campaignService.toResponse(campaign, CampaignRole.OWNER);
    }

    /** The file with its sessions played in the last weeks, whenever it is opened. */
    private CampaignBackup dated(SampleFile file) {
        CampaignBackup backup = file.backup();
        LocalDate today = LocalDate.now(clock);
        List<CampaignBackup.Session> played = backup.sessions().stream()
                .map(session -> {
                    Integer days = file.daysAgo().get(session.number());
                    return new CampaignBackup.Session(session.number(), session.title(), days == null ? null : today.minusDays(days),
                            session.summary(), session.gmNotes(), session.visibility());
                })
                .toList();
        return new CampaignBackup(backup.format(), backup.version(), backup.exportedAt(), backup.campaign(), backup.locations(),
                backup.npcs(), backup.quests(), played, backup.characters(), backup.safety(), backup.currencies(), backup.sessionZero());
    }

    private void addMap(Board board, Map<String, Long> places, Map<String, Long> people, Map<String, Long> heroes,
                        CampaignAccess access, User user) {
        CampaignMap map = byPublicId(CampaignMap.class,
                maps.upload(bytes(board.file()), board.file(), board.name(), known(places, board.location()), access, user).id());
        double cell = (double) map.getWidth() / COLUMNS;
        maps.setGrid(map.getId(), new MapGrid(cell, 0.0, 0.0, true, true, 5.0, "ft", GridDiagonals.EQUAL), access);
        for (Piece piece : board.tokens()) {
            tokens.add(map.getId(), new AddTokensRequest(piece.kind(),
                    piece.kind() == TokenKind.PC ? known(heroes, piece.name()) : null,
                    piece.kind() == TokenKind.NPC ? known(people, piece.name()) : null,
                    piece.name(), piece.count(), piece.x() / COLUMNS, piece.y() / ROWS, null, piece.maxHp(), piece.hidden(),
                    piece.creatureSize(), piece.hpDice(), piece.playerName()), access, user);
        }
        if (board.revealed() != null) {
            fog.set(map.getId(), new SetFogRequest(true), access);
            for (List<Double> area : board.revealed()) {
                fog.paint(map.getId(), new PaintFogRequest(true, PaintFogRequest.Shape.RECTANGLE,
                        List.of(point(area.get(0), area.get(1)), point(area.get(2), area.get(3))), null), access);
            }
        }
    }

    private void addLoot(SampleFile.Loot file, Map<String, Long> heroes, CampaignAccess access, User user) {
        Map<String, Long> currencies = loot.get(access, user).currencies().stream()
                .collect(Collectors.toMap(currency -> currency.name(), currency -> byPublicId(LootCurrency.class, currency.id()).getId()));
        fill(LootHolder.STASH, file.stash(), currencies, access, user);
        file.characters().forEach((name, items) -> addItems(new LootHolder(known(heroes, name), null), items, access, user));
        for (Hoard hoard : file.treasures()) {
            String id = loot.addTreasure(new LootNameRequest(hoard.name()), access, user).treasures().stream()
                    .filter(treasure -> treasure.name().equals(hoard.name())).findFirst().orElseThrow().id();
            fill(new LootHolder(null, byPublicId(LootTreasure.class, id).getId()), hoard, currencies, access, user);
        }
    }

    private void fill(LootHolder holder, Hoard hoard, Map<String, Long> currencies, CampaignAccess access, User user) {
        hoard.money().forEach((currency, amount) ->
                loot.changeMoney(new ChangeLootMoneyRequest(holder, known(currencies, currency), amount), access, user));
        addItems(holder, hoard.items(), access, user);
    }

    private void addItems(LootHolder holder, List<Item> items, CampaignAccess access, User user) {
        items.forEach(item -> loot.addItem(
                new AddLootItemRequest(holder, item.name(), item.quantity(), item.notes(), item.gmNotes()), access, user));
    }

    // --- Helpers ---

    private <T extends PublicEntity> T byPublicId(Class<T> type, String publicId) {
        return em.createQuery("select e from " + type.getSimpleName() + " e where e.publicId = :id", type)
                .setParameter("id", publicId).getSingleResult();
    }

    private static <T, K> Map<K, Long> ids(List<T> all, Function<T, K> name, Function<T, Long> id) {
        return all.stream().collect(Collectors.toMap(name, id));
    }

    /** A name the file gets wrong is a mistake of ours, not of whoever asked. */
    private static <K> Long known(Map<K, Long> ids, K name) {
        Long id = ids.get(name);
        if (id == null) {
            throw new IllegalStateException("The sample campaign has no " + name);
        }
        return id;
    }

    private static com.seanfulton.MythKeeper.campaign.map.fog.FogPoint point(double x, double y) {
        return new com.seanfulton.MythKeeper.campaign.map.fog.FogPoint(x / COLUMNS, y / ROWS);
    }

    private static byte[] bytes(String name) {
        try {
            return new ClassPathResource(FOLDER + name).getContentAsByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
