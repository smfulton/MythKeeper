package com.seanfulton.MythKeeper.account;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.account.DeletionPreview.Owned;
import com.seanfulton.MythKeeper.auth.service.RefreshTokenService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignMemberService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

/**
 * Deletes an account for good: the row itself goes, not just what is in it.
 *
 * <ul>
 *   <li>Campaigns they own with nobody else in them go too. While others play in one, nothing happens: it needs
 *       another owner first, or to be deleted.</li>
 *   <li>They leave every other campaign as members do: their characters stay, unclaimed.</li>
 *   <li>Gone with the row (ON DELETE CASCADE): sign-ins, codes, notifications and their settings, journals,
 *       answers. Gone here: what only they could read, that is private notes and rolls.</li>
 *   <li>The table keeps what they wrote for others, without an author (ON DELETE SET NULL): chat, NPCs, quests,
 *       places, sessions, maps. Pages show "Deleted user".</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class AccountDeletionService {

    static final String DELETED_USER = "Deleted user";

    private final UserRepository users;
    private final CampaignRepository campaigns;
    private final CampaignMemberRepository members;
    private final CampaignService campaignService;
    private final CampaignMemberService memberService;
    private final RefreshTokenService refreshTokens;
    private final PasswordEncoder encoder;
    private final EntityManager entityManager;
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public DeletionPreview preview(String username) {
        return preview(campaigns.findByOwner(user(username)));
    }

    @Transactional
    public void delete(String username, String password, Set<String> agreedCampaigns) {
        User user = user(username);
        if (!encoder.matches(password, user.getPasswordHash())) {
            throw new BadRequestException("Your password is incorrect");
        }

        // Locked, so that nobody joins one of them meanwhile. One that becomes theirs meanwhile stops the delete
        // at the end: a campaign can't lose its owner (ON DELETE RESTRICT).
        List<Campaign> owned = campaigns.findByOwner(user).stream()
                .sorted(Comparator.comparing(Campaign::getId))
                .map(campaign -> campaigns.lockById(campaign.getId()).orElse(null))
                .filter(campaign -> campaign != null && campaign.getOwner().getId().equals(user.getId()))
                .toList();
        DeletionPreview preview = preview(owned);
        if (!preview.mustHandOver().isEmpty()) {
            throw new ConflictException("Others play in campaigns you own. Hand these over or delete them first: "
                    + preview.mustHandOver().stream().map(Owned::name).collect(Collectors.joining(", ")));
        }
        if (!preview.willDelete().stream().map(Owned::id).collect(Collectors.toSet()).equals(agreedCampaigns)) {
            throw new ConflictException("Your campaigns have changed. Look at the list again");
        }

        Set<Long> ownedIds = owned.stream().map(Campaign::getId).collect(Collectors.toSet());
        List<Long> joined = new ArrayList<>();
        for (CampaignMember member : members.findMembershipsForUser(user)) {
            Long campaignId = member.getCampaign().getId();
            if (!ownedIds.contains(campaignId)) {
                memberService.removeMember(campaignId, username, user);
                joined.add(campaignId);
            }
        }
        ownedIds.forEach(campaignId -> campaignService.deleteCampaign(campaignId, user));
        // Closes their live connections once this has committed.
        refreshTokens.revokeAll(user);
        entityManager.flush();
        entityManager.clear();

        joined.forEach(campaignId -> forgetName(campaignId, nameOf(user)));
        // Only they could read these. A whisper stays for the other one, until that account goes as well.
        jdbc.update("""
                delete from live_message where author_id = ? and audience = 'AUTHOR'
                    or audience = 'WHISPER' and (author_id = ? and recipient_id is null or recipient_id = ? and author_id is null)
                """, user.getId(), user.getId(), user.getId());
        jdbc.update("delete from login_failure where username_key = ?", username.toLowerCase(Locale.ROOT));
        jdbc.update("delete from app_user where id = ?", user.getId());
    }

    private DeletionPreview preview(List<Campaign> owned) {
        List<Owned> all = owned.stream()
                .map(campaign -> new Owned(campaign.getPublicId(), campaign.getName(),
                        members.findByCampaignOrderByJoinedAtAsc(campaign).size() - 1))
                .sorted(Comparator.comparing(Owned::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new DeletionPreview(
                all.stream().filter(campaign -> campaign.otherMembers() > 0).toList(),
                all.stream().filter(campaign -> campaign.otherMembers() <= 0).toList());
    }

    /**
     * Some lines hold the name as text: "Ana added a rope to the stash." It is left where a member or a character
     * here has the same name, since the line may be about them.
     */
    private void forgetName(Long campaignId, String name) {
        Integer sameName = jdbc.queryForObject("""
                select (select count(*) from campaign_member m join app_user u on u.id = m.user_id
                        where m.campaign_id = ? and case when u.display_name = '' then u.username else u.display_name end = ?)
                     + (select count(*) from player_character where campaign_id = ? and name = ?)
                """, Integer.class, campaignId, name, campaignId, name);
        if (sameName != null && sameName > 0) {
            return;
        }
        jdbc.update("update session_zero set updated_by = ? where campaign_id = ? and updated_by = ?", DELETED_USER, campaignId, name);
        jdbc.update("update deleted_item set deleted_by = ? where campaign_id = ? and deleted_by = ?", DELETED_USER, campaignId, name);
        jdbc.update("update advancement_award set awarded_by = ? where campaign_id = ? and awarded_by = ?", DELETED_USER, campaignId, name);
        String start = name + " ";
        jdbc.update("""
                update loot_log set text = left(? || substr(text, ?), 1000)
                where campaign_id = ? and starts_with(text, ?)
                """, DELETED_USER, name.codePointCount(0, name.length()) + 1, campaignId, start);
        jdbc.update("""
                update live_message set text = ? || substr(text, ?)
                where kind = 'SYSTEM' and starts_with(text, ?)
                    and live_session_id in (select id from live_session where campaign_id = ?)
                """, DELETED_USER, name.codePointCount(0, name.length()) + 1, start, campaignId);
    }

    private User user(String username) {
        return users.findByUsername(username).orElseThrow();
    }

    private static String nameOf(User user) {
        return user.getDisplayName().isBlank() ? user.getUsername() : user.getDisplayName();
    }
}
