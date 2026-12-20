package com.seanfulton.MythKeeper.campaign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import com.seanfulton.MythKeeper.campaign.map.token.service.MapTokenService;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.seanfulton.MythKeeper.campaign.character.dto.CharacterSettings;
import com.seanfulton.MythKeeper.campaign.character.dto.ClaimStatus;
import com.seanfulton.MythKeeper.campaign.character.dto.CreatePlayerCharacterRequest;
import com.seanfulton.MythKeeper.campaign.character.dto.PlayerCharacterResponse;
import com.seanfulton.MythKeeper.campaign.character.dto.UpdatePlayerCharacterRequest;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.image.TokenImageService;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.loot.service.LootService;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.CampaignNotFoundException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

@ExtendWith(MockitoExtension.class)
class PlayerCharacterServiceTest {

    @Mock
    private LootService loot;

    @Mock
    private PlayerCharacterRepository repository;

    @Mock
    private CampaignMemberRepository memberRepository;

    @Mock
    private MapTokenService tokenService;

    @Mock
    private TokenImageService images;

    @Mock
    private LiveSessionService liveSessionService;

    @Mock
    private CampaignRepository campaignRepository;

    @Mock
    private ApplicationEventPublisher events;

    @Mock
    private SheetTemplateService sheetTemplates;

    @InjectMocks
    private PlayerCharacterService service;

    private Campaign campaign;
    private User alice;
    private User bob;
    private User gm;

    @BeforeEach
    void setUp() {
        campaign = new Campaign();
        campaign.setId(10L);
        campaign.setPublicId("p" + campaign.getId());

        alice = user(1L, "alice");
        bob = user(2L, "bob");
        gm = user(3L, "gm");
    }

    // --- My characters ---

    @Test
    void forUser_noMemberships_returnsEmpty_withoutQueryingCharacters() {
        when(memberRepository.findMembershipsForUser(alice)).thenReturn(List.of());

        assertTrue(service.getCharactersForUser(alice).isEmpty());
        verify(repository, never()).findByOwnerAndCampaignInOrderByNameAsc(any(), any());
    }

    @Test
    void forUser_onlyQueriesCampaignsStillJoined_andIncludesCampaignName() {
        campaign.setName("Lost Mines");
        Campaign other = new Campaign();
        other.setId(11L);
        other.setPublicId("p" + other.getId());
        other.setName("Curse of Strahd");
        when(memberRepository.findMembershipsForUser(alice)).thenReturn(List.of(
                TestData.member(campaign, alice, CampaignRole.PLAYER),
                TestData.member(other, alice, CampaignRole.OWNER)));

        PlayerCharacter thorin = character(5L, alice);
        when(repository.findByOwnerAndCampaignInOrderByNameAsc(alice, List.of(campaign, other)))
                .thenReturn(List.of(thorin));

        List<PlayerCharacterResponse> result = service.getCharactersForUser(alice);

        assertEquals(1, result.size());
        assertEquals("Lost Mines", result.get(0).getCampaignName());
        assertTrue(result.get(0).isEditable());
    }

    @Test
    void create_defaultsLevelAndBlanksToNull() {
        CreatePlayerCharacterRequest request = new CreatePlayerCharacterRequest();
        request.setName("  Thorin  ");
        request.setRace("  ");

        isMember(alice);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PlayerCharacterResponse response =
                service.createCharacter(request, campaign, alice, CampaignRole.PLAYER);

        assertEquals("Thorin", response.getName());
        assertEquals(1, response.getLevel());
        assertNull(response.getRace());
        assertEquals("alice", response.getOwnerUsername());
        assertTrue(response.isEditable());
    }

    @Test
    void update_byOwner_isAllowed() {
        PlayerCharacter character = character(5L, alice);
        when(repository.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(character));
        when(repository.saveAndFlush(character)).thenReturn(character);

        PlayerCharacterResponse response =
                service.updateCharacter(5L, update("Gimli", 4), campaign, alice, CampaignRole.PLAYER);

        assertEquals("Gimli", response.getName());
        assertEquals(4, response.getLevel());
    }

    @Test
    void size_startsMedium_andItsPlayerCanChangeIt() {
        PlayerCharacter character = character(5L, alice);
        when(repository.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(character));
        when(repository.saveAndFlush(character)).thenReturn(character);

        UpdatePlayerCharacterRequest request = update("Thorin", 3);
        assertEquals(CreatureSize.MEDIUM,
                service.updateCharacter(5L, request, campaign, alice, CampaignRole.PLAYER).getCreatureSize());

        request.setCreatureSize(CreatureSize.SMALL);
        assertEquals(CreatureSize.SMALL,
                service.updateCharacter(5L, request, campaign, alice, CampaignRole.PLAYER).getCreatureSize());
        verify(tokenService, times(2)).characterChanged(character);
        assertThrows(ForbiddenException.class, () ->
                service.updateCharacter(5L, request, campaign, bob, CampaignRole.PLAYER));
    }

