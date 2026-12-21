package com.seanfulton.MythKeeper.account;

import java.nio.charset.StandardCharsets;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.auth.security.RefreshCookies;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Account", description = "Take my data with me, or delete my account")
@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
public class AccountController {

    private final AccountExportService exports;

    private final AccountDeletionService deletion;

    private final RefreshCookies cookies;

    @Operation(summary = "Everything about me, as a ZIP: my-data.json, and each campaign I own as a file that can be imported. No uploads")
    @GetMapping("/export")
    @RateLimited(Limit.HEAVY)
    public ResponseEntity<byte[]> export(Authentication authentication) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("mythkeeper-my-data.zip", StandardCharsets.UTF_8).build().toString())
                .body(exports.export(authentication.getName()));
    }

    @Operation(summary = "What deleting my account would do to the campaigns I own")
    @GetMapping("/deletion")
    public DeletionPreview preview(Authentication authentication) {
        return deletion.preview(authentication.getName());
    }

    @Operation(summary = "Delete my account for good. Wrong password 400; 409 while others play in a campaign I own, "
            + "or when campaignIds aren't exactly the ones that would go with it")
    @PostMapping("/delete")
    @RateLimited(Limit.PASSWORD)
    public ResponseEntity<Void> delete(@Valid @RequestBody DeleteAccountRequest request, Authentication authentication) {
        deletion.delete(authentication.getName(), request.password(), request.campaignIds());
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.clear().toString())
                .build();
    }
}
