package com.seanfulton.MythKeeper.campaign.handout.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.event.HandoutReadersChangedEvent;
import com.seanfulton.MythKeeper.campaign.handout.dto.HandoutResponse;
import com.seanfulton.MythKeeper.campaign.handout.dto.ShowHandoutRequest;
import com.seanfulton.MythKeeper.campaign.handout.entity.Handout;
import com.seanfulton.MythKeeper.campaign.handout.entity.HandoutReader;
import com.seanfulton.MythKeeper.campaign.handout.repository.HandoutRepository;
import com.seanfulton.MythKeeper.campaign.image.ImageFile;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.screen.entity.TableScreen;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.common.publicid.PublicIds;
import com.seanfulton.MythKeeper.common.storage.ImageInfo;
import com.seanfulton.MythKeeper.common.storage.ImageInspector;
import com.seanfulton.MythKeeper.common.storage.StorageService;
import com.seanfulton.MythKeeper.common.storage.StoredFileCleanup;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Handouts. GMs make them, see all of them and decide who has each: everyone, chosen players or nobody.
 * For a player, one they don't have is missing: the same answers, and no event when it changes. They
 * don't learn who else has one either, only that not everyone does.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HandoutService {

    public static final int MAX_TITLE = 100;

    public static final int MAX_BODY = 10_000;

    public static final int MAX_BYTES = 15 * 1024 * 1024;

    /** The page makes pictures smaller before it sends them, so its users don't meet this limit. */
    public static final int MAX_DIMENSION = 4096;

    private final HandoutRepository repository;

    private final CampaignMemberRepository members;

    private final StorageService storage;

    private final ApplicationEventPublisher events;

    private final Clock clock;

    /** Newest first: for a player by when they were shown it, for GMs by when it was made. */
    public List<HandoutResponse> list(CampaignAccess access, User user) {
        Comparator<Handout> byAge = access.isOwnerOrDm()
                ? Comparator.comparing(Handout::getCreatedAt)
                : Comparator.comparing(handout -> handout.shownTo(user).orElseThrow());
        return repository.findWithReaders(access.campaign()).stream()
                .filter(handout -> canRead(handout, access, user))
                .sorted(byAge.thenComparing(Handout::getId).reversed())
                .map(handout -> toResponse(handout, access, user))
                .toList();
    }

    public HandoutResponse get(Long id, CampaignAccess access, User user) {
        return toResponse(requireReadable(id, access, user), access, user);
    }

    public ImageFile image(Long id, String imageId, CampaignAccess access, User user) {
        return picture(requireReadable(id, access, user), imageId);
    }

    /** For callers who know that it may be read. */
    public ImageFile picture(Handout handout, String imageId) {
        if (handout.getImageId() == null || !handout.getImageId().equals(imageId)) {
            throw notFound();
        }
        return new ImageFile(storage.load(handout.getImageKey()), handout.getImageType(), handout.getImageBytes());
    }

    @Transactional
    public HandoutResponse create(String title, String body, byte[] picture, CampaignAccess access) {
        access.requireOwnerOrDm();
        Handout handout = new Handout();
        handout.setCampaign(access.campaign());
        handout.setCreatedAt(clock.instant());
        write(handout, title, body, picture, false);
        repository.saveAndFlush(handout);
        send(LiveEvent.Type.HANDOUTS_CHANGED, handout, gameMasters(membersOf(handout)));
        return toResponse(handout, access, null);
    }

    @Transactional
    public HandoutResponse update(Long id, String title, String body, byte[] picture, boolean removeImage, CampaignAccess access) {
        Handout handout = requireEditable(id, access);
        write(handout, title, body, picture, removeImage);
        repository.saveAndFlush(handout);
        List<CampaignMember> everyone = membersOf(handout);
        send(LiveEvent.Type.HANDOUTS_CHANGED, handout, union(gameMasters(everyone), players(handout, everyone)));
        tellScreen(handout);
        return toResponse(handout, access, null);
    }

    /** Opens it for the players who are new to it; those who lose it find it gone. */
    @Transactional
    public HandoutResponse show(Long id, ShowHandoutRequest request, CampaignAccess access) {
        Handout handout = requireEditable(id, access);
        List<CampaignMember> everyone = membersOf(handout);
        Set<String> before = players(handout, everyone);

        if (request.everyone()) {
            if (handout.getShownToAllAt() == null) {
                handout.setShownToAllAt(clock.instant());
            }
            handout.getReaders().clear();
        } else {
            choose(handout, request.usernames() == null ? Set.of() : request.usernames(), everyone, before);
        }
        repository.saveAndFlush(handout);

        Set<String> added = players(handout, everyone);
        added.removeAll(before);
        events.publishEvent(new HandoutReadersChangedEvent(handout.getCampaign().getId(), handout.getId(), Set.copyOf(added)));
        send(LiveEvent.Type.HANDOUT_SHOWN, handout, added);
        send(LiveEvent.Type.HANDOUTS_CHANGED, handout, union(gameMasters(everyone), before));
        return toResponse(handout, access, null);
    }

    @Transactional
    public void showAgain(Long id, CampaignAccess access) {
        Handout handout = requireEditable(id, access);
        Set<String> players = players(handout, membersOf(handout));
        if (players.isEmpty()) {
            throw new ConflictException("No player has this handout yet");
        }
        send(LiveEvent.Type.HANDOUT_SHOWN, handout, players);
    }

    @Transactional
    public void delete(Long id, CampaignAccess access) {
        Handout handout = requireEditable(id, access);
        List<CampaignMember> everyone = membersOf(handout);
        send(LiveEvent.Type.HANDOUTS_CHANGED, handout, union(gameMasters(everyone), players(handout, everyone)));
        deleteFile(handout);
        repository.delete(handout);
        tellScreen(handout);
    }

    /** It may be on the table screen, which then loads it again. */
    private void tellScreen(Handout handout) {
        Campaign campaign = handout.getCampaign();
        events.publishEvent(LiveDelivery.toUsers(new LiveEvent(LiveEvent.Type.SCREEN_CHANGED, campaign.getPublicId(), null, null),
                Set.of(TableScreen.readerOf(campaign))));
    }

    /** Leaves those who keep it as they are, so they still see when they got it. */
    private void choose(Handout handout, Set<String> usernames, List<CampaignMember> everyone, Set<String> before) {
        Map<String, CampaignMember> players = everyone.stream()
                .filter(member -> member.getRole() == CampaignRole.PLAYER)
                .collect(Collectors.toMap(HandoutService::username, Function.identity()));
        if (!players.keySet().containsAll(usernames)) {
            throw new BadRequestException("Choose players of this campaign");
        }
        Instant shownToAllAt = handout.getShownToAllAt();
        handout.setShownToAllAt(null);
        handout.getReaders().removeIf(reader -> !usernames.contains(username(reader.getMember())));
        Set<String> kept = handout.getReaders().stream().map(reader -> username(reader.getMember())).collect(Collectors.toSet());
        for (String username : usernames) {
            if (!kept.contains(username)) {
                Instant shownAt = shownToAllAt != null && before.contains(username) ? shownToAllAt : clock.instant();
                handout.getReaders().add(new HandoutReader(handout, players.get(username), shownAt));
            }
        }
    }

    private void write(Handout handout, String title, String body, byte[] picture, boolean removeImage) {
        String newTitle = title == null ? "" : title.strip();
        // Forms send line breaks as CRLF.
        String newBody = body == null ? "" : body.replace("\r\n", "\n").strip();
        if (newTitle.isEmpty()) {
            throw new BadRequestException("Title is required");
        }
        if (newTitle.length() > MAX_TITLE) {
            throw new BadRequestException("Title must be " + MAX_TITLE + " characters or fewer");
        }
        if (newBody.length() > MAX_BODY) {
            throw new BadRequestException("Text must be " + MAX_BODY + " characters or fewer");
        }
        boolean hasPicture = picture != null || (handout.getImageId() != null && !removeImage);
        if (newBody.isEmpty() && !hasPicture) {
            throw new BadRequestException("Add a text or a picture");
        }

        handout.setTitle(newTitle);
        handout.setBody(newBody.isEmpty() ? null : newBody);
        if (picture != null) {
            setImage(handout, picture);
        } else if (removeImage) {
            deleteFile(handout);
            handout.setImageId(null);
            handout.setImageKey(null);
            handout.setImageType(null);
            handout.setImageBytes(null);
        }
    }

    private void setImage(Handout handout, byte[] data) {
        if (data.length > MAX_BYTES) {
            throw new BadRequestException("Pictures can be at most 15 MB");
        }
        ImageInfo info = ImageInspector.inspect(data);
        if (info.width() > MAX_DIMENSION || info.height() > MAX_DIMENSION) {
            throw new BadRequestException("Pictures can be at most " + MAX_DIMENSION + " x " + MAX_DIMENSION
                    + " pixels (this one is " + info.width() + " x " + info.height() + ")");
        }
        deleteFile(handout);
        // Inside the campaign's folder, which is deleted with the campaign.
        handout.setImageKey("campaigns/" + handout.getCampaign().getId() + "/handouts/" + UUID.randomUUID() + "." + info.extension());
        handout.setImageId(PublicIds.newId());
        handout.setImageType(info.contentType());
        handout.setImageBytes((long) data.length);
        storage.store(handout.getImageKey(), data);
        events.publishEvent(StoredFileCleanup.onRollback(handout.getImageKey()));
    }

    private void deleteFile(Handout handout) {
        if (handout.getImageKey() != null) {
            events.publishEvent(StoredFileCleanup.afterCommit(handout.getImageKey()));
        }
    }

    private Handout requireEditable(Long id, CampaignAccess access) {
        access.requireOwnerOrDm();
        return repository.lockByIdAndCampaign(id, access.campaign()).orElseThrow(HandoutService::notFound);
    }

    private Handout requireReadable(Long id, CampaignAccess access, User user) {
        return repository.findByIdAndCampaign(id, access.campaign())
                .filter(handout -> canRead(handout, access, user))
                .orElseThrow(HandoutService::notFound);
    }

    private static boolean canRead(Handout handout, CampaignAccess access, User user) {
        return access.isOwnerOrDm() || handout.shownTo(user).isPresent();
    }

    /** One answer for a handout or picture that doesn't exist and one this player wasn't shown. */
    private static NotFoundException notFound() {
        return new NotFoundException("Handout not found");
    }

    private void send(LiveEvent.Type type, Handout handout, Set<String> usernames) {
        if (!usernames.isEmpty()) {
            Campaign campaign = handout.getCampaign();
            events.publishEvent(LiveDelivery.toUsers(LiveEvent.handout(type, campaign.getPublicId(), handout.getPublicId()), usernames));
        }
    }

    private List<CampaignMember> membersOf(Handout handout) {
        return members.findByCampaignOrderByJoinedAtAsc(handout.getCampaign());
    }

    private static Set<String> gameMasters(List<CampaignMember> everyone) {
        return everyone.stream()
                .filter(member -> Visibility.isGameMaster(member.getRole()))
                .map(HandoutService::username)
                .collect(Collectors.toCollection(HashSet::new));
    }

    /** The usernames of the players (not GMs) who have it. */
    private static Set<String> players(Handout handout, List<CampaignMember> everyone) {
        return everyone.stream()
                .filter(member -> member.getRole() == CampaignRole.PLAYER && handout.shownTo(member.getUser()).isPresent())
                .map(HandoutService::username)
                .collect(Collectors.toCollection(HashSet::new));
    }

    private static Set<String> union(Set<String> a, Set<String> b) {
        Set<String> both = new HashSet<>(a);
        both.addAll(b);
        return both;
    }

    private static String username(CampaignMember member) {
        return member.getUser().getUsername();
    }

    /** {@code user} may be null for a GM. */
    private static HandoutResponse toResponse(Handout handout, CampaignAccess access, User user) {
        boolean gm = access.isOwnerOrDm();
        boolean everyone = handout.getShownToAllAt() != null;
        // A player who became a DM keeps the handout, but sees them all now.
        List<HandoutReader> readers = handout.getReaders().stream()
                .filter(reader -> reader.getMember().getRole() == CampaignRole.PLAYER)
                .toList();
        Instant shownAt = !gm ? handout.shownTo(user).orElseThrow()
                : everyone ? handout.getShownToAllAt()
                : readers.stream().map(HandoutReader::getShownAt).min(Comparator.naturalOrder()).orElse(null);
        return new HandoutResponse(
                handout.getPublicId(),
                handout.getCampaign().getPublicId(),
                handout.getTitle(),
                handout.getBody(),
                handout.getImageId(),
                everyone,
                shownAt,
                !gm ? null : readers.stream()
                        .map(reader -> reader.getMember().getUser())
                        .map(reader -> new HandoutResponse.Reader(reader.getUsername(), reader.getDisplayName()))
                        .sorted(Comparator.comparing(HandoutResponse.Reader::username))
                        .toList(),
                gm ? handout.getCreatedAt() : null
        );
    }
}
