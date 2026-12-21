package com.seanfulton.MythKeeper.legal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Who runs this MythKeeper, for its terms and privacy policy. Each install sets its own (app.legal.*), so the
 * pages need no rebuild; what isn't set is null, and the pages say so.
 */
@Tag(name = "Legal", description = "Who runs this site, for the legal pages")
@RestController
@RequestMapping("/api/v1/legal")
// Read before signing up: no JWT needed.
@SecurityRequirements
public class LegalController {

    private final LegalInfo info;

    public LegalController(
            @Value("${app.legal.operator:}") String operator,
            @Value("${app.legal.contact:}") String contact,
            @Value("${app.legal.jurisdiction:}") String jurisdiction
    ) {
        this.info = new LegalInfo(blankToNull(operator), blankToNull(contact), blankToNull(jurisdiction));
    }

    @Operation(summary = "Who runs this site, how to reach them, and whose law applies; null where the operator hasn't said")
    @GetMapping
    public LegalInfo info() {
        return info;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /** All three are plain text from the operator. */
    public record LegalInfo(String operator, String contact, String jurisdiction) {
    }
}
