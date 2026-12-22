package com.seanfulton.MythKeeper.campaign.service;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.campaign.dto.CampaignMemberResponse;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.event.GameMasterLostEvent;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import com.seanfulton.MythKeeper.campaign.event.MemberRemovedEvent;

import lombok.RequiredArgsConstructor;

/**
 * Campaign membership.
 *
 * <ul>
 *   <li>Any member can list members.</li>
 *   <li>Only the OWNER changes roles, between DM and PLAYER. The owner's own role is fixed.</li>
 *   <li>OWNER can remove any other member; DM can remove PLAYERs.</li>
 *   <li>Any non-owner member can leave. The owner can't leave (they delete the campaign instead).</li>
 * </ul>
 * Removing a member keeps their characters in the campaign, unclaimed, so someone else can play them.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignMemberService {

    private final CampaignMemberRepository campaignMemberRepository;

    private final CampaignService campaignService;

    private final PlayerCharacterService characterService;

    private final ApplicationEventPublisher events;

    public List<CampaignMemberResponse> getMembers(Long campaignId, User user) {
        CampaignAccess access = campaignService.getAccess(campaignId, user);

        return campaignMemberRepository
                .findByCampaignOrderByJoinedAtAsc(access.campaign())
                .stream()
                .map(CampaignMemberService::toResponse)
                .toList();
    }

    @Transactional
    public CampaignMemberResponse updateRole(
            Long campaignId,
            String username,
            CampaignRole newRole,
            User user
    ) {
        CampaignAccess access = campaignService.getAccess(campaignId, user);
        access.requireOwner();

        if (newRole == CampaignRole.OWNER) {
            throw new BadRequestException("Ownership can't be assigned by changing a role");
        }

        CampaignMember member = findMember(access, username);

        if (member.getRole() == CampaignRole.OWNER) {
            throw new BadRequestException("The owner's role can't be changed");
        }

        boolean lost = member.getRole() == CampaignRole.DM && newRole != CampaignRole.DM;
        member.setRole(newRole);
        if (lost) {
            events.publishEvent(new GameMasterLostEvent(access.campaign().getId()));
        }
        return toResponse(campaignMemberRepository.saveAndFlush(member));
    }

    /** Removes another member, or the caller themself (leaving the campaign). */
    @Transactional
    public void removeMember(Long campaignId, String username, User user) {
        CampaignAccess access = campaignService.getAccess(campaignId, user);
        CampaignMember member = findMember(access, username);

        boolean leaving = member.getUser().getId().equals(user.getId());

        if (member.getRole() == CampaignRole.OWNER) {
            throw new ConflictException(leaving
                    ? "The owner can't leave the campaign; delete it instead"
                    : "The campaign owner can't be removed");
        }

        if (!leaving) {
            boolean allowed = access.isOwner()
                    || (access.role() == CampaignRole.DM && member.getRole() == CampaignRole.PLAYER);

            if (!allowed) {
                throw new ForbiddenException(access.role() == CampaignRole.DM
                        ? "A DM can only remove players"
                        : "Only the campaign owner or DM can remove members");
            }
        }

        // Flushed first: it waits for a claim in progress, which is then released below.
        campaignMemberRepository.delete(member);
        campaignMemberRepository.flush();
        characterService.releaseAllOf(access.campaign(), member.getUser());
        // Their open live connections are closed once this commits (see LiveConnections).
        events.publishEvent(new MemberRemovedEvent(access.campaign().getId(), username));
        if (member.getRole() == CampaignRole.DM) {
            events.publishEvent(new GameMasterLostEvent(access.campaign().getId()));
        }
    }

    private CampaignMember findMember(CampaignAccess access, String username) {
        return campaignMemberRepository
                .findByCampaignAndUser_Username(access.campaign(), username)
                .orElseThrow(() -> new NotFoundException("Member not found: " + username));
    }

    private static CampaignMemberResponse toResponse(CampaignMember member) {
        return CampaignMemberResponse.builder()
                .username(member.getUser().getUsername())
                .displayName(member.getUser().getDisplayName())
                .role(member.getRole())
                .joinedAt(member.getJoinedAt())
                .build();
    }
}
