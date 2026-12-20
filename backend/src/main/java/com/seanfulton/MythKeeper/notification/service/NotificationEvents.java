package com.seanfulton.MythKeeper.notification.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.event.ChatMessagePostedEvent;
import com.seanfulton.MythKeeper.campaign.event.HandoutReadersChangedEvent;
import com.seanfulton.MythKeeper.campaign.event.MemberJoinedEvent;
import com.seanfulton.MythKeeper.campaign.event.PollOpenedEvent;
import com.seanfulton.MythKeeper.campaign.event.SessionScheduledEvent;
import com.seanfulton.MythKeeper.campaign.event.TurnChangedEvent;
import com.seanfulton.MythKeeper.campaign.handout.repository.HandoutRepository;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessage;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveMessageRepository;
import com.seanfulton.MythKeeper.campaign.map.token.service.CombatService;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.campaign.schedule.entity.ScheduledSession;
import com.seanfulton.MythKeeper.common.mail.Mailer;
import com.seanfulton.MythKeeper.notification.entity.Notification;
import com.seanfulton.MythKeeper.notification.entity.NotificationKind;
import com.seanfulton.MythKeeper.notification.entity.NotificationLevel;
import com.seanfulton.MythKeeper.notification.repository.NotificationPreferences;
import com.seanfulton.MythKeeper.notification.repository.NotificationRepository;
import com.seanfulton.MythKeeper.user.entity.User;

/**
 * Decides who is told when something happens in a campaign. Nobody is told what they did themself, and nobody
 * hears of something they can't see; NotificationReader checks that again whenever one is shown.
 */
@Component
public class NotificationEvents {

    private final NotificationQueue queue;
    private final NotificationRepository repository;
    private final NotificationPreferences preferences;
    private final CampaignRepository campaigns;
    private final CampaignMemberRepository members;
    private final PlayerCharacterRepository characters;
    private final LiveMessageRepository messages;
    private final HandoutRepository handouts;
    private final CombatService combat;
    private final Mailer mailer;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final Duration emailDelay;

    NotificationEvents(
            NotificationQueue queue, NotificationRepository repository, NotificationPreferences preferences,
            CampaignRepository campaigns, CampaignMemberRepository members, PlayerCharacterRepository characters,
            LiveMessageRepository messages, HandoutRepository handouts, CombatService combat, Mailer mailer,
            ApplicationEventPublisher events, Clock clock, @Value("${app.notifications.email-delay:PT5M}") Duration emailDelay) {
        this.queue = queue;
        this.repository = repository;
        this.preferences = preferences;
        this.campaigns = campaigns;
        this.members = members;
        this.characters = characters;
        this.messages = messages;
        this.handouts = handouts;
        this.combat = combat;
        this.mailer = mailer;
        this.events = events;
        this.clock = clock;
        this.emailDelay = emailDelay;
    }

    /** What was said before about this session is out of date, also a reminder. */
    @TransactionalEventListener
    public void on(SessionScheduledEvent event) {
        queue.add(() -> {
            remove(repository.findByScheduledSessionId(event.sessionId()));
            NotificationKind kind = switch (event.change()) {
                case PLANNED -> NotificationKind.SESSION_PLANNED;
                case MOVED -> NotificationKind.SESSION_MOVED;
                case CANCELLED -> NotificationKind.SESSION_CANCELLED;
            };
            tell(kind, everyoneBut(event.byUserId(), event.campaignId()), notification -> {
                if (event.change() == SessionScheduledEvent.Change.CANCELLED) {
                    notification.setCancelledTitle(event.title());
                    notification.setCancelledStartsAt(event.startsAt());
                } else {
                    notification.setScheduledSessionId(event.sessionId());
                }
            });
        });
    }

    @TransactionalEventListener
    public void on(PollOpenedEvent event) {
        queue.add(() -> tell(NotificationKind.POLL_OPENED, everyoneBut(event.byUserId(), event.campaignId()),
                notification -> notification.setSchedulePollId(event.pollId())));
    }

    /** Takes it from those who no longer have the handout, and tells the players who are new to it. */
    @TransactionalEventListener
    public void on(HandoutReadersChangedEvent event) {
        queue.add(() -> handouts.findWithReadersByIdIn(List.of(event.handoutId())).stream().findFirst().ifPresent(handout -> {
            remove(repository.findByHandoutId(event.handoutId()).stream()
                    .filter(notification -> handout.shownTo(notification.getUser()).isEmpty()
                            || event.added().contains(notification.getUser().getUsername()))
                    .toList());
            tell(NotificationKind.HANDOUT_SHOWN,
                    membersOf(event.campaignId()).stream()
                            .filter(member -> member.getRole() == CampaignRole.PLAYER
                                    && event.added().contains(member.getUser().getUsername())
                                    && handout.shownTo(member.getUser()).isPresent())
                            .toList(),
                    notification -> notification.setHandoutId(event.handoutId()));
        }));
    }

