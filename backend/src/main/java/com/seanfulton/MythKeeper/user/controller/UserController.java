package com.seanfulton.MythKeeper.user.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.auth.security.RefreshCookies;
import com.seanfulton.MythKeeper.campaign.character.dto.PlayerCharacterResponse;
import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;
import com.seanfulton.MythKeeper.user.dto.ChangePasswordRequest;
import com.seanfulton.MythKeeper.user.dto.DiceSkin;
import com.seanfulton.MythKeeper.user.dto.FirstStepsResponse;
import com.seanfulton.MythKeeper.user.dto.HideFirstStepsRequest;
import com.seanfulton.MythKeeper.user.dto.UpdateProfileRequest;
import com.seanfulton.MythKeeper.user.dto.UserResponse;
import com.seanfulton.MythKeeper.user.dto.UserSummaryResponse;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.FirstStepsService;
import com.seanfulton.MythKeeper.user.service.UserService;
import com.seanfulton.MythKeeper.user.service.UserSummaryService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

@Tag(name = "Users", description = "The signed-in user")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    private final UserSummaryService summaryService;

    private final PlayerCharacterService characterService;

    private final FirstStepsService firstStepsService;

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser(Authentication authentication) {
        return ResponseEntity.ok(
                userService.getUserByUsername(authentication.getName())
        );
    }

    @Operation(summary = "Change my display name and time zone")
    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(userService.updateProfile(authentication.getName(), request));
    }

    @Operation(summary = "Choose how my dice look on a table screen")
    @PutMapping("/me/dice")
    public ResponseEntity<UserResponse> changeDice(@Valid @RequestBody DiceSkin request, Authentication authentication) {
        return ResponseEntity.ok(userService.changeDice(authentication.getName(), request));
    }

    @Operation(summary = "Change my password (needs the current one; a wrong one is 400). Signs out every other device")
    @PutMapping("/me/password")
    @RateLimited(Limit.PASSWORD)
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken,
            Authentication authentication
    ) {
        // Signs out every other device; this one stays signed in (its cookie names the sign-in).
        userService.changePassword(authentication.getName(), request, refreshToken);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Dashboard counts: campaigns, own characters, visible sessions and active quests")
    @GetMapping("/me/summary")
    public ResponseEntity<UserSummaryResponse> getSummary(Authentication authentication) {
        return ResponseEntity.ok(summaryService.getSummary(currentUser(authentication)));
    }

    @Operation(summary = "The checklist for new people, with what is done so far")
    @GetMapping("/me/first-steps")
    public FirstStepsResponse getFirstSteps(Authentication authentication) {
        return firstStepsService.get(currentUser(authentication));
    }

    @Operation(summary = "Skip or finish the checklist, or bring it back")
    @PutMapping("/me/first-steps")
    public FirstStepsResponse hideFirstSteps(@Valid @RequestBody HideFirstStepsRequest request, Authentication authentication) {
        return firstStepsService.hide(request.hidden(), currentUser(authentication));
    }

    @Operation(summary = "My characters across every campaign I belong to")
    @GetMapping("/me/characters")
    public ResponseEntity<List<PlayerCharacterResponse>> getMyCharacters(Authentication authentication) {
        return ResponseEntity.ok(characterService.getCharactersForUser(currentUser(authentication)));
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
