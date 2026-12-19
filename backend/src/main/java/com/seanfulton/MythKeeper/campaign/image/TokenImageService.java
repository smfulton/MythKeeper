package com.seanfulton.MythKeeper.campaign.image;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.common.storage.ImageInfo;
import com.seanfulton.MythKeeper.common.storage.ImageInspector;
import com.seanfulton.MythKeeper.common.storage.StorageService;
import com.seanfulton.MythKeeper.common.storage.StoredFileCleanup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Stores and deletes the pictures of characters, NPCs and enemy tokens. It doesn't check who may set
 * or see one: the service of whatever has the picture does that first, and only then asks here.
 *
 * A file goes when nothing uses it any more: at once for a character or NPC, and a day later for
 * enemies, because the GM can undo their removal.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TokenImageService {

    /** The page makes pictures smaller before it sends them, so its users don't meet these limits. */
    public static final int MAX_BYTES = 2 * 1024 * 1024;

    public static final int MAX_DIMENSION = 1024;

    static final Duration KEPT_FOR_UNDO = Duration.ofDays(1);

    private final TokenImageRepository repository;

    private final StorageService storage;

    private final ApplicationEventPublisher events;

    private final Clock clock;

    @Transactional
    public TokenImage store(byte[] data, Campaign campaign) {
        if (data == null || data.length == 0) {
            throw new BadRequestException("Choose an image to upload");
        }
        if (data.length > MAX_BYTES) {
            throw new BadRequestException("Token pictures can be at most 2 MB");
        }
        ImageInfo info = ImageInspector.inspect(data);
        if (info.width() > MAX_DIMENSION || info.height() > MAX_DIMENSION) {
            throw new BadRequestException("Token pictures can be at most " + MAX_DIMENSION + " x " + MAX_DIMENSION
                    + " pixels (this one is " + info.width() + " x " + info.height() + ")");
        }

        TokenImage image = new TokenImage();
        image.setCampaign(campaign);
        image.setContentType(info.contentType());
        image.setSizeBytes(data.length);
        // Inside the campaign's folder, which is deleted with the campaign.
        image.setStorageKey("campaigns/" + campaign.getId() + "/tokens/" + UUID.randomUUID() + "." + info.extension());
        storage.store(image.getStorageKey(), data);
        events.publishEvent(StoredFileCleanup.onRollback(image.getStorageKey()));
        return repository.save(image);
    }

    /** {@code image}: what the character, NPC or token has now; {@code wantedId}: what the page asked for. */
    public ImageFile file(TokenImage image, Long wantedId) {
        if (image == null || !Objects.equals(image.getId(), wantedId)) {
            throw new NotFoundException("Image not found");
        }
        return new ImageFile(storage.load(image.getStorageKey()), image.getContentType(), image.getSizeBytes());
    }

    /** Call after a character or NPC let go of its picture, or a map was deleted; null is fine. */
    @Transactional
    public void delete(TokenImage image) {
        lockUnused(image).ifPresent(this::remove);
    }

    /** Call after enemies let go of their picture: it is kept for a while, for the GM's undo. */
    @Transactional
    public void release(TokenImage image) {
        lockUnused(image).ifPresent(unused -> unused.setReleasedAt(clock.instant()));
    }

    /** The picture for an enemy that comes back; null if it had none, or it is gone. */
    @Transactional
    public TokenImage takeBack(Long id, Campaign campaign) {
        if (id == null) {
            return null;
        }
        TokenImage image = repository.lockByIdAndCampaign(id, campaign).orElse(null);
        if (image != null) {
            image.setReleasedAt(null);
        }
        return image;
    }

    /** The pictures of the enemies on a map. */
    public List<TokenImage> onMap(CampaignMap map) {
        return repository.findOnMap(map);
    }

    @Scheduled(cron = "${app.token-images.cleanup-cron:0 40 * * * *}")
    @Transactional
    public void deleteReleased() {
        List<TokenImage> images = repository.lockReleasedBefore(clock.instant().minus(KEPT_FOR_UNDO));
        images.forEach(this::remove);
        if (!images.isEmpty()) {
            log.info("Deleted {} unused token pictures", images.size());
        }
    }

    private Optional<TokenImage> lockUnused(TokenImage image) {
        return image == null ? Optional.empty()
                : repository.lockByIdAndCampaign(image.getId(), image.getCampaign())
                        .filter(locked -> !repository.isUsed(locked));
    }

    private void remove(TokenImage image) {
        repository.delete(image);
        events.publishEvent(StoredFileCleanup.afterCommit(image.getStorageKey()));
    }
}