    @TransactionalEventListener
    public void on(ChatMessagePostedEvent event) {
        queue.add(() -> messages.findWithLogByIdIn(List.of(event.messageId())).stream().findFirst().ifPresent(message -> {
            List<CampaignMember> readers = membersOf(message.getLiveSession().getCampaign().getId()).stream()
                    .filter(member -> !isSame(member.getUser(), message.getAuthor())
                            && NotificationReader.mayRead(message, member.getUser(), member.getRole()))
                    .toList();
            boolean whisper = message.getAudience() == LiveAudience.WHISPER;
            Set<Long> meant = whisper ? Set.of() : Mentions.in(Objects.requireNonNullElse(message.getText(), ""), people(readers, message));
            tell(whisper ? NotificationKind.WHISPERED : NotificationKind.MENTIONED,
                    readers.stream().filter(member -> whisper || meant.contains(member.getUser().getId())).toList(),
                    notification -> notification.setLiveMessageId(event.messageId()));
        }));
    }

    /** Only the player whose turn it is now has one, and only until it is over. */
    @TransactionalEventListener
    public void on(TurnChangedEvent event) {
        queue.add(() -> {
            CombatService.PlayersTurn turn = combat.playersTurn(event.mapId()).orElse(null);
            // Of this campaign, not this map: what stands elsewhere is over once another map is shown.
            List<Notification> had = repository.findByCampaign_IdAndKind(event.campaignId(), NotificationKind.YOUR_TURN);
            List<Notification> over = had.stream()
                    .filter(notification -> combat.playersTurn(notification.getMapId())
                            .filter(now -> now.tokenId().equals(notification.getTokenId()) && isSame(now.player(), notification.getUser()))
                            .isEmpty())
                    .toList();
            remove(over);
            if (turn == null || had.stream().anyMatch(notification -> !over.contains(notification)
                    && notification.getTokenId().equals(turn.tokenId()))) {
                return;
            }
            tell(NotificationKind.YOUR_TURN,
                    membersOf(event.campaignId()).stream()
                            .filter(member -> member.getRole() == CampaignRole.PLAYER && isSame(member.getUser(), turn.player()))
                            .toList(),
                    notification -> {
                        notification.setMapId(event.mapId());
                        notification.setTokenId(turn.tokenId());
                    });
        });
    }

    @TransactionalEventListener
    public void on(MemberJoinedEvent event) {
        queue.add(() -> {
            List<CampaignMember> everyone = membersOf(event.campaignId());
            if (everyone.stream().anyMatch(member -> member.getUser().getId().equals(event.userId()))) {
                tell(NotificationKind.MEMBER_JOINED,
                        everyone.stream()
                                .filter(member -> Visibility.isGameMaster(member.getRole()) && !member.getUser().getId().equals(event.userId()))
                                .toList(),
                        notification -> notification.setMemberId(event.userId()));
            }
        });
    }

    /** Everyone but those who said they can't come. Within the caller's transaction. */
    void remind(ScheduledSession session, Set<Long> notComing) {
        tell(NotificationKind.SESSION_REMINDER,
                membersOf(session.getCampaign().getId()).stream()
                        .filter(member -> !notComing.contains(member.getUser().getId()))
                        .toList(),
                notification -> notification.setScheduledSessionId(session.getId()));
    }

    private void tell(NotificationKind kind, List<CampaignMember> whom, Consumer<Notification> about) {
        Instant now = clock.instant();
        List<Notification> created = new ArrayList<>();
        for (CampaignMember member : whom) {
            User user = member.getUser();
            NotificationLevel level = preferences.of(user.getId()).get(kind.getCategory());
            if (level == NotificationLevel.OFF) {
                continue;
            }
            Notification notification = new Notification();
            notification.setCampaign(member.getCampaign());
            notification.setUser(user);
            notification.setKind(kind);
            notification.setCreatedAt(now);
            about.accept(notification);
            if (level == NotificationLevel.EMAIL && user.getEmailConfirmedAt() != null && mailer.isEnabled()) {
                notification.setEmailDueAt(now.plus(emailDelay));
            }
            created.add(notification);
        }
        repository.saveAll(created);
        changed(created);
    }

    private void remove(List<Notification> notifications) {
        repository.deleteAllInBatch(notifications);
        changed(notifications);
    }

    private void changed(Collection<Notification> notifications) {
        if (!notifications.isEmpty()) {
            events.publishEvent(new NotificationsChanged(notifications.stream()
                    .map(notification -> notification.getUser().getUsername())
                    .collect(Collectors.toSet())));
        }
    }

    private List<CampaignMember> everyoneBut(Long userId, Long campaignId) {
        return membersOf(campaignId).stream().filter(member -> !member.getUser().getId().equals(userId)).toList();
    }

    private List<CampaignMember> membersOf(Long campaignId) {
        return campaigns.findById(campaignId).map(members::findByCampaignOrderByJoinedAtAsc).orElse(List.of());
    }

    private List<Mentions.Person> people(List<CampaignMember> readers, LiveMessage message) {
        Campaign campaign = message.getLiveSession().getCampaign();
        List<PlayerCharacter> played = characters.findByCampaignOrderByNameAsc(campaign).stream()
                .filter(character -> character.getOwner() != null)
                .toList();
        return readers.stream()
                .map(member -> {
                    Set<String> names = new HashSet<>(Set.of(member.getUser().getUsername()));
                    names.add(NotificationReader.name(member.getUser()));
                    played.stream()
                            .filter(character -> isSame(character.getOwner(), member.getUser()))
                            .forEach(character -> names.add(character.getName()));
                    return new Mentions.Person(member.getUser().getId(), Visibility.isGameMaster(member.getRole()), names);
                })
                .toList();
    }

    private static boolean isSame(User one, User other) {
        return one != null && other != null && one.getId().equals(other.getId());
    }
}
