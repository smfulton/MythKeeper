package com.seanfulton.MythKeeper.campaign.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.dto.CampaignInviteResponse;
import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.dto.CreateInviteRequest;
import com.seanfulton.MythKeeper.campaign.dto.InvitationResponse;
import com.seanfulton.MythKeeper.campaign.dto.JoinCampaignRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignInvite;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.event.InviteRevokedEvent;
import com.seanfulton.MythKeeper.campaign.event.MemberJoinedEvent;
import com.seanfulton.MythKeeper.campaign.repository.CampaignInviteRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.InviteNotFoundException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Invite codes: create, list and revoke them (OWNER/DM), and join with one (any user).
 * Only the owner may issue DM invites.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignInviteService {

    static final int DEFAULT_EXPIRY_DAYS = 7;

    /** One shown to the room should last the evening. */
    private static final int MIN_ROOM_HOURS = 6;

    /** No 0/O or 1/I, so codes are easy to read aloud and type. */
    private static final String INVITE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int INVITE_LENGTH = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CampaignService campaignService;
    private final CampaignMemberRepository campaignMemberRepository;
    private final CampaignInviteRepository campaignInviteRepository;
    private final ApplicationEventPublisher events;

    @Transactional
    public CampaignInviteResponse createInvite(Long campaignId, CreateInviteRequest request, User user) {
        CampaignAccess access = campaignService.getAccess(campaignId, user);
        access.requireOwnerOrDm();

        CampaignRole role = request == null || request.getRole() == null
                ? CampaignRole.PLAYER
                : request.getRole();

        if (role == CampaignRole.OWNER) {
            throw new BadRequestException("Invites can grant PLAYER or DM, not OWNER");
        }

        if (role == CampaignRole.DM && !access.isOwner()) {
            throw new ForbiddenException("Only the campaign owner can invite a DM");
        }

        int days = request == null || request.getExpiresInDays() == null
                ? DEFAULT_EXPIRY_DAYS
                : request.getExpiresInDays();

        return toResponse(create(access.campaign(), role, days, user));
    }

    /**
     * An invite to show to everyone in the room. It is for a player and never lasts longer than a day, since anyone
     * who sees the screen can take it along.
     */
    @Transactional
    public CampaignInvite forTheRoom(CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        LocalDateTime now = LocalDateTime.now();
        return campaignInviteRepository.findActive(access.campaign(), now).stream()
                .filter(invite -> invite.getRole() == CampaignRole.PLAYER && invite.getExpiresAt() != null
                        && invite.getExpiresAt().isAfter(now.plusHours(MIN_ROOM_HOURS)) && !invite.getExpiresAt().isAfter(now.plusDays(1)))
                .findFirst()
                .orElseGet(() -> create(access.campaign(), CampaignRole.PLAYER, 1, user));
    }

    /** What a code is for. {@code user} is null for someone who isn't signed in. */
    public InvitationResponse look(String code, User user) {
        CampaignInvite invite = requireUsable(code);
        Campaign campaign = invite.getCampaign();
        boolean member = user != null && campaignMemberRepository.existsByCampaignAndUser(campaign, user);
        if (!member) {
            requireOpen(campaign);
        }
        return new InvitationResponse(
                campaign.getName(),
                invite.getCreatedBy() == null ? null : invite.getCreatedBy().getDisplayName(),
                invite.getRole() == CampaignRole.DM,
                member ? campaign.getPublicId() : null);
    }

    public List<CampaignInviteResponse> getActiveInvites(Long campaignId, User user) {
        CampaignAccess access = campaignService.getAccess(campaignId, user);
        access.requireOwnerOrDm();

        return campaignInviteRepository.findActive(access.campaign(), LocalDateTime.now())
                .stream()
                .map(CampaignInviteService::toResponse)
                .toList();
    }

    @Transactional
    public void revokeInvite(Long campaignId, Long inviteId, User user) {
        CampaignAccess access = campaignService.getAccess(campaignId, user);
        access.requireOwnerOrDm();

        CampaignInvite invite = campaignInviteRepository.findByIdAndCampaign(inviteId, access.campaign())
                .orElseThrow(() -> new NotFoundException("Invite not found"));

        if (invite.getRole() == CampaignRole.DM && !access.isOwner()) {
            throw new ForbiddenException("Only the campaign owner can revoke a DM invite");
        }

        events.publishEvent(new InviteRevokedEvent(campaignId, inviteId));
        campaignInviteRepository.delete(invite);
    }

    @Transactional
    public CampaignResponse joinCampaign(JoinCampaignRequest request, User user) {
        CampaignInvite invite = requireUsable(request.getInviteCode());
        Campaign campaign = invite.getCampaign();
        requireOpen(campaign);

        if (campaignMemberRepository.existsByCampaignAndUser(campaign, user)) {
            throw new ConflictException("You are already a member of this campaign");
        }

        CampaignMember member = new CampaignMember();
        member.setId(new CampaignMemberId(campaign.getId(), user.getId()));
        member.setCampaign(campaign);
        member.setUser(user);
        member.setRole(invite.getRole());
        campaignMemberRepository.save(member);
        events.publishEvent(new MemberJoinedEvent(campaign.getId(), user.getId()));

        return campaignService.toResponse(campaign, invite.getRole());
    }

    private CampaignInvite create(Campaign campaign, CampaignRole role, int days, User user) {
        CampaignInvite invite = new CampaignInvite();
        invite.setCampaign(campaign);
        invite.setInviteCode(generateUniqueInviteCode());
        invite.setRole(role);
        invite.setCreatedBy(user);
        invite.setExpiresAt(LocalDateTime.now().plusDays(days));
        return campaignInviteRepository.save(invite);
    }

    /** One answer for a wrong and an expired code, so that guessing doesn't tell which codes were real. */
    private CampaignInvite requireUsable(String code) {
        return campaignInviteRepository.findByInviteCode(code.trim().toUpperCase())
                .filter(CampaignInviteService::isUsable)
                .orElseThrow(InviteNotFoundException::new);
    }

    public static boolean isUsable(CampaignInvite invite) {
        return invite.getExpiresAt() == null || !invite.getExpiresAt().isBefore(LocalDateTime.now());
    }

    private static void requireOpen(Campaign campaign) {
        if (campaign.getStatus().isReadOnly()) {
            throw new ConflictException("This campaign is " + campaign.getStatus().name().toLowerCase() + ", so nobody can join it now");
        }
    }

    private static CampaignInviteResponse toResponse(CampaignInvite invite) {
        return CampaignInviteResponse.builder()
                .id(invite.getPublicId())
                .inviteCode(invite.getInviteCode())
                .role(invite.getRole())
                .expiresAt(invite.getExpiresAt())
                .createdAt(invite.getCreatedAt())
                .build();
    }

    private String generateUniqueInviteCode() {
        String code;
        do {
            code = generateInviteCode();
        } while (campaignInviteRepository.existsByInviteCode(code));
        return code;
    }

    private static String generateInviteCode() {
        StringBuilder code = new StringBuilder(INVITE_LENGTH);
        for (int i = 0; i < INVITE_LENGTH; i++) {
            code.append(INVITE_CHARS.charAt(RANDOM.nextInt(INVITE_CHARS.length())));
        }
        return code.toString();
    }
}
