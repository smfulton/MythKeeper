package com.seanfulton.MythKeeper.campaign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.seanfulton.MythKeeper.campaign.dto.CampaignInviteResponse;
import com.seanfulton.MythKeeper.campaign.dto.CreateInviteRequest;
import com.seanfulton.MythKeeper.campaign.dto.JoinCampaignRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignInvite;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.repository.CampaignInviteRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignInviteService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.GoneException;
import com.seanfulton.MythKeeper.common.exception.InviteNotFoundException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

@ExtendWith(MockitoExtension.class)
class CampaignInviteServiceTest {

    @Mock private CampaignService campaignService;
    @Mock private CampaignMemberRepository memberRepository;
    @Mock private CampaignInviteRepository inviteRepository;
    @Mock private org.springframework.context.ApplicationEventPublisher events;

    @InjectMocks
    private CampaignInviteService service;

    private Campaign campaign;
    private User owner;
    private User player;

    @BeforeEach
    void setUp() {
        owner = TestData.user(1L, "gm");
        player = TestData.user(2L, "player");
        campaign = TestData.campaign(10L, owner);
    }

    // --- create ---------------------------------------------------------------------------

    @Test
    void create_withoutBody_isSevenDayPlayerInvite() {
        accessAs(owner, CampaignRole.OWNER);
        when(inviteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CampaignInviteResponse response = service.createInvite(10L, null, owner);

        assertEquals(CampaignRole.PLAYER, response.getRole());
        assertEquals(10, response.getInviteCode().length());
        assertTrue(response.getExpiresAt().isAfter(LocalDateTime.now().plusDays(6)));
        assertTrue(response.getExpiresAt().isBefore(LocalDateTime.now().plusDays(8)));
    }

    @Test
    void create_dmInvite_byOwner_usesRequestedExpiry() {
        accessAs(owner, CampaignRole.OWNER);
        when(inviteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CampaignInviteResponse response = service.createInvite(10L, request(CampaignRole.DM, 1), owner);

        assertEquals(CampaignRole.DM, response.getRole());
        assertTrue(response.getExpiresAt().isBefore(LocalDateTime.now().plusDays(2)));
    }

    @Test
    void create_dmInvite_byDm_isForbidden() {
        accessAs(player, CampaignRole.DM);

        assertThrows(ForbiddenException.class, () ->
                service.createInvite(10L, request(CampaignRole.DM, null), player));
        verify(inviteRepository, never()).save(any());
    }

    @Test
    void create_ownerInvite_isRejected() {
        accessAs(owner, CampaignRole.OWNER);

        assertThrows(BadRequestException.class, () ->
                service.createInvite(10L, request(CampaignRole.OWNER, null), owner));
    }

    @Test
    void create_byPlayer_isForbidden() {
        accessAs(player, CampaignRole.PLAYER);

        assertThrows(ForbiddenException.class, () -> service.createInvite(10L, null, player));
    }

    // --- list / revoke --------------------------------------------------------------------

    @Test
    void list_byPlayer_isForbidden() {
        accessAs(player, CampaignRole.PLAYER);

        assertThrows(ForbiddenException.class, () -> service.getActiveInvites(10L, player));
    }

    @Test
    void revoke_inviteFromAnotherCampaign_isNotFound() {
        accessAs(owner, CampaignRole.OWNER);
        when(inviteRepository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.revokeInvite(10L, 5L, owner));
    }

    @Test
    void revoke_dmInvite_byDm_isForbidden() {
        accessAs(player, CampaignRole.DM);
        CampaignInvite invite = invite(CampaignRole.DM, LocalDateTime.now().plusDays(1));
        when(inviteRepository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(invite));

        assertThrows(ForbiddenException.class, () -> service.revokeInvite(10L, 5L, player));
        verify(inviteRepository, never()).delete(any());
    }

    @Test
    void revoke_playerInvite_byDm_deletesIt() {
        accessAs(player, CampaignRole.DM);
        CampaignInvite invite = invite(CampaignRole.PLAYER, LocalDateTime.now().plusDays(1));
        when(inviteRepository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(invite));

        service.revokeInvite(10L, 5L, player);

        verify(inviteRepository).delete(invite);
    }

    // --- join -----------------------------------------------------------------------------

    @Test
    void join_unknownCode_is404() {
        when(inviteRepository.findByInviteCode("NOPE")).thenReturn(Optional.empty());

        assertThrows(InviteNotFoundException.class, () -> service.joinCampaign(join(" nope "), player));
    }

    @Test
    void join_expiredCode_isGone() {
        CampaignInvite invite = invite(CampaignRole.PLAYER, LocalDateTime.now().minusMinutes(1));
        when(inviteRepository.findByInviteCode("ABCDE12345")).thenReturn(Optional.of(invite));

        assertThrows(GoneException.class, () -> service.joinCampaign(join("abcde12345"), player));
        verify(memberRepository, never()).save(any());
    }

    @Test
    void join_existingMember_isConflict() {
        CampaignInvite invite = invite(CampaignRole.PLAYER, LocalDateTime.now().plusDays(1));
        when(inviteRepository.findByInviteCode("ABCDE12345")).thenReturn(Optional.of(invite));
        when(memberRepository.existsByCampaignAndUser(campaign, player)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.joinCampaign(join("ABCDE12345"), player));
    }

    @Test
    void join_dmInvite_addsMemberAsDm() {
        CampaignInvite invite = invite(CampaignRole.DM, LocalDateTime.now().plusDays(1));
        when(inviteRepository.findByInviteCode("ABCDE12345")).thenReturn(Optional.of(invite));
        when(memberRepository.existsByCampaignAndUser(campaign, player)).thenReturn(false);

        service.joinCampaign(join("ABCDE12345"), player);

        ArgumentCaptor<CampaignMember> saved = ArgumentCaptor.forClass(CampaignMember.class);
        verify(memberRepository).save(saved.capture());
        assertEquals(CampaignRole.DM, saved.getValue().getRole());
        assertEquals(player, saved.getValue().getUser());
    }

    // --- helpers --------------------------------------------------------------------------

    private void accessAs(User user, CampaignRole role) {
        when(campaignService.getAccess(10L, user)).thenReturn(new CampaignAccess(campaign, role));
    }

    private CampaignInvite invite(CampaignRole role, LocalDateTime expiresAt) {
        CampaignInvite invite = new CampaignInvite();
        invite.setId(5L);
        invite.setPublicId("p" + invite.getId());
        invite.setCampaign(campaign);
        invite.setInviteCode("ABCDE12345");
        invite.setRole(role);
        invite.setExpiresAt(expiresAt);
        return invite;
    }

    private static CreateInviteRequest request(CampaignRole role, Integer days) {
        CreateInviteRequest request = new CreateInviteRequest();
        request.setRole(role);
        request.setExpiresInDays(days);
        return request;
    }

    private static JoinCampaignRequest join(String code) {
        JoinCampaignRequest request = new JoinCampaignRequest();
        request.setInviteCode(code);
        return request;
    }
}
