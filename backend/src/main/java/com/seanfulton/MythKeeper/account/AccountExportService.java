package com.seanfulton.MythKeeper.account;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.backup.CampaignBackup;
import com.seanfulton.MythKeeper.campaign.backup.CampaignBackupController;
import com.seanfulton.MythKeeper.campaign.backup.CampaignBackupService;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/**
 * Everything about one person, for them to keep: my-data.json, and the campaigns they own as the files the campaign
 * export makes. Only what is theirs: other people's words, and secrets such as password hashes, are left out.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountExportService {

    private final UserRepository users;
    private final CampaignRepository campaigns;
    private final CampaignMemberRepository members;
    private final CampaignService campaignService;
    private final CampaignBackupService backups;
    private final PlayerCharacterRepository characters;
    private final JdbcTemplate jdbc;
    private final JsonMapper mapper;
    private final Clock clock;

    /** In the campaign file's shape. */
    private record MyCharacter(String campaign, CampaignBackup.Hero character) {}

    public byte[] export(String username) {
        User user = users.findByUsername(username).orElseThrow();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            add(zip, "my-data.json", mine(user));
            int number = 1;
            for (Campaign campaign : campaigns.findByOwner(user)) {
                // Numbered: two campaigns may have the same name.
                add(zip, "campaigns/" + number++ + "-" + CampaignBackupController.fileName(campaign.getName()),
                        backups.export(campaignService.getAccess(campaign.getId(), user)));
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return bytes.toByteArray();
    }

    private void add(ZipOutputStream zip, String name, Object content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(content));
        zip.closeEntry();
    }

    private Map<String, Object> mine(User user) {
        Long id = user.getId();
        List<Campaign> joined = members.findMembershipsForUser(user).stream().map(CampaignMember::getCampaign).toList();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("exportedAt", clock.instant());
        data.put("account", jdbc.queryForMap("""
                select username, display_name as "displayName", email, email_confirmed_at as "emailConfirmedAt",
                    time_zone as "timeZone", dice_style as "diceStyle", dice_color as "diceColor", dice_numbers as "diceNumbers",
                    first_steps_hidden as "firstStepsHidden", created_at as "createdAt"
                from app_user where id = ?""", id));
        data.put("signedInDevices", jdbc.queryForList("""
                select device, signed_in_at as "signedInAt", created_at as "lastSeenAt"
                from refresh_token where user_id = ? and revoked_at is null and expires_at > now() order by created_at desc""", id));
        data.put("notificationSettings", jdbc.queryForList(
                "select category, level from notification_preference where user_id = ? order by category", id));
        data.put("campaigns", jdbc.queryForList("""
                select c.name, m.role, m.joined_at as "joinedAt"
                from campaign_member m join campaign c on c.id = m.campaign_id where m.user_id = ? order by m.joined_at""", id));
        data.put("characters", joined.isEmpty() ? List.of() : characters.findByOwnerAndCampaignInOrderByNameAsc(user, joined).stream()
                .map(character -> new MyCharacter(character.getCampaign().getName(), CampaignBackupService.hero(character)))
                .toList());
        data.put("journal", jdbc.queryForList("""
                select c.name as campaign, j.title, j.body, j.shared, j.created_at as "createdAt", j.updated_at as "updatedAt"
                from journal_entry j join campaign c on c.id = j.campaign_id where j.author_id = ? order by j.created_at""", id));
        data.put("mapDrawings", jdbc.queryForList("""
                select c.name as campaign, d.color, d.state as "drawing", d.created_at as "createdAt"
                from map_drawing d join campaign_map m on m.id = d.map_id join campaign c on c.id = m.campaign_id
                where d.author_id = ? and d.state is not null order by d.id""", id));
        data.put("sessionAnswers", jdbc.queryForList("""
                select c.name as campaign, s.title, s.starts_at as "startsAt", a.answer
                from scheduled_session_answer a join scheduled_session s on s.id = a.session_id join campaign c on c.id = a.campaign_id
                where a.user_id = ? order by s.starts_at""", id));
        data.put("dateAnswers", jdbc.queryForList("""
                select c.name as campaign, p.title, o.starts_at as "startsAt", v.answer
                from schedule_poll_vote v join schedule_poll_option o on o.id = v.option_id
                    join schedule_poll p on p.id = o.poll_id join campaign c on c.id = v.campaign_id
                where v.user_id = ? order by o.starts_at""", id));
        data.put("messages", jdbc.queryForList("""
                select c.name as campaign, m.created_at as "at", m.kind, m.audience, m.speaker_name as "spokenAs", m.text,
                    m.roll_expression as "roll", m.roll_total as "rollTotal"
                from live_message m join live_session l on l.id = m.live_session_id join campaign c on c.id = l.campaign_id
                where m.author_id = ? order by m.id""", id));
        return data;
    }
}