    @Test
    void update_byOtherPlayer_isForbidden() {
        PlayerCharacter character = character(5L, alice);
        when(repository.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(character));

        assertThrows(ForbiddenException.class, () ->
                service.updateCharacter(5L, update("Hacked", 2), campaign, bob, CampaignRole.PLAYER));

        assertEquals("Thorin", character.getName());
    }

    @Test
    void update_byDm_isAllowed() {
        PlayerCharacter character = character(5L, alice);
        when(repository.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(character));
        when(repository.saveAndFlush(character)).thenReturn(character);

        service.updateCharacter(5L, update("Renamed by DM", 3), campaign, bob, CampaignRole.DM);

        assertEquals("Renamed by DM", character.getName());
    }

    @Test
    void delete_byOtherPlayer_isForbidden() {
        PlayerCharacter character = character(5L, alice);
        when(repository.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(character));

        assertThrows(ForbiddenException.class, () ->
                service.deleteCharacter(5L, campaign, bob, CampaignRole.PLAYER));

        verify(repository, never()).delete(any());
    }

    @Test
    void delete_byCampaignOwner_isAllowed() {
        PlayerCharacter character = character(5L, alice);
        when(repository.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(character));

        service.deleteCharacter(5L, campaign, bob, CampaignRole.OWNER);

        verify(tokenService).characterDeleted(character);
        verify(repository).delete(character);
    }

    @Test
    void characterFromAnotherCampaign_isNotFound() {
        when(repository.findByIdAndCampaign(99L, campaign)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () ->
                service.getCharacter(99L, campaign, alice, CampaignRole.OWNER));
    }

    @Test
    void list_marksEditableOnlyForOwnCharacters() {
        when(repository.findByCampaignOrderByNameAsc(campaign))
                .thenReturn(java.util.List.of(character(5L, alice), character(6L, bob)));

        var list = service.getCharacters(campaign, bob, CampaignRole.PLAYER);

        assertFalse(list.get(0).isEditable());
        assertTrue(list.get(1).isEditable());
    }

    // --- Creating ---

    @Test
    void gm_createsUnclaimed_orForAMember() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PlayerCharacterResponse free = service.createCharacter(create(null), campaign, gm, CampaignRole.DM);
        assertEquals(ClaimStatus.UNCLAIMED, free.getClaimStatus());
        assertNull(free.getOwnerUsername());
        assertFalse(free.isClaimable()); // GMs assign

        isMember(alice);
        PlayerCharacterResponse hers = service.createCharacter(create("alice"), campaign, gm, CampaignRole.DM);
        assertEquals("alice", hers.getOwnerUsername());

