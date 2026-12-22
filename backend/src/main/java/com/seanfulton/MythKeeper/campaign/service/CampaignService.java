package com.seanfulton.MythKeeper.campaign.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.dto.CreateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.dto.UpdateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.common.exception.CampaignNotFoundException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.user.entity.User;

import org.springframework.context.ApplicationEventPublisher;

import com.seanfulton.MythKeeper.common.storage.StoredFileCleanup;

import lombok.RequiredArgsConstructor;

/**
 * Campaign CRUD plus the shared access check ({@link #getAccess}) that every
 * campaign-scoped feature starts with.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignService {

    private final CampaignRepository campaignRepository;

    private final CampaignMemberRepository campaignMemberRepository;

    private final ApplicationEventPublisher events;

    /** A campaign together with the requesting user's role in it. */
    public record CampaignAccess(Campaign campaign, CampaignRole role) {

        public boolean isOwner() {
            return role == CampaignRole.OWNER;
        }

        public boolean isOwnerOrDm() {
            return role == CampaignRole.OWNER || role == CampaignRole.DM;
        }

        public void requireOwner() {
            if (!isOwner()) {
                throw new ForbiddenException("Only the campaign owner can perform this action");
            }
        }

        public void requireOwnerOrDm() {
            if (!isOwnerOrDm()) {
                throw new ForbiddenException("Only the campaign owner or DM can perform this action");
            }
        }
    }

    @Transactional
    public CampaignResponse createCampaign(CreateCampaignRequest request, User owner) {
        Campaign campaign = new Campaign();
        campaign.setName(request.getName().trim());
        campaign.setDescription(request.getDescription());
        campaign.setSystem(request.getSystem());
        campaign.setOwner(owner);

        Campaign savedCampaign = campaignRepository.save(campaign);

        CampaignMember ownerMember = new CampaignMember();
        ownerMember.setId(new CampaignMemberId(savedCampaign.getId(), owner.getId()));
        ownerMember.setCampaign(savedCampaign);
        ownerMember.setUser(owner);
        ownerMember.setRole(CampaignRole.OWNER);
        campaignMemberRepository.save(ownerMember);

        return toResponse(savedCampaign, CampaignRole.OWNER);
    }

    public List<CampaignResponse> getCampaignsForUser(User user) {
        return campaignMemberRepository.findMembershipsForUser(user)
                .stream()
                .map(member -> toResponse(member.getCampaign(), member.getRole()))
                .toList();
    }

    public CampaignResponse getCampaignForUser(Long id, User user) {
        CampaignAccess access = getAccess(id, user);
        return toResponse(access.campaign(), access.role());
    }

    @Transactional
    public CampaignResponse updateCampaign(Long id, UpdateCampaignRequest request, User user) {
        CampaignAccess access = getAccess(id, user);
        access.requireOwnerOrDm();

        Campaign campaign = access.campaign();
        campaign.setName(request.getName().trim());
        campaign.setDescription(request.getDescription());
        campaign.setSystem(request.getSystem());
        if (request.getInitiativeEnabled() != null) {
            campaign.setInitiativeEnabled(request.getInitiativeEnabled());
        }

        return toResponse(campaignRepository.saveAndFlush(campaign), access.role());
    }

    @Transactional
    public void deleteCampaign(Long id, User user) {
        CampaignAccess access = getAccess(id, user);
        access.requireOwner();

        // Bulk delete: ON DELETE CASCADE removes members, invites, characters, sessions, NPCs, locations,
        // quests, maps, handouts, lines and veils, the schedule, the loot and live sessions. Uploaded files are deleted once that has committed.
        campaignRepository.deleteCampaignById(access.campaign().getId());
        events.publishEvent(StoredFileCleanup.folderAfterCommit("campaigns/" + access.campaign().getId() + "/"));
    }

    /**
     * Loads the campaign and the user's membership in one place.
     * Throws the same 404 whether the campaign doesn't exist or the user isn't a member, so
     * nobody can find out which campaigns exist.
     */
    public CampaignAccess getAccess(Long id, User user) {
        Campaign campaign = campaignRepository.findById(id)
                .orElseThrow(CampaignNotFoundException::new);

        CampaignRole role = campaignMemberRepository.findByCampaignAndUser(campaign, user)
                .orElseThrow(CampaignNotFoundException::new)
                .getRole();

        return new CampaignAccess(campaign, role);
    }

    public Campaign getCampaignEntityForUser(Long id, User user) {
        return getAccess(id, user).campaign();
    }

    /** Must be called inside a transaction: reads the lazily loaded owner. */
    public CampaignResponse toResponse(Campaign campaign, CampaignRole role) {
        return CampaignResponse.builder()
                .id(campaign.getPublicId())
                .name(campaign.getName())
                .description(campaign.getDescription())
                .system(campaign.getSystem())
                .ownerUsername(campaign.getOwner().getUsername())
                .role(role)
                .initiativeEnabled(campaign.isInitiativeEnabled())
                .status(campaign.getStatus())
                .statusChangedAt(campaign.getStatusChangedAt())
                .sample(campaign.isSample())
                .createdAt(campaign.getCreatedAt())
                .updatedAt(campaign.getUpdatedAt())
                .build();
    }
}
