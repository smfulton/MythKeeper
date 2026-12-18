package com.seanfulton.MythKeeper.campaign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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

import com.seanfulton.MythKeeper.campaign.dto.UpdateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.common.exception.CampaignNotFoundException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.user.entity.User;

@ExtendWith(MockitoExtension.class)
class CampaignServiceTest {

    @Mock private CampaignRepository campaignRepository;
    @Mock private CampaignMemberRepository memberRepository;
    @Mock private org.springframework.context.ApplicationEventPublisher events;

    @InjectMocks
    private CampaignService service;

    private Campaign campaign;
    private User owner;
    private User player;

    @BeforeEach
    void setUp() {
        owner = TestData.user(1L, "gm");
        player = TestData.user(2L, "player");
        campaign = TestData.campaign(10L, owner);
    }

    @Test
    void getAccess_missingCampaign_is404() {
        when(campaignRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(CampaignNotFoundException.class, () -> service.getAccess(10L, player));
    }

    @Test
    void getAccess_nonMember_looksLikeAMissingCampaign() {
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(campaign));
        when(memberRepository.findByCampaignAndUser(campaign, player)).thenReturn(Optional.empty());

        assertThrows(CampaignNotFoundException.class, () -> service.getAccess(10L, player));
    }

    @Test
    void getAccess_member_returnsRole() {
        memberIs(player, CampaignRole.PLAYER);

        assertEquals(CampaignRole.PLAYER, service.getAccess(10L, player).role());
    }

    @Test
    void update_byPlayer_isForbidden() {
        memberIs(player, CampaignRole.PLAYER);

        UpdateCampaignRequest request = new UpdateCampaignRequest();
        request.setName("Renamed");

        assertThrows(ForbiddenException.class, () -> service.updateCampaign(10L, request, player));
        verify(campaignRepository, never()).saveAndFlush(any());
    }

    @Test
    void delete_byDm_isForbidden() {
        memberIs(player, CampaignRole.DM);

        assertThrows(ForbiddenException.class, () -> service.deleteCampaign(10L, player));
        verify(campaignRepository, never()).deleteCampaignById(anyLong());
    }

    @Test
    void delete_byOwner_bulkDeletes() {
        memberIs(owner, CampaignRole.OWNER);

        service.deleteCampaign(10L, owner);

        verify(campaignRepository).deleteCampaignById(10L);
        // The campaign's uploaded files go too, once the delete has committed.
        verify(events).publishEvent(com.seanfulton.MythKeeper.common.storage.StoredFileCleanup.folderAfterCommit("campaigns/10/"));
    }

    private void memberIs(User user, CampaignRole role) {
        CampaignMember member = TestData.member(campaign, user, role);
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(campaign));
        when(memberRepository.findByCampaignAndUser(campaign, user)).thenReturn(Optional.of(member));
    }
}