        assertThrows(BadRequestException.class, () ->
                service.createCharacter(create("stranger"), campaign, gm, CampaignRole.DM));
    }

    @Test
    void player_cannotCreate_forOthers_orWhenOff_orPastTheLimit() {
        assertThrows(ForbiddenException.class, () ->
                service.createCharacter(create("bob"), campaign, alice, CampaignRole.PLAYER));

        isMember(alice);
        when(repository.countTakenBy(campaign, alice)).thenReturn(1L);
        assertThrows(ConflictException.class, () ->
                service.createCharacter(create(null), campaign, alice, CampaignRole.PLAYER));

        campaign.setPlayersCreateCharacters(false);
        assertThrows(ForbiddenException.class, () ->
                service.createCharacter(create(null), campaign, alice, CampaignRole.PLAYER));
        verify(repository, never()).save(any());
    }

    // --- Claiming ---

    @Test
    void claim_makesItTheirs_andTellsTheTable() {
        PlayerCharacter character = stored(null);
        isMember(alice);

        PlayerCharacterResponse response = service.claim(5L, campaign, alice, CampaignRole.PLAYER);

        assertEquals(ClaimStatus.CLAIMED, response.getClaimStatus());
        assertEquals("alice", response.getOwnerUsername());
        assertTrue(response.isEditable());
        assertTrue(response.isCanRelease());
        assertFalse(response.isCanDelete()); // the GM made it
        assertNotNull(character.getClaimedAt());
        verify(tokenService).characterChanged(character);
        verify(liveSessionService).announce(campaign, "ALICE claimed Thorin.");
        verify(events).publishEvent(any(LiveDelivery.class));
    }

    @Test
    void claim_isRefused_whenTakenReservedRequestedFullOrLocked() {
        PlayerCharacter character = stored(bob);
        isMember(alice);

        assertEquals("Thorin was already claimed by BOB", claimConflict());

        character.changeOwner(null);
        character.setReservedFor(bob);
        assertEquals("Thorin is reserved for another player", claimConflict());

        character.setReservedFor(null);
        character.setClaimRequestedBy(bob);
        assertEquals("BOB already asked for Thorin", claimConflict());

        character.setClaimRequestedBy(null);
        when(repository.countTakenBy(campaign, alice)).thenReturn(1L);
        claimConflict();

        campaign.setClaimsLocked(true);
        assertEquals("The GM has locked claims for now", claimConflict());

        assertNull(character.getOwner());
        verify(tokenService, never()).characterChanged(any());
    }

    @Test
    void claim_byGm_isForbidden_andNonMembersGet404() {
        assertThrows(ForbiddenException.class, () -> service.claim(5L, campaign, gm, CampaignRole.DM));
        // Removed from the campaign while the request was on its way.
        when(memberRepository.lockByCampaignAndUser(campaign, bob)).thenReturn(Optional.empty());
        assertThrows(CampaignNotFoundException.class, () -> service.claim(5L, campaign, bob, CampaignRole.PLAYER));
    }

    @Test
    void withApproval_claimWaits_untilTheGmAnswers() {
        campaign.setClaimsNeedApproval(true);
        PlayerCharacter character = stored(null);
        isMember(alice);

        PlayerCharacterResponse pending = service.claim(5L, campaign, alice, CampaignRole.PLAYER);
        assertEquals(ClaimStatus.PENDING, pending.getClaimStatus());
        assertFalse(pending.isEditable());
        assertTrue(pending.isCanRelease()); // she can withdraw it
        assertNull(character.getOwner());

        assertThrows(ForbiddenException.class, () ->
                service.answerClaim(5L, true, campaign, alice, CampaignRole.PLAYER));

        service.answerClaim(5L, false, campaign, gm, CampaignRole.OWNER);
        assertNull(character.getClaimRequestedBy());
        assertThrows(ConflictException.class, () ->
                service.answerClaim(5L, true, campaign, gm, CampaignRole.OWNER));

        character.setClaimRequestedBy(alice);
        service.answerClaim(5L, true, campaign, gm, CampaignRole.OWNER);
        assertEquals(alice, character.getOwner());
        assertNull(character.getClaimRequestedBy());
    }

    @Test
    void withApproval_aReservedCharacterIsClaimedAtOnce() {
        campaign.setClaimsNeedApproval(true);
        PlayerCharacter character = stored(null);
        character.setReservedFor(alice);
        isMember(alice);

        service.claim(5L, campaign, alice, CampaignRole.PLAYER);

        assertEquals(alice, character.getOwner());
        assertNull(character.getReservedFor());
    }

    @Test
    void withdrawingAPendingClaim_worksEvenWhenLocked() {
        PlayerCharacter character = stored(null);
        character.setClaimRequestedBy(alice);
        campaign.setClaimsLocked(true);

        assertThrows(ForbiddenException.class, () -> service.release(5L, campaign, bob, CampaignRole.PLAYER));
        service.release(5L, campaign, alice, CampaignRole.PLAYER);

        assertNull(character.getClaimRequestedBy());
        verify(liveSessionService, never()).announce(any(), any());
    }

    // --- Releasing, assigning, reserving ---

    @Test
    void release_byClaimerOrGm_only_andPlayersNotWhenLocked() {
        PlayerCharacter character = stored(alice);

        assertThrows(ForbiddenException.class, () -> service.release(5L, campaign, bob, CampaignRole.PLAYER));
        campaign.setClaimsLocked(true);
        assertThrows(ConflictException.class, () -> service.release(5L, campaign, alice, CampaignRole.PLAYER));
        assertEquals(alice, character.getOwner());

        service.release(5L, campaign, gm, CampaignRole.DM);
        assertNull(character.getOwner());
        assertNull(character.getClaimedAt());
        assertThrows(ConflictException.class, () -> service.release(5L, campaign, gm, CampaignRole.DM));

        campaign.setClaimsLocked(false);
        character.changeOwner(alice);
        PlayerCharacterResponse released = service.release(5L, campaign, alice, CampaignRole.PLAYER);
        assertEquals(ClaimStatus.UNCLAIMED, released.getClaimStatus());
        assertFalse(released.isEditable());
        assertTrue(released.isClaimable());
    }

    @Test
    void assign_isForGms_andIgnoresTheLimit() {
        PlayerCharacter character = stored(alice);
        assertThrows(ForbiddenException.class, () ->
                service.assign(5L, "bob", campaign, alice, CampaignRole.PLAYER));

        isMember(bob);
        service.assign(5L, "bob", campaign, gm, CampaignRole.OWNER);
        assertEquals(bob, character.getOwner());
        verify(liveSessionService).announce(campaign, "BOB now plays Thorin.");

        service.assign(5L, null, campaign, gm, CampaignRole.OWNER);
        assertNull(character.getOwner());
    }

    @Test
    void reserve_isForGms_onUnclaimedOnly_andDropsAnotherPlayersRequest() {
        PlayerCharacter character = stored(null);
        character.setClaimRequestedBy(alice);
        isMember(bob);

        assertThrows(ForbiddenException.class, () ->
                service.reserve(5L, "bob", campaign, alice, CampaignRole.PLAYER));
        service.reserve(5L, "bob", campaign, gm, CampaignRole.DM);
        assertEquals(bob, character.getReservedFor());
        assertNull(character.getClaimRequestedBy());

        service.reserve(5L, null, campaign, gm, CampaignRole.DM);
        assertNull(character.getReservedFor());

        character.changeOwner(alice);
        assertThrows(ConflictException.class, () ->
                service.reserve(5L, "bob", campaign, gm, CampaignRole.DM));
    }

    @Test
    void releaseAllOf_givesUpEverythingTiedToTheMember() {
        PlayerCharacter played = character(5L, alice);
        PlayerCharacter reserved = character(6L, null);
        reserved.setReservedFor(alice);
        PlayerCharacter requested = character(7L, null);
        requested.setClaimRequestedBy(alice);
        when(repository.lockAllTiedTo(campaign, alice)).thenReturn(List.of(played, reserved, requested));

        service.releaseAllOf(campaign, alice);

        assertNull(played.getOwner());
        assertNull(reserved.getReservedFor());
        assertNull(requested.getClaimRequestedBy());
        verify(tokenService).characterChanged(played);
    }

    // --- Deleting and settings ---

    @Test
    void delete_byPlayer_onlyTheirOwnCreation_whileTheyPlayIt() {
        PlayerCharacter character = stored(alice);
        character.setCreatedBy(gm);
        assertThrows(ForbiddenException.class, () ->
                service.deleteCharacter(5L, campaign, alice, CampaignRole.PLAYER));

        character.setCreatedBy(alice);
        character.changeOwner(bob); // she released it and bob took it
        assertThrows(ForbiddenException.class, () ->
                service.deleteCharacter(5L, campaign, alice, CampaignRole.PLAYER));
        assertThrows(ForbiddenException.class, () ->
                service.deleteCharacter(5L, campaign, bob, CampaignRole.PLAYER));
        verify(repository, never()).delete(any());

        character.changeOwner(alice);
        service.deleteCharacter(5L, campaign, alice, CampaignRole.PLAYER);
        verify(repository).delete(character);
    }

    @Test
    void settings_areChangedByGmsOnly() {
        CharacterSettings settings = new CharacterSettings(2, true, true, false);
        assertThrows(ForbiddenException.class, () ->
                service.updateSettings(settings, campaign, CampaignRole.PLAYER));

        when(campaignRepository.save(campaign)).thenReturn(campaign);
        assertEquals(settings, service.updateSettings(settings, campaign, CampaignRole.DM));
    }

    private String claimConflict() {
        return assertThrows(ConflictException.class, () ->
                service.claim(5L, campaign, alice, CampaignRole.PLAYER)).getMessage();
    }

    private PlayerCharacter stored(User owner) {
        PlayerCharacter character = character(5L, owner);
        lenient().when(repository.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(character));
        lenient().when(repository.saveAndFlush(character)).thenReturn(character);
        return character;
    }

    private void isMember(User user) {
        Optional<CampaignMember> member = Optional.of(TestData.member(campaign, user, CampaignRole.PLAYER));
        lenient().when(memberRepository.lockByCampaignAndUser(campaign, user)).thenReturn(member);
        lenient().when(memberRepository.findByCampaignAndUser_Username(campaign, user.getUsername())).thenReturn(member);
    }

    private static CreatePlayerCharacterRequest create(String ownerUsername) {
        CreatePlayerCharacterRequest request = new CreatePlayerCharacterRequest();
        request.setName("Thorin");
        request.setOwnerUsername(ownerUsername);
        return request;
    }

    private static User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setDisplayName(username.toUpperCase());
        return user;
    }

    private PlayerCharacter character(Long id, User owner) {
        PlayerCharacter character = new PlayerCharacter();
        character.setId(id);
        character.setPublicId("p" + character.getId());
        character.setCampaign(campaign);
        character.setOwner(owner);
        character.setName("Thorin");
        character.setLevel(1);
        return character;
    }

    private static UpdatePlayerCharacterRequest update(String name, int level) {
        UpdatePlayerCharacterRequest request = new UpdatePlayerCharacterRequest();
        request.setName(name);
        request.setLevel(level);
        return request;
    }
}
