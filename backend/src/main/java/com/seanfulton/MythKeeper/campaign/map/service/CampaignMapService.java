package com.seanfulton.MythKeeper.campaign.map.service;

import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.image.TokenImage;
import com.seanfulton.MythKeeper.campaign.image.TokenImageService;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.repository.LocationRepository;
import com.seanfulton.MythKeeper.campaign.map.dto.CampaignMapResponse;
import com.seanfulton.MythKeeper.campaign.map.dto.MapGrid;
import com.seanfulton.MythKeeper.campaign.map.dto.UpdateCampaignMapRequest;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.fog.MapFog;
import com.seanfulton.MythKeeper.campaign.map.repository.CampaignMapRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.common.storage.ImageInfo;
import com.seanfulton.MythKeeper.common.storage.ImageInspector;
import com.seanfulton.MythKeeper.common.storage.StorageService;
import com.seanfulton.MythKeeper.common.storage.StoredFileCleanup;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Map images for the tabletop. Only the owner and DMs manage them. Players never list maps;
 * they may open one only while it is shown in the running live session, so a GM can
 * prepare maps without spoiling them. The picture is always the whole one: what the fog of war hides
 * of it is covered only by the player's page.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignMapService {

    public static final long MAX_BYTES = 15L * 1024 * 1024;

    public static final int MAX_DIMENSION = 8192;

    public static final int MAX_NAME = 100;

    private final CampaignMapRepository mapRepository;

    private final LocationRepository locationRepository;

    private final StorageService storage;

    private final ApplicationEventPublisher events;

    private final LiveSessionService liveSessionService;

    private final TokenImageService tokenImages;

    public List<CampaignMapResponse> list(CampaignAccess access) {
        if (!access.isOwnerOrDm()) {
            return List.of();
        }
        return mapRepository.findByCampaignOrderByNameAsc(access.campaign()).stream()
                .map(CampaignMapService::toResponse)
                .toList();
    }

    public CampaignMapResponse get(Long mapId, CampaignAccess access) {
        return toResponse(requireVisible(mapId, access));
    }

    /** The picture and its type, for members who may see the map. */
    public MapImage image(Long mapId, CampaignAccess access) {
        CampaignMap map = requireVisible(mapId, access);
        return new MapImage(storage.load(map.getStorageKey()), map.getContentType(), map.getSizeBytes());
    }

    public record MapImage(Resource resource, String contentType, long sizeBytes) {}

    @Transactional
    public CampaignMapResponse upload(byte[] data, String originalFilename, String name, Long locationId,
                                      CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        if (data == null || data.length == 0) {
            throw new BadRequestException("Choose an image to upload");
        }
        if (data.length > MAX_BYTES) {
            throw new BadRequestException("Maps can be at most 15 MB");
        }
        ImageInfo info = ImageInspector.inspect(data);
        if (info.width() > MAX_DIMENSION || info.height() > MAX_DIMENSION) {
            throw new BadRequestException("Maps can be at most " + MAX_DIMENSION + " × " + MAX_DIMENSION
                    + " pixels (this one is " + info.width() + " × " + info.height() + ")");
        }

        Campaign campaign = access.campaign();
        CampaignMap map = new CampaignMap();
        map.setCampaign(campaign);
        map.setName(mapName(name, originalFilename));
        map.setLocation(location(locationId, campaign));
        map.setContentType(info.contentType());
        map.setSizeBytes(data.length);
        map.setWidth(info.width());
        map.setHeight(info.height());
        map.setCreatedBy(user);
        map.setStorageKey(folder(campaign) + UUID.randomUUID() + "." + info.extension());

        storage.store(map.getStorageKey(), data);
        // If saving the row fails, don't leave the file behind.
        events.publishEvent(StoredFileCleanup.onRollback(map.getStorageKey()));

        return toResponse(mapRepository.save(map));
    }

    @Transactional
    public CampaignMapResponse update(Long mapId, UpdateCampaignMapRequest request, CampaignAccess access) {
        access.requireOwnerOrDm();
        CampaignMap map = find(mapId, access.campaign());
        map.setName(request.name().strip());
        map.setLocation(location(request.locationId(), access.campaign()));
        return toResponse(mapRepository.saveAndFlush(map));
    }

    /** Sets the map's grid, or takes it away with null. */
    @Transactional
    public CampaignMapResponse setGrid(Long mapId, MapGrid grid, CampaignAccess access) {
        access.requireOwnerOrDm();
        CampaignMap map = find(mapId, access.campaign());
        if (grid == null) {
            map.setGridCell(null);
        } else {
            grid.applyTo(map);
        }
        CampaignMap saved = mapRepository.saveAndFlush(map);
        liveSessionService.mapChanged(saved);
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long mapId, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        // Locked, so no enemy gets a picture while the map goes.
        CampaignMap map = mapRepository.lockByIdAndCampaign(mapId, access.campaign())
                .orElseThrow(() -> new NotFoundException("Map not found"));
        List<TokenImage> enemyImages = tokenImages.onMap(map);
        liveSessionService.mapDeleted(map, user);
        mapRepository.delete(map);
        mapRepository.flush(); // the database removes its tokens with it
        enemyImages.forEach(tokenImages::delete);
        events.publishEvent(StoredFileCleanup.afterCommit(map.getStorageKey()));
    }

    /** The storage folder of a campaign's maps; deleting the campaign deletes {@code campaigns/{id}/}. */
    public static String folder(Campaign campaign) {
        return "campaigns/" + campaign.getId() + "/maps/";
    }

    private CampaignMap requireVisible(Long mapId, CampaignAccess access) {
        CampaignMap map = find(mapId, access.campaign());
        if (!access.isOwnerOrDm() && !liveSessionService.isShownToTable(access.campaign(), map.getId())) {
            // Same answer as a missing map, so players can't probe which maps exist.
            throw new NotFoundException("Map not found");
        }
        return map;
    }

    private CampaignMap find(Long mapId, Campaign campaign) {
        return mapRepository.findByIdAndCampaign(mapId, campaign)
                .orElseThrow(() -> new NotFoundException("Map not found"));
    }

    private Location location(Long locationId, Campaign campaign) {
        if (locationId == null) {
            return null;
        }
        return locationRepository.findByIdAndCampaign(locationId, campaign)
                .orElseThrow(() -> new BadRequestException("Location not found in this campaign: " + locationId));
    }

    /** The typed name, or the file name without its extension, or "Map". */
    static String mapName(String name, String originalFilename) {
        String chosen = name == null ? "" : name.strip();
        if (chosen.isEmpty() && originalFilename != null) {
            String file = originalFilename.replace('\\', '/');
            file = file.substring(file.lastIndexOf('/') + 1);
            int dot = file.lastIndexOf('.');
            chosen = (dot >= 0 ? file.substring(0, dot) : file).replace('_', ' ').replace('-', ' ').strip();
        }
        if (chosen.isEmpty()) {
            chosen = "Map";
        }
        if (chosen.length() > MAX_NAME) {
            if (name != null && !name.isBlank()) {
                throw new BadRequestException("Name must be " + MAX_NAME + " characters or fewer");
            }
            chosen = chosen.substring(0, MAX_NAME).strip();
        }
        return chosen;
    }

    static CampaignMapResponse toResponse(CampaignMap map) {
        Location location = map.getLocation();
        User createdBy = map.getCreatedBy();
        return new CampaignMapResponse(
                map.getPublicId(),
                map.getCampaign().getPublicId(),
                map.getName(),
                map.getContentType(),
                map.getSizeBytes(),
                map.getWidth(),
                map.getHeight(),
                location == null ? null : location.getPublicId(),
                location == null ? null : location.getName(),
                createdBy == null ? null : (createdBy.getDisplayName() != null ? createdBy.getDisplayName() : createdBy.getUsername()),
                MapGrid.of(map),
                MapFog.of(map),
                map.getCreatedAt(),
                map.getUpdatedAt()
        );
    }
}
