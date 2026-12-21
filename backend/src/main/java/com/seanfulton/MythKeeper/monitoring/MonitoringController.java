package com.seanfulton.MythKeeper.monitoring;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;
import com.seanfulton.MythKeeper.monitoring.dto.BrowserErrorRequest;
import com.seanfulton.MythKeeper.monitoring.dto.ErrorGroupResponse;
import com.seanfulton.MythKeeper.monitoring.dto.ServerStatusResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Monitoring", description = "Errors and the state of the server, for whoever runs it (app.admin.usernames). 404 for everyone else")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
class MonitoringController {

    private final AdminAccess admins;
    private final ErrorLog errors;
    private final ServerStatusService statusService;

    @Operation(summary = "The web app reports an error in it (no sign-in needed; who it was isn't kept)", description = "Answers with the code to show")
    @PostMapping("/client-errors")
    @ResponseStatus(HttpStatus.CREATED)
    @RateLimited(Limit.CLIENT_ERROR)
    Map<String, String> report(@Valid @RequestBody BrowserErrorRequest request) {
        String code = ErrorLog.newCode();
        errors.browser(request.type(), request.message(), request.stack(), request.page(), code);
        return Map.of("code", ErrorLog.shown(code));
    }

    @Operation(summary = "Whether I may see the status page")
    @GetMapping("/users/me/admin")
    Map<String, Boolean> amIAdmin(Authentication authentication) {
        return Map.of("admin", admins.isAdmin(authentication.getName()));
    }

    @Operation(summary = "How the server, its database and its file storage are doing")
    @GetMapping("/admin/status")
    ServerStatusResponse status(Authentication authentication) {
        admins.require(authentication.getName());
        return statusService.status();
    }

    @Operation(summary = "Whether the mail server lets us in; sends nothing. Up to 10 seconds when it doesn't answer")
    @GetMapping("/admin/status/email")
    ServerStatusResponse.Email email(Authentication authentication) {
        admins.require(authentication.getName());
        return statusService.email();
    }

    @Operation(summary = "The kinds of error of the last 30 days, the latest first (at most 100)")
    @GetMapping("/admin/errors")
    List<ErrorGroupResponse> recent(Authentication authentication) {
        admins.require(authentication.getName());
        return errors.recent();
    }

    @Operation(summary = "The error behind a code that someone was shown")
    @GetMapping("/admin/errors/by-code/{code}")
    ErrorLog.Found byCode(@PathVariable String code, Authentication authentication) {
        admins.require(authentication.getName());
        return errors.byCode(code).orElseThrow(() -> new NotFoundException("No error with that code in the last 30 days"));
    }

    @Operation(summary = "Forget one kind of error; it comes back if it happens again")
    @DeleteMapping("/admin/errors/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id, Authentication authentication) {
        admins.require(authentication.getName());
        errors.delete(id);
    }
}
