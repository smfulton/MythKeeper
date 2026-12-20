package com.seanfulton.MythKeeper.campaign.safety.dto;

import com.seanfulton.MythKeeper.campaign.safety.entity.SafetyKind;
import com.seanfulton.MythKeeper.campaign.safety.entity.SafetyTopic;

/** The same for everyone at the table. There is no author to leave out: none is stored. */
public record SafetyTopicResponse(String id, SafetyKind kind, String text) {

    public static SafetyTopicResponse of(SafetyTopic topic) {
        return new SafetyTopicResponse(topic.getPublicId(), topic.getKind(), topic.getText());
    }
}
