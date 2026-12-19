package com.seanfulton.MythKeeper.campaign.character.sheet.dto;

import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.NotNull;

public record ChangeTemplateRequest(
        @NotNull(message = "The template is required") @PublicId(SheetTemplate.class) Long templateId
) {}
