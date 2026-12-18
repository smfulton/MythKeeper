package com.seanfulton.MythKeeper.campaign.character.sheet.engine;

import com.seanfulton.MythKeeper.common.exception.BadRequestException;

/** A template can't be used; the message says what to fix. */
public class InvalidTemplateException extends BadRequestException {

    public InvalidTemplateException(String message) {
        super(message);
    }
}
