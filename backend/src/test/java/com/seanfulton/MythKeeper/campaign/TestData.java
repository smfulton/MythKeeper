package com.seanfulton.MythKeeper.campaign;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.user.entity.User;

/** Small builders shared by the campaign unit tests. */
final class TestData {

    private TestData() {}

    static User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setDisplayName(username.toUpperCase());
        return user;
    }

    static Campaign campaign(Long id, User owner) {
        Campaign campaign = new Campaign();
        campaign.setId(id);
        campaign.setPublicId("p" + campaign.getId());
        campaign.setName("Curse of the Crow");
        campaign.setOwner(owner);
        return campaign;
    }

    static CampaignMember member(Campaign campaign, User user, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setCampaign(campaign);
        member.setUser(user);
        member.setRole(role);
        return member;
    }
}
