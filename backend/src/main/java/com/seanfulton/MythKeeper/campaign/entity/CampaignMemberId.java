package com.seanfulton.MythKeeper.campaign.entity;

import java.io.Serializable;

import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class CampaignMemberId implements Serializable {

    private Long campaignId;

    private Long userId;
}