package com.seanfulton.MythKeeper.campaign.backup;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.service.CampaignService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Export & backup", description = "A campaign as a JSON file, and a new campaign from one")
@RestController
@RequestMapping("/api/v1/campaigns")
@RequiredArgsConstructor
public class CampaignBackupController {

    private final CampaignBackupService service;

    private final CampaignService campaignService;

    private final UserService userService;

    @Operation(summary = "The campaign as a file: settings, locations, NPCs, quests, session log, characters and sheets, "
            + "lines and veils, currencies. GM notes included (OWNER/DM). No members, uploads, loot, schedule or journals")
    @GetMapping("/{campaignId}/export")
    @RateLimited(Limit.HEAVY)
    public ResponseEntity<CampaignBackup> export(@PathVariable @PublicId(Campaign.class) Long campaignId, Authentication authentication) {
        User user = userService.getUserEntityByUsername(authentication.getName());
        CampaignBackup backup = service.export(campaignService.getAccess(campaignId, user));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(fileName(backup.campaign().name()), StandardCharsets.UTF_8).build().toString())
                .body(backup);
    }

    @Operation(summary = "A new campaign of mine from an exported file. Its characters are nobody's until claimed")
    @PostMapping("/import")
    @RateLimited(Limit.HEAVY)
    @ResponseStatus(HttpStatus.CREATED)
    public CampaignResponse importBackup(@Valid @RequestBody CampaignBackup backup, Authentication authentication) {
        return service.importBackup(backup, userService.getUserEntityByUsername(authentication.getName()));
    }

    /** "The Hollow King" → "the-hollow-king.mythkeeper.json". */
    public static String fileName(String name) {
        String slug = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return (slug.isEmpty() ? "campaign" : slug.substring(0, Math.min(slug.length(), 60))) + ".mythkeeper.json";
    }
}
