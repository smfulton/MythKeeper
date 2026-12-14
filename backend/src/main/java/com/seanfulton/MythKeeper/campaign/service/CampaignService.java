package com.seanfulton.MythKeeper.campaign.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.dto.CampaignInviteResponse;
import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.dto.CreateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.dto.JoinCampaignRequest;
import com.seanfulton.MythKeeper.campaign.dto.UpdateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignInvite;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.repository.CampaignInviteRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.common.exception.CampaignNotFoundException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.InviteNotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignService {

    private static final String INVITE_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private static final SecureRandom RANDOM =
            new SecureRandom();

    private final CampaignRepository campaignRepository;

    private final CampaignMemberRepository campaignMemberRepository;

    private final CampaignInviteRepository campaignInviteRepository;

    @Transactional
    public CampaignResponse createCampaign(
            CreateCampaignRequest request,
            User owner
    ) {

        Campaign campaign =
                new Campaign();

        campaign.setName(
                request.getName().trim()
        );

        campaign.setDescription(
                request.getDescription()
        );

        campaign.setSystem(
                request.getSystem()
        );

        campaign.setOwner(
                owner
        );

        Campaign savedCampaign =
                campaignRepository.save(
                        campaign
                );

        CampaignMember ownerMember =
                new CampaignMember();

        ownerMember.setId(
                new CampaignMemberId(
                        savedCampaign.getId(),
                        owner.getId()
                )
        );

        ownerMember.setCampaign(
                savedCampaign
        );

        ownerMember.setUser(
                owner
        );

        ownerMember.setRole(
                CampaignRole.OWNER
        );

        campaignMemberRepository.save(
                ownerMember
        );

        return mapToResponse(
                savedCampaign,
                CampaignRole.OWNER
        );
    }

    public List<CampaignResponse> getCampaignsForUser(
            User user
    ) {

        return campaignMemberRepository
                .findMembershipsForUser(
                        user
                )
                .stream()
                .map(member ->
                        mapToResponse(
                                member.getCampaign(),
                                member.getRole()
                        )
                )
                .toList();
    }

    public CampaignResponse getCampaignForUser(
            Long id,
            User user
    ) {

        CampaignAccess access =
                getAccess(
                        id,
                        user
                );

        return mapToResponse(
                access.campaign(),
                access.role()
        );
    }

    @Transactional
    public CampaignResponse updateCampaign(
            Long id,
            UpdateCampaignRequest request,
            User user
    ) {

        Campaign campaign =
                getCampaignEntityForUser(
                        id,
                        user
                );

        requireOwnerOrDm(
                campaign,
                user
        );

        campaign.setName(
                request.getName().trim()
        );

        campaign.setDescription(
                request.getDescription()
        );

        campaign.setSystem(
                request.getSystem()
        );

        Campaign savedCampaign =
                campaignRepository.save(
                        campaign
                );

        return mapToResponse(
                savedCampaign,
                getUserRole(
                        savedCampaign,
                        user
                )
        );
    }

    @Transactional
    public void deleteCampaign(
            Long id,
            User user
    ) {

        Campaign campaign =
                getCampaignEntityForUser(
                        id,
                        user
                );

        requireOwner(
                campaign,
                user
        );

        campaignRepository.deleteCampaignById(
                campaign.getId()
        );
    }

    @Transactional
    public CampaignInviteResponse createInvite(
            Long campaignId,
            User user
    ) {

        Campaign campaign =
                getCampaignEntityForUser(
                        campaignId,
                        user
                );

        requireOwnerOrDm(
                campaign,
                user
        );

        CampaignInvite invite =
                new CampaignInvite();

        invite.setCampaign(
                campaign
        );

        invite.setInviteCode(
                generateUniqueInviteCode()
        );

        invite.setRole(
                CampaignRole.PLAYER
        );

        invite.setExpiresAt(
                LocalDateTime.now()
                        .plusDays(7)
        );

        CampaignInvite savedInvite =
                campaignInviteRepository.save(
                        invite
                );

        return CampaignInviteResponse.builder()
                .inviteCode(
                        savedInvite.getInviteCode()
                )
                .role(
                        savedInvite.getRole()
                )
                .expiresAt(
                        savedInvite.getExpiresAt()
                )
                .createdAt(
                        savedInvite.getCreatedAt()
                )
                .build();
    }

    @Transactional
    public CampaignResponse joinCampaign(
            JoinCampaignRequest request,
            User user
    ) {

        String inviteCode =
                request.getInviteCode()
                        .trim()
                        .toUpperCase();

        CampaignInvite invite =
                campaignInviteRepository
                        .findByInviteCode(
                                inviteCode
                        )
                        .orElseThrow(
                                InviteNotFoundException::new
                        );

        if (
                invite.getExpiresAt() != null
                        && invite.getExpiresAt()
                        .isBefore(
                                LocalDateTime.now()
                        )
        ) {

            throw new ForbiddenException(
                    "Invite code has expired"
            );
        }

        Campaign campaign =
                invite.getCampaign();

        if (
                campaignMemberRepository
                        .existsByCampaignAndUser(
                                campaign,
                                user
                        )
        ) {

            throw new ConflictException(
                    "You are already a member of this campaign"
            );
        }

        CampaignMember member =
                new CampaignMember();

        member.setId(
                new CampaignMemberId(
                        campaign.getId(),
                        user.getId()
                )
        );

        member.setCampaign(
                campaign
        );

        member.setUser(
                user
        );

        member.setRole(
                invite.getRole()
        );

        campaignMemberRepository.save(
                member
        );

        return mapToResponse(
                campaign,
                invite.getRole()
        );
    }

    /** A campaign together with the requesting user's role in it. */
    public record CampaignAccess(Campaign campaign, CampaignRole role) {}

    /**
     * Loads the campaign and the user's membership in one place.
     * Throws 404 if the campaign doesn't exist and 403 if the user isn't a member.
     */
    public CampaignAccess getAccess(
            Long id,
            User user
    ) {

        Campaign campaign =
                campaignRepository
                        .findById(
                                id
                        )
                        .orElseThrow(() ->
                                new CampaignNotFoundException(
                                        id
                                )
                        );

        CampaignRole role =
                campaignMemberRepository
                        .findByCampaignAndUser(
                                campaign,
                                user
                        )
                        .orElseThrow(() ->
                                new ForbiddenException(
                                        "Not a campaign member"
                                )
                        )
                        .getRole();

        return new CampaignAccess(campaign, role);
    }

    public Campaign getCampaignEntityForUser(
            Long id,
            User user
    ) {

        return getAccess(id, user).campaign();
    }

    private CampaignRole getUserRole(
            Campaign campaign,
            User user
    ) {

        return campaignMemberRepository
                .findByCampaignAndUser(
                        campaign,
                        user
                )
                .orElseThrow(() ->
                        new ForbiddenException(
                                "Not a campaign member"
                        )
                )
                .getRole();
    }

    private void requireOwner(
            Campaign campaign,
            User user
    ) {

        CampaignRole role =
                getUserRole(
                        campaign,
                        user
                );

        if (role != CampaignRole.OWNER) {

            throw new ForbiddenException(
                    "Only the campaign owner can perform this action"
            );
        }
    }

    private void requireOwnerOrDm(
            Campaign campaign,
            User user
    ) {

        CampaignRole role =
                getUserRole(
                        campaign,
                        user
                );

        if (
                role != CampaignRole.OWNER
                        && role != CampaignRole.DM
        ) {

            throw new ForbiddenException(
                    "Only the campaign owner or DM can perform this action"
            );
        }
    }

    private CampaignResponse mapToResponse(
            Campaign campaign,
            CampaignRole role
    ) {

        return CampaignResponse.builder()
                .id(
                        campaign.getId()
                )
                .name(
                        campaign.getName()
                )
                .description(
                        campaign.getDescription()
                )
                .system(
                        campaign.getSystem()
                )
                .ownerUsername(
                        campaign.getOwner()
                                .getUsername()
                )
                .role(
                        role
                )
                .createdAt(
                        campaign.getCreatedAt()
                )
                .updatedAt(
                        campaign.getUpdatedAt()
                )
                .build();
    }

    private String generateUniqueInviteCode() {

        String code;

        do {

            code =
                    generateInviteCode();

        } while (
                campaignInviteRepository
                        .existsByInviteCode(
                                code
                        )
        );

        return code;
    }

    private String generateInviteCode() {

        StringBuilder code =
                new StringBuilder();

        for (int i = 0; i < 10; i++) {

            int index =
                    RANDOM.nextInt(
                            INVITE_CHARS.length()
                    );

            code.append(
                    INVITE_CHARS.charAt(
                            index
                    )
            );
        }

        return code.toString();
    }
}