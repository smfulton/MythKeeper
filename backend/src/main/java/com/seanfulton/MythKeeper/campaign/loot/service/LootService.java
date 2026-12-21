package com.seanfulton.MythKeeper.campaign.loot.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.loot.dto.*;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootCurrency;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootItem;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootLogEntry;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootMoney;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootTreasure;
import com.seanfulton.MythKeeper.campaign.loot.repository.LootCurrencyRepository;
import com.seanfulton.MythKeeper.campaign.loot.repository.LootItemRepository;
import com.seanfulton.MythKeeper.campaign.loot.repository.LootLogRepository;
import com.seanfulton.MythKeeper.campaign.loot.repository.LootMoneyRepository;
import com.seanfulton.MythKeeper.campaign.loot.repository.LootTreasureRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.CampaignNotFoundException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * The party's loot: a shared stash, what each character carries of it, and treasures the GMs prepare.
 *
 * <ul>
 *   <li>Every member sees the stash and what every character carries.</li>
 *   <li>Players change the stash and what their own characters carry, and may give to any claimed character.</li>
 *   <li>GMs change everything, name the currencies and prepare treasures. For players a treasure doesn't exist:
 *       it reads as not found, and no event, log line or limit tells of it.</li>
 * </ul>
 * Every change first locks the campaign's loot and only then reads it, so changes take turns. They are
 * differences ("3 fewer") and say who had the thing, so one made on an old page is refused instead of
 * undoing another. Lock order: membership or character, then the loot.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LootService {

    static final int MAX_CURRENCIES = 10;

    static final int MAX_CURRENCY_NAME = 30;

    static final int MAX_TREASURES = 50;

    /** Of each: those the players see, and those in treasures. One limit for both would tell players how many are prepared. */
    static final int MAX_ITEMS = 500;

    static final long MAX_QUANTITY = 1_000_000_000L;

    static final long MAX_MONEY = 1_000_000_000_000L;

    private static final int MAX_LOG_TEXT = 1000;

    private final LootItemRepository items;

    private final LootMoneyRepository money;

    private final LootCurrencyRepository currencies;

    private final LootTreasureRepository treasures;

    private final LootLogRepository log;

    private final PlayerCharacterRepository characters;

    private final CampaignMemberRepository members;

    private final LiveSessionService liveSessions;

    private final ApplicationEventPublisher events;

    private final Clock clock;

    public LootResponse get(CampaignAccess access, User user) {
        Campaign campaign = access.campaign();
        boolean gm = access.isOwnerOrDm();
        List<LootItem> allItems = gm
                ? items.findByCampaignOrderByNameAscIdAsc(campaign)
                : items.findByCampaignAndTreasureIsNullOrderByNameAscIdAsc(campaign);
        List<LootMoney> allMoney = gm
                ? money.findByCampaignAndAmountGreaterThanOrderByCurrencyIdAsc(campaign, 0)
                : money.findByCampaignAndTreasureIsNullAndAmountGreaterThanOrderByCurrencyIdAsc(campaign, 0);

        return new LootResponse(
                currencies.findByCampaignOrderByIdAsc(campaign).stream()
                        .map(currency -> new LootResponse.Currency(currency.getPublicId(), currency.getName()))
                        .toList(),
                new LootResponse.Contents(moneyOf(allMoney, Place.STASH), itemsOf(allItems, Place.STASH, gm)),
                characters.findByCampaignOrderByNameAsc(campaign).stream()
                        .map(character -> {
                            Place place = new Place(character, null);
                            boolean mine = isPlayedBy(character, user);
                            return new LootResponse.Carrier(character.getPublicId(), character.getName(),
                                    character.getOwner() == null ? null : name(character.getOwner()),
                                    mine, gm || mine, moneyOf(allMoney, place), itemsOf(allItems, place, gm));
                        })
                        .toList(),
                !gm ? List.of() : treasures.findByCampaignOrderByNameAscIdAsc(campaign).stream()
                        .map(treasure -> {
                            Place place = new Place(null, treasure);
                            return new LootResponse.Treasure(treasure.getPublicId(), treasure.getName(),
                                    moneyOf(allMoney, place), itemsOf(allItems, place, true));
                        })
                        .toList(),
                log.findTop100ByCampaignOrderByIdDesc(campaign).stream()
                        .map(line -> new LootResponse.LogLine(line.getText(), line.getCreatedAt()))
                        .toList());
    }

    // --- Items ---

    @Transactional
    public LootResponse addItem(AddLootItemRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lock(before, user);
        Place place = place(request.holder(), access);
        requireMayChange(place, access, user);

        String gmNotes = access.isOwnerOrDm() ? blankToNull(request.gmNotes()) : null;
        LootItem item = put(access.campaign(), place, oneLine(request.name()), blankToNull(request.notes()), gmNotes, request.quantity());
        return done(access, user, place, name(user) + " added " + several(item, request.quantity()) + " to " + place.label() + ".");
    }

    @Transactional
    public LootResponse editItem(Long id, EditLootItemRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lock(before, user);
        LootItem item = item(id, access);
        Place place = new Place(item.getCharacter(), item.getTreasure());
        requireMayChange(place, access, user);

        String oldName = item.getName();
        String notes = blankToNull(request.notes());
        item.setName(oneLine(request.name()));
        boolean renamed = !oldName.equals(item.getName());
        boolean visibleChange = renamed || !Objects.equals(item.getNotes(), notes);
        item.setNotes(notes);
        if (access.isOwnerOrDm()) {
            item.setGmNotes(blankToNull(request.gmNotes()));
        }
        if (!visibleChange) {
            // At most the GM notes: nothing the players should hear of.
            tellGms(access.campaign());
            return get(access, user);
        }
        return done(access, user, place, renamed
                ? name(user) + " renamed " + oldName + " to " + item.getName() + "."
                : name(user) + " changed the notes of " + item.getName() + ".");
    }

    /** More or fewer of it. None left: it is gone. */
    @Transactional
    public LootResponse changeItem(Long id, ChangeLootItemRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lock(before, user);
        LootItem item = item(id, access);
        Place place = place(request.holder(), access);
        requireMayChange(place, access, user);
        requireStillThere(item, place);

        long change = request.change();
        if (change == 0) {
            throw new BadRequestException("Say how many");
        }
        requireAtMost(item.getQuantity() + change, MAX_QUANTITY);
        takeFrom(item, -change);
        return done(access, user, place, name(user) + (change > 0 ? " added " : " removed ")
                + several(item, Math.abs(change)) + (change > 0 ? " to " : " from ") + place.label() + ".");
    }

    @Transactional
    public LootResponse moveItem(Long id, MoveLootItemRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lock(before, user);
        LootItem item = item(id, access);
        Place from = place(request.from(), access);
        Place to = place(request.to(), access);
        requireMayMove(from, to, access, user);
        requireStillThere(item, from);

        long quantity = request.quantity();
        takeFrom(item, quantity);
        put(access.campaign(), to, item.getName(), item.getNotes(), item.getGmNotes(), quantity);
        return moved(access, user, from, to, several(item, quantity));
    }

    // --- Money ---

    @Transactional
    public LootResponse changeMoney(ChangeLootMoneyRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lock(before, user);
        Place place = place(request.holder(), access);
        LootCurrency currency = currency(request.currencyId(), access);
        requireMayChange(place, access, user);

        long change = request.change();
        if (change == 0) {
            throw new BadRequestException("Say how much");
        }
        pay(currency, place, change);
        return done(access, user, place, name(user) + (change > 0 ? " added " : " removed ")
                + amount(Math.abs(change), currency) + (change > 0 ? " to " : " from ") + place.label() + ".");
    }

    @Transactional
    public LootResponse moveMoney(MoveLootMoneyRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lock(before, user);
        Place from = place(request.from(), access);
        Place to = place(request.to(), access);
        LootCurrency currency = currency(request.currencyId(), access);
        requireMayMove(from, to, access, user);

        pay(currency, from, -request.amount());
        pay(currency, to, request.amount());
        return moved(access, user, from, to, amount(request.amount(), currency));
    }

    /** Everyone gets the same whole number of each currency; what doesn't divide stays in the stash. */
    @Transactional
    public LootResponse split(SplitLootRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lock(before, user);
        List<Place> places = sharers(request, access);
        Set<Long> seen = new HashSet<>();
        List<String> shares = new ArrayList<>();
        List<String> left = new ArrayList<>();
        for (SplitLootRequest.Amount part : request.money()) {
            LootCurrency currency = currency(part.currencyId(), access);
            if (!seen.add(currency.getId())) {
                throw new BadRequestException("Name each currency once");
            }
            long share = part.amount() / places.size();
            long rest = part.amount() % places.size();
            // First all of it, so that what was asked for has to be there.
            pay(currency, Place.STASH, -part.amount());
            pay(currency, Place.STASH, rest);
            if (rest > 0) {
                left.add(amount(rest, currency));
            }
            if (share > 0) {
                places.forEach(place -> pay(currency, place, share));
                shares.add(amount(share, currency));
            }
        }
        if (shares.isEmpty()) {
            throw new BadRequestException("That is too little to give everyone a share");
        }
        String text = name(user) + " split the money: " + String.join(", ", shares) + " each for "
                + places.stream().map(Place::label).collect(Collectors.joining(", ")) + "."
                + (left.isEmpty() ? "" : " Left in the stash: " + String.join(", ", left) + ".");
        liveSessions.announce(access.campaign(), text);
        return done(access, user, Place.STASH, text);
    }

    private List<Place> sharers(SplitLootRequest request, CampaignAccess access) {
        Set<Long> seen = new HashSet<>();
        List<Place> places = new ArrayList<>();
        for (SplitLootRequest.Share share : request.between()) {
            Place place = place(new LootHolder(share.characterId(), null), access);
            requireMayGiveTo(place, access);
            if (!seen.add(place.characterId())) {
                throw new BadRequestException("Each character gets one share");
            }
            places.add(place);
        }
        return places;
    }

    // --- Currencies (GMs) ---

    @Transactional
    public LootResponse addCurrency(LootNameRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lockAsGm(before, user);
        if (currencies.findByCampaignOrderByIdAsc(access.campaign()).size() >= MAX_CURRENCIES) {
            throw new ConflictException("At most " + MAX_CURRENCIES + " currencies");
        }
        LootCurrency currency = new LootCurrency();
        currency.setCampaign(access.campaign());
        currency.setName(freeCurrencyName(request, null, access));
        currencies.save(currency);
        return done(access, user, Place.STASH, null);
    }

    @Transactional
    public LootResponse renameCurrency(Long id, LootNameRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lockAsGm(before, user);
        currency(id, access).setName(freeCurrencyName(request, id, access));
        return done(access, user, Place.STASH, null);
    }

    /** Only one that nobody has any of, so that no money disappears with it. */
    @Transactional
    public LootResponse deleteCurrency(Long id, CampaignAccess before, User user) {
        CampaignAccess access = lockAsGm(before, user);
        LootCurrency currency = currency(id, access);
        if (money.existsByCurrencyAndAmountGreaterThan(currency, 0)) {
            throw new ConflictException("There still is some " + currency.getName() + ": in the stash, with a character or in a treasure");
        }
        currencies.remove(id);
        return done(access, user, Place.STASH, null);
    }

    // --- Treasures (GMs) ---

    @Transactional
    public LootResponse addTreasure(LootNameRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lockAsGm(before, user);
        if (treasures.countByCampaign(access.campaign()) >= MAX_TREASURES) {
            throw new ConflictException("At most " + MAX_TREASURES + " prepared treasures; give one out or delete one first");
        }
        LootTreasure treasure = new LootTreasure();
        treasure.setCampaign(access.campaign());
        treasure.setName(oneLine(request.name()));
        return done(access, user, new Place(null, treasures.save(treasure)), null);
    }

    @Transactional
    public LootResponse renameTreasure(Long id, LootNameRequest request, CampaignAccess before, User user) {
        CampaignAccess access = lockAsGm(before, user);
        LootTreasure treasure = treasure(id, access);
        treasure.setName(oneLine(request.name()));
        return done(access, user, new Place(null, treasure), null);
    }

    /** With everything in it. */
    @Transactional
    public LootResponse deleteTreasure(Long id, CampaignAccess before, User user) {
        CampaignAccess access = lockAsGm(before, user);
        LootTreasure treasure = treasure(id, access);
        treasures.remove(id);
        return done(access, user, new Place(null, treasure), null);
    }

    /** Everything in it goes to the stash, and the treasure is done. */
    @Transactional
    public LootResponse giveOut(Long id, CampaignAccess before, User user) {
        CampaignAccess access = lockAsGm(before, user);
        LootTreasure treasure = treasure(id, access);
        List<String> found = toStash(
                money.findByTreasureOrderByCurrencyIdAsc(treasure), items.findByTreasureOrderByNameAscIdAsc(treasure), true);
        if (found.isEmpty()) {
            throw new ConflictException("There is nothing in it yet");
        }
        treasures.remove(id);
        String text = "The party found " + String.join(", ", found) + ".";
        liveSessions.announce(access.campaign(), text);
        return done(access, user, Place.STASH, text);
    }

    // --- Characters ---

    /** Before a character is deleted: what they carry goes back to the stash. The caller has locked the character. */
    @Transactional
    public void returnToStash(PlayerCharacter character) {
        Campaign campaign = character.getCampaign();
        lockLoot(campaign);
        List<String> back = toStash(
                money.findByCharacterOrderByCurrencyIdAsc(character), items.findByCharacterOrderByNameAscIdAsc(character), false);
        if (!back.isEmpty()) {
            write(campaign, character.getName() + " is gone. Back in the stash: " + String.join(", ", back) + ".");
            tellTable(campaign);
        }
    }

    /** Moves all of it to the stash and says what it was. Without limits when there is no way to refuse. */
    private List<String> toStash(List<LootMoney> purses, List<LootItem> contents, boolean limited) {
        List<String> what = new ArrayList<>();
        for (LootMoney purse : purses) {
            if (purse.getAmount() > 0) {
                what.add(amount(purse.getAmount(), purse.getCurrency()));
                LootMoney stash = purse(purse.getCurrency(), Place.STASH);
                stash.setAmount(stash.getAmount() + purse.getAmount());
                if (limited) {
                    requireAtMost(stash.getAmount(), MAX_MONEY);
                }
                money.save(stash);
            }
            money.delete(purse);
        }
        for (LootItem item : contents) {
            what.add(several(item, item.getQuantity()));
            LootItem same = same(item.getCampaign(), Place.STASH, item.getName(), item.getNotes(), item.getGmNotes(), item.getQuantity());
            if (same != null) {
                same.setQuantity(same.getQuantity() + item.getQuantity());
                items.delete(item);
            } else {
                if (limited) {
                    requireRoom(item.getCampaign(), Place.STASH);
                }
                item.setCharacter(null);
                item.setTreasure(null);
            }
        }
        items.flush();
        return what;
    }

    // --- Taking and putting ---

    /** A negative quantity adds. None left: deleted at once, as the database refuses a quantity of 0. */
    private void takeFrom(LootItem item, long quantity) {
        if (item.getQuantity() < quantity) {
            throw new ConflictException("There are only " + number(item.getQuantity()) + " left");
        }
        if (item.getQuantity() == quantity) {
            items.delete(item);
        } else {
            item.setQuantity(item.getQuantity() - quantity);
        }
        items.flush();
    }

    /** More of the same thing joins what is there; otherwise it is a new one. */
    private LootItem put(Campaign campaign, Place place, String name, String notes, String gmNotes, long quantity) {
        LootItem item = same(campaign, place, name, notes, gmNotes, quantity);
        if (item == null) {
            requireRoom(campaign, place);
            item = new LootItem();
            item.setCampaign(campaign);
            item.setCharacter(place.character());
            item.setTreasure(place.treasure());
            item.setName(name);
            item.setNotes(notes);
            item.setGmNotes(gmNotes);
        }
        item.setQuantity(item.getQuantity() + quantity);
        return items.save(item);
    }

    private LootItem same(Campaign campaign, Place place, String name, String notes, String gmNotes, long quantity) {
        return items.findSame(campaign, name, notes, gmNotes, place.characterId(), place.treasureId()).stream()
                .filter(item -> item.getQuantity() + quantity <= MAX_QUANTITY)
                .findFirst()
                .orElse(null);
    }

    private void pay(LootCurrency currency, Place place, long change) {
        LootMoney purse = purse(currency, place);
        long sum = purse.getAmount() + change;
        if (sum < 0) {
            throw new ConflictException("There is only " + amount(purse.getAmount(), currency) + " left");
        }
        requireAtMost(sum, MAX_MONEY);
        purse.setAmount(sum);
        money.save(purse);
    }

    private LootMoney purse(LootCurrency currency, Place place) {
        return money.findPurse(currency, place.characterId(), place.treasureId()).orElseGet(() -> {
            LootMoney purse = new LootMoney();
            purse.setCampaign(currency.getCampaign());
            purse.setCurrency(currency);
            purse.setCharacter(place.character());
            purse.setTreasure(place.treasure());
            return purse;
        });
    }

    // --- Who may do what ---

    /** Add to it, take from it, change what is in it. */
    private static void requireMayChange(Place place, CampaignAccess access, User user) {
        if (!access.isOwnerOrDm() && place.character() != null && !isPlayedBy(place.character(), user)) {
            throw new ForbiddenException("Only a GM or the player of " + place.label() + " can change what they carry");
        }
    }

    private static void requireMayGiveTo(Place place, CampaignAccess access) {
        if (!access.isOwnerOrDm() && place.character() != null && place.character().getOwner() == null) {
            throw new ForbiddenException("Nobody plays " + place.label() + " now; only a GM can give them something");
        }
    }

    private static void requireMayMove(Place from, Place to, CampaignAccess access, User user) {
        if (from.isSame(to)) {
            throw new BadRequestException("It is already there");
        }
        requireMayChange(from, access, user);
        requireMayGiveTo(to, access);
    }

    private static void requireStillThere(LootItem item, Place place) {
        if (!place.holds(item.getCharacter(), item.getTreasure())) {
            throw new ConflictException("It isn't there any more: someone else was first");
        }
    }

    private void requireRoom(Campaign campaign, Place place) {
        long count = place.isSecret()
                ? items.countByCampaignAndTreasureIsNotNull(campaign)
                : items.countByCampaignAndTreasureIsNull(campaign);
        if (count >= MAX_ITEMS) {
            throw new ConflictException("At most " + MAX_ITEMS + " different items; remove some first");
        }
    }

    private static void requireAtMost(long sum, long max) {
        if (sum > max) {
            throw new ConflictException("That is too much: at most " + number(max) + " in one place");
        }
    }

    // --- Finding ---

    /** Where loot is. Neither: the stash. */
    private record Place(PlayerCharacter character, LootTreasure treasure) {

        private static final Place STASH = new Place(null, null);

        private boolean isSecret() {
            return treasure != null;
        }

        private Long characterId() {
            return character == null ? null : character.getId();
        }

        private Long treasureId() {
            return treasure == null ? null : treasure.getId();
        }

        private boolean isSame(Place other) {
            return Objects.equals(characterId(), other.characterId()) && Objects.equals(treasureId(), other.treasureId());
        }

        private boolean holds(PlayerCharacter itsCharacter, LootTreasure itsTreasure) {
            return isSame(new Place(itsCharacter, itsTreasure));
        }

        /** For the log, so never a treasure's name. */
        private String label() {
            return character == null ? "the stash" : character.getName();
        }
    }

    private Place place(LootHolder holder, CampaignAccess access) {
        if (holder.characterId() != null && holder.treasureId() != null) {
            throw new BadRequestException("Choose one place");
        }
        if (holder.treasureId() != null) {
            return new Place(null, treasure(holder.treasureId(), access));
        }
        if (holder.characterId() != null) {
            return new Place(characters.findByIdAndCampaign(holder.characterId(), access.campaign())
                    .orElseThrow(() -> new NotFoundException("Character not found")), null);
        }
        return Place.STASH;
    }

    /** For a player it is never there, whether it exists or not. */
    private LootTreasure treasure(Long id, CampaignAccess access) {
        return treasures.findByIdAndCampaign(id, access.campaign())
                .filter(treasure -> access.isOwnerOrDm())
                .orElseThrow(() -> new NotFoundException("Treasure not found"));
    }

    /** The same answer for a player whether it never was, is gone, or is in a treasure. */
    private LootItem item(Long id, CampaignAccess access) {
        return items.findByIdAndCampaign(id, access.campaign())
                .filter(item -> item.getTreasure() == null || access.isOwnerOrDm())
                .orElseThrow(() -> new NotFoundException("That item isn't there any more"));
    }

    private LootCurrency currency(Long id, CampaignAccess access) {
        return currencies.findByIdAndCampaign(id, access.campaign())
                .orElseThrow(() -> new NotFoundException("Currency not found"));
    }

    private String freeCurrencyName(LootNameRequest request, Long self, CampaignAccess access) {
        String name = oneLine(request.name());
        if (name.length() > MAX_CURRENCY_NAME) {
            throw new BadRequestException("Name must be " + MAX_CURRENCY_NAME + " characters or fewer");
        }
        if (currencies.findByCampaignOrderByIdAsc(access.campaign()).stream()
                .anyMatch(other -> !other.getId().equals(self) && other.getName().equalsIgnoreCase(name))) {
            throw new ConflictException("There already is a currency called " + name);
        }
        return name;
    }

    // --- Locks ---

    /** Waits for other changes, and for a removal of this member in progress. The role is the one they have now. */
    private CampaignAccess lock(CampaignAccess access, User user) {
        CampaignMember member = members.lockByCampaignAndUser(access.campaign(), user)
                .orElseThrow(CampaignNotFoundException::new);
        lockLoot(access.campaign());
        return new CampaignAccess(access.campaign(), member.getRole());
    }

    private CampaignAccess lockAsGm(CampaignAccess before, User user) {
        CampaignAccess access = lock(before, user);
        access.requireOwnerOrDm();
        return access;
    }

    private void lockLoot(Campaign campaign) {
        items.ensureLockRow(campaign.getId());
        items.lockLoot(campaign.getId());
    }

    // --- Telling ---

    private LootResponse moved(CampaignAccess access, User user, Place from, Place to, String what) {
        if (from.isSecret() && to.isSecret()) {
            return done(access, user, from, null);
        }
        // Taking something back into a treasure reads like any removal.
        String text = from.isSecret() ? " gave " + what + " to " + to.label()
                : to.isSecret() ? " removed " + what + " from " + from.label()
                : " moved " + what + " from " + from.label() + " to " + to.label();
        return done(access, user, Place.STASH, name(user) + text + ".");
    }

    /** {@code place}: where it happened. In a treasure, only the GMs hear of it and nothing is logged. */
    private LootResponse done(CampaignAccess access, User user, Place place, String text) {
        if (place.isSecret()) {
            tellGms(access.campaign());
        } else {
            if (text != null) {
                write(access.campaign(), text);
            }
            tellTable(access.campaign());
        }
        items.flush();
        return get(access, user);
    }

    private void write(Campaign campaign, String text) {
        LootLogEntry line = new LootLogEntry();
        line.setCampaign(campaign);
        line.setText(text.length() <= MAX_LOG_TEXT ? text : text.substring(0, MAX_LOG_TEXT - 1) + "…");
        line.setCreatedAt(clock.instant());
        log.save(line);
        log.prune(campaign.getId());
    }

    private void tellTable(Campaign campaign) {
        events.publishEvent(LiveDelivery.toTable(event(campaign)));
    }

    private void tellGms(Campaign campaign) {
        events.publishEvent(LiveDelivery.toUsers(event(campaign), members.findByCampaignOrderByJoinedAtAsc(campaign).stream()
                .filter(member -> Visibility.isGameMaster(member.getRole()))
                .map(member -> member.getUser().getUsername())
                .collect(Collectors.toSet())));
    }

    /** Carries nothing: the page loads the loot again. */
    private static LiveEvent event(Campaign campaign) {
        return new LiveEvent(LiveEvent.Type.LOOT_CHANGED, campaign.getPublicId(), null, null);
    }

    // --- Helpers ---

    private static List<LootResponse.Money> moneyOf(List<LootMoney> all, Place place) {
        return all.stream()
                .filter(purse -> place.holds(purse.getCharacter(), purse.getTreasure()))
                .map(purse -> new LootResponse.Money(purse.getCurrency().getPublicId(), purse.getAmount()))
                .toList();
    }

    private static List<LootResponse.Item> itemsOf(List<LootItem> all, Place place, boolean gm) {
        return all.stream()
                .filter(item -> place.holds(item.getCharacter(), item.getTreasure()))
                .map(item -> new LootResponse.Item(item.getPublicId(), item.getName(), item.getQuantity(), item.getNotes(),
                        gm ? item.getGmNotes() : null))
                .toList();
    }

    private static boolean isPlayedBy(PlayerCharacter character, User user) {
        return character.getOwner() != null && Objects.equals(character.getOwner().getId(), user.getId());
    }

    private static String name(User user) {
        return user.getDisplayName() != null ? user.getDisplayName() : user.getUsername();
    }

    private static String several(LootItem item, long quantity) {
        return quantity == 1 ? item.getName() : number(quantity) + " × " + item.getName();
    }

    private static String amount(long amount, LootCurrency currency) {
        return number(amount) + " " + currency.getName();
    }

    private static String number(long number) {
        return String.format(Locale.ENGLISH, "%,d", number);
    }

    private static String oneLine(String text) {
        return text.strip().replaceAll("\\s+", " ");
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
