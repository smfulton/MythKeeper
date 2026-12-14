package com.seanfulton.MythKeeper.campaign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.seanfulton.MythKeeper.campaign.dto.JoinCampaignRequest;
import com.seanfulton.MythKeeper.campaign.dto.UpdateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignInvite;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.repository.CampaignInviteRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.common.exception.CampaignNotFoundException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.InviteNotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

@ExtendWith(MockitoExtension.class)
class CampaignServiceTest {

    @Mock private CampaignRepository campaignRepository;
    @Mock private CampaignMemberRepository memberRepository;
    @Mock private CampaignInviteRepository inviteRepository;

    @InjectMocks
    private CampaignService service;

    private Campaign campaign;
    private User owner;
    private User player;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(1L);
        owner.setUsername("gm");

        player = new User();
        player.setId(2L);
        player.setUsername("player");

        campaign = new Campaign();
        campaign.setId(10L);
        campaign.setName("Curse of the Crow");
        campaign.setOwner(owner);
    }

    @Test
    void getAccess_missingCampaign_is404() {
        when(campaignRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(CampaignNotFoundException.class, () -> service.getAccess(10L, player));
    }

    @Test
    void getAccess_nonMember_is403() {
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(campaign));
        when(memberRepository.findByCampaignAndUser(campaign, player)).thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class, () -> service.getAccess(10L, player));
    }

    @Test
    void getAccess_member_returnsRole() {
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(campaign));
        when(memberRepository.findByCampaignAndUser(campaign, player))
                .thenReturn(Optional.of(member(player, CampaignRole.PLAYER)));

        assertEquals(CampaignRole.PLAYER, service.getAccess(10L, player).role());
    }

    @Test
    void update_byPlayer_isForbidden() {
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(campaign));
        when(memberRepository.findByCampaignAndUser(campaign, player))
                .thenReturn(Optional.of(member(player, CampaignRole.PLAYER)));

        UpdateCampaignRequest request = new UpdateCampaignRequest();
        request.setName("Renamed");

        assertThrows(ForbiddenException.class, () -> service.updateCampaign(10L, request, player));
        verify(campaignRepository, never()).save(any());
    }

    @Test
    void join_unknownCode_is404() {
        when(inviteRepository.findByInviteCode("NOPE")).thenReturn(Optional.empty());

        assertThrows(InviteNotFoundException.class, () -> service.joinCampaign(join(" nope "), player));
    }

    @Test
    void join_expiredCode_isRejected() {
        CampaignInvite invite = invite(LocalDateTime.now().minusMinutes(1));
        when(inviteRepository.findByInviteCode("ABCDE12345")).thenReturn(Optional.of(invite));

        assertThrows(ForbiddenException.class, () -> service.joinCampaign(join("abcde12345"), player));
        verify(memberRepository, never()).save(any());
    }

    @Test
    void join_existingMember_isConflict() {
        CampaignInvite invite = invite(LocalDateTime.now().plusDays(1));
        when(inviteRepository.findByInviteCode("ABCDE12345")).thenReturn(Optional.of(invite));
        when(memberRepository.existsByCampaignAndUser(campaign, player)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.joinCampaign(join("ABCDE12345"), player));
    }

    @Test
    void join_validCode_addsPlayer() {
        CampaignInvite invite = invite(LocalDateTime.now().plusDays(1));
        when(inviteRepository.findByInviteCode("ABCDE12345")).thenReturn(Optional.of(invite));
        when(memberRepository.existsByCampaignAndUser(campaign, player)).thenReturn(false);

        var response = service.joinCampaign(join("ABCDE12345"), player);

        assertEquals(CampaignRole.PLAYER, response.getRole());
        verify(memberRepository).save(any(CampaignMember.class));
    }

    private CampaignMember member(User user, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setCampaign(campaign);
        member.setUser(user);
        member.setRole(role);
        return member;
    }

    private CampaignInvite invite(LocalDateTime expiresAt) {
        CampaignInvite invite = new CampaignInvite();
        invite.setCampaign(campaign);
        invite.setInviteCode("ABCDE12345");
        invite.setRole(CampaignRole.PLAYER);
        invite.setExpiresAt(expiresAt);
        return invite;
    }

    private static JoinCampaignRequest join(String code) {
        JoinCampaignRequest request = new JoinCampaignRequest();
        request.setInviteCode(code);
        return request;
    }
}
