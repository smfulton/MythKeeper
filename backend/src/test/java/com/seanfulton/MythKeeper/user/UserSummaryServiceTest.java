package com.seanfulton.MythKeeper.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.quest.entity.QuestStatus;
import com.seanfulton.MythKeeper.campaign.quest.repository.QuestRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.schedule.repository.SchedulePollRepository;
import com.seanfulton.MythKeeper.campaign.schedule.repository.ScheduledSessionAnswerRepository;
import com.seanfulton.MythKeeper.campaign.schedule.repository.ScheduledSessionRepository;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.user.dto.UserSummaryResponse;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserSummaryService;

@ExtendWith(MockitoExtension.class)
class UserSummaryServiceTest {

    private static final Set<CampaignRole> GM_ROLES = Set.of(CampaignRole.OWNER, CampaignRole.DM);

    @Mock
    private CampaignMemberRepository memberRepository;

    @Mock
    private PlayerCharacterRepository characterRepository;

    @Mock
    private GameSessionRepository sessionRepository;

    @Mock
    private QuestRepository questRepository;

    @Mock
    private ScheduledSessionRepository scheduledSessionRepository;

    @Mock
    private ScheduledSessionAnswerRepository answerRepository;

    @Mock
    private SchedulePollRepository pollRepository;

    @Spy
    private Clock clock = Clock.systemUTC();

    @InjectMocks
    private UserSummaryService service;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setUsername("pip");
    }

    @Test
    void summary_countsCampaignsCharactersAndVisibleContent() {
        Campaign a = campaign(10L);
        Campaign b = campaign(11L);
        when(memberRepository.findMembershipsForUser(user))
                .thenReturn(List.of(member(a, CampaignRole.PLAYER), member(b, CampaignRole.DM)));
        when(characterRepository.countByOwnerAndCampaignIn(user, List.of(a, b))).thenReturn(3L);
        when(sessionRepository.countVisibleToUser(user, Visibility.PUBLIC, GM_ROLES)).thenReturn(7L);
        when(characterRepository.findCampaignsToPickIn(user)).thenReturn(List.of(a));
        when(questRepository.countVisibleToUserByStatus(user, QuestStatus.ACTIVE, Visibility.PUBLIC, GM_ROLES))
                .thenReturn(4L);

        UserSummaryResponse summary = service.getSummary(user);

        assertEquals(2, summary.getCampaigns());
        assertEquals(3, summary.getCharacters());
        assertEquals(7, summary.getSessions());
        assertEquals(4, summary.getActiveQuests());
        assertEquals("p10", summary.getCharactersToPick().get(0).campaignId());
    }

    @Test
    void summary_withNoCampaigns_isAllZero_andSkipsCharacterQuery() {
        when(memberRepository.findMembershipsForUser(user)).thenReturn(List.of());
        when(sessionRepository.countVisibleToUser(eq(user), eq(Visibility.PUBLIC), anyCollection())).thenReturn(0L);
        when(questRepository.countVisibleToUserByStatus(eq(user), eq(QuestStatus.ACTIVE), eq(Visibility.PUBLIC), anyCollection()))
                .thenReturn(0L);

        UserSummaryResponse summary = service.getSummary(user);

        assertEquals(0, summary.getCampaigns());
        assertEquals(0, summary.getCharacters());
        verify(characterRepository, never()).countByOwnerAndCampaignIn(any(), any());
    }

    private static Campaign campaign(Long id) {
        Campaign campaign = new Campaign();
        campaign.setId(id);
        campaign.setPublicId("p" + id);
        return campaign;
    }

    private CampaignMember member(Campaign campaign, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setCampaign(campaign);
        member.setUser(user);
        member.setRole(role);
        return member;
    }
}
