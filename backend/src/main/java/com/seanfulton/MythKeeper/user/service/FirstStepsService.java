package com.seanfulton.MythKeeper.user.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.user.dto.FirstStepsResponse;
import com.seanfulton.MythKeeper.user.dto.FirstStepsResponse.CampaignRef;
import com.seanfulton.MythKeeper.user.dto.FirstStepsResponse.Kind;
import com.seanfulton.MythKeeper.user.dto.FirstStepsResponse.Step;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.FirstStepsRepository;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/** The dashboard's checklist for new people: a GM's when they run a campaign, else a player's. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FirstStepsService {

    private final CampaignMemberRepository memberRepository;
    private final FirstStepsRepository repository;
    private final UserRepository userRepository;

    public FirstStepsResponse get(User user) {
        if (user.isFirstStepsHidden()) {
            return FirstStepsResponse.gone();
        }
        // Nothing can be done in a campaign that is over, and the sample is only for looking around. Newest first.
        List<CampaignMember> memberships = memberRepository.findMembershipsForUser(user).stream()
                .filter(member -> !member.getCampaign().getStatus().isReadOnly() && !member.getCampaign().isSample())
                .toList();
        List<Campaign> run = campaigns(memberships, true);
        List<Campaign> played = campaigns(memberships, false);
        if (!run.isEmpty()) {
            return response(true, run, List.of(
                    new Step(Kind.CREATE_CAMPAIGN, true),
                    new Step(Kind.INVITE_PLAYERS, repository.hasInvited(run, user)),
                    new Step(Kind.ADD_MAP, repository.hasMap(run)),
                    new Step(Kind.RUN_SESSION, repository.hasRolled(user))));
        }
        if (!played.isEmpty()) {
            return response(false, played, playerSteps(played, user));
        }
        return new FirstStepsResponse(false, null, null, List.of());
    }

    @Transactional
    public FirstStepsResponse hide(boolean hidden, User user) {
        user.setFirstStepsHidden(hidden);
        return get(userRepository.save(user));
    }

    private List<Step> playerSteps(List<Campaign> campaigns, User user) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(Kind.JOIN_CAMPAIGN, true));
        // Only for a table that uses it.
        List<Long> ids = campaigns.stream().map(Campaign::getId).toList();
        long written = repository.sessionZeros(ids);
        if (written > 0) {
            steps.add(new Step(Kind.SESSION_ZERO, repository.acceptedSessionZeros(user.getId(), ids) >= written));
        }
        steps.add(new Step(Kind.GET_CHARACTER, repository.hasCharacter(user)));
        steps.add(new Step(Kind.PICK_DICE, user.getDiceStyle() != null));
        steps.add(new Step(Kind.ROLL_DICE, repository.hasRolled(user)));
        return steps;
    }

    private static List<Campaign> campaigns(List<CampaignMember> memberships, boolean gm) {
        return memberships.stream()
                .filter(member -> (member.getRole() != CampaignRole.PLAYER) == gm)
                .map(CampaignMember::getCampaign)
                .toList();
    }

    private static FirstStepsResponse response(boolean gm, List<Campaign> campaigns, List<Step> steps) {
        Campaign newest = campaigns.get(0);
        return new FirstStepsResponse(false, gm, new CampaignRef(newest.getPublicId(), newest.getName()), steps);
    }
}
