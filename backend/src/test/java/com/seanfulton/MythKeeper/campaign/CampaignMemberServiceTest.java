package com.seanfulton.MythKeeper.campaign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.event.MemberRemovedEvent;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignMemberService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

@ExtendWith(MockitoExtension.class)
class CampaignMemberServiceTest {

    @Mock private CampaignService campaignService;
    @Mock private CampaignMemberRepository memberRepository;
    @Mock private PlayerCharacterService characterService;
    @Mock private ApplicationEventPublisher events;

    @InjectMocks
    private CampaignMemberService service;

    private Campaign campaign;
    private User owner;
    private User dm;
    private User player;
    private User player2;

    @BeforeEach
    void setUp() {
        owner = TestData.user(1L, "gm");
        dm = TestData.user(2L, "dm");
        player = TestData.user(3L, "player");
        player2 = TestData.user(4L, "player2");
        campaign = TestData.campaign(10L, owner);
    }

    // --- roles ----------------------------------------------------------------------------

    @Test
    void owner_promotesPlayerToDm() {
        accessAs(owner, CampaignRole.OWNER);
        CampaignMember target = memberExists(player, CampaignRole.PLAYER);
        when(memberRepository.saveAndFlush(target)).thenReturn(target);

        var response = service.updateRole(10L, "player", CampaignRole.DM, owner);

        assertEquals(CampaignRole.DM, response.getRole());
    }

    @Test
    void dm_cannotChangeRoles() {
        accessAs(dm, CampaignRole.DM);

        assertThrows(ForbiddenException.class, () ->
                service.updateRole(10L, "player", CampaignRole.DM, dm));
    }

    @Test
    void cannotAssignOwnerRole() {
        accessAs(owner, CampaignRole.OWNER);

        assertThrows(BadRequestException.class, () ->
                service.updateRole(10L, "player", CampaignRole.OWNER, owner));
    }

    @Test
    void cannotChangeOwnersRole() {
        accessAs(owner, CampaignRole.OWNER);
        memberExists(owner, CampaignRole.OWNER);

        assertThrows(BadRequestException.class, () ->
                service.updateRole(10L, "gm", CampaignRole.PLAYER, owner));
    }

    @Test
    void unknownMember_isNotFound() {
        accessAs(owner, CampaignRole.OWNER);
        when(memberRepository.findByCampaignAndUser_Username(campaign, "ghost")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () ->
                service.updateRole(10L, "ghost", CampaignRole.DM, owner));
    }

    // --- remove / leave -------------------------------------------------------------------

    @Test
    void owner_removesDm() {
        accessAs(owner, CampaignRole.OWNER);
        CampaignMember target = memberExists(dm, CampaignRole.DM);

        service.removeMember(10L, "dm", owner);

        verify(memberRepository).delete(target);
        verify(characterService).releaseAllOf(campaign, target.getUser());
    }

    @Test
    void dm_removesPlayer() {
        accessAs(dm, CampaignRole.DM);
        CampaignMember target = memberExists(player, CampaignRole.PLAYER);

        service.removeMember(10L, "player", dm);

        verify(memberRepository).delete(target);
        verify(characterService).releaseAllOf(campaign, target.getUser());
        // So their open live connections get closed.
        verify(events).publishEvent(new MemberRemovedEvent(10L, "player"));
    }

    @Test
    void dm_cannotRemoveAnotherDm() {
        User otherDm = TestData.user(5L, "dm2");
        accessAs(dm, CampaignRole.DM);
        memberExists(otherDm, CampaignRole.DM);

        assertThrows(ForbiddenException.class, () -> service.removeMember(10L, "dm2", dm));
        verify(memberRepository, never()).delete(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void player_cannotRemoveOtherPlayer() {
        accessAs(player, CampaignRole.PLAYER);
        memberExists(player2, CampaignRole.PLAYER);

        assertThrows(ForbiddenException.class, () -> service.removeMember(10L, "player2", player));
        verify(memberRepository, never()).delete(any());
    }

    @Test
    void player_canLeave() {
        accessAs(player, CampaignRole.PLAYER);
        CampaignMember self = memberExists(player, CampaignRole.PLAYER);

        service.removeMember(10L, "player", player);

        verify(memberRepository).delete(self);
        verify(characterService).releaseAllOf(campaign, self.getUser());
    }

    @Test
    void owner_cannotLeave() {
        accessAs(owner, CampaignRole.OWNER);
        memberExists(owner, CampaignRole.OWNER);

        assertThrows(ConflictException.class, () -> service.removeMember(10L, "gm", owner));
        verify(memberRepository, never()).delete(any());
    }

    @Test
    void dm_cannotRemoveOwner() {
        accessAs(dm, CampaignRole.DM);
        memberExists(owner, CampaignRole.OWNER);

        assertThrows(ConflictException.class, () -> service.removeMember(10L, "gm", dm));
    }

    // --- helpers --------------------------------------------------------------------------

    private void accessAs(User user, CampaignRole role) {
        when(campaignService.getAccess(10L, user)).thenReturn(new CampaignAccess(campaign, role));
    }

    private CampaignMember memberExists(User user, CampaignRole role) {
        CampaignMember member = TestData.member(campaign, user, role);
        when(memberRepository.findByCampaignAndUser_Username(campaign, user.getUsername()))
                .thenReturn(Optional.of(member));
        return member;
    }
}
