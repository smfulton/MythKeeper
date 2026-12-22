package com.seanfulton.MythKeeper.campaign.map.fog;

import java.util.Map;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.map.drawing.MapDrawingResponse;
import com.seanfulton.MythKeeper.campaign.map.drawing.MapDrawingService;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.repository.CampaignMapRepository;
import com.seanfulton.MythKeeper.campaign.map.token.service.MapTokenService;
import com.seanfulton.MythKeeper.campaign.map.token.service.TokenSight;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Fog of war. While a map's fog is on, players see only what a GM revealed by hand; the GMs see
 * everything. It starts with the whole map hidden, and turning it off keeps what was revealed.
 *
 * Tokens in the fog, and everything that would tell of them, stay on the server ({@link TokenSight}).
 * The picture does not: a player's page gets the whole file and covers it.
 */
@Service
@RequiredArgsConstructor
public class MapFogService {

    private final CampaignMapRepository mapRepository;
    private final MapTokenService tokenService;
    private final MapDrawingService drawingService;
    private final LiveSessionService liveSessionService;

    @Transactional
    public MapFog set(Long mapId, SetFogRequest request, CampaignAccess access) {
        return change(mapId, access, map -> map.setFogEnabled(request.enabled()));
    }

    @Transactional
    public MapFog fill(Long mapId, FillFogRequest request, CampaignAccess access) {
        return changeMask(mapId, access, mask -> mask.fill(request.reveal()));
    }

    @Transactional
    public MapFog paint(Long mapId, PaintFogRequest request, CampaignAccess access) {
        return changeMask(mapId, access, mask -> {
            switch (request.shape()) {
                case RECTANGLE -> {
                    if (request.points().size() != 2) {
                        throw new BadRequestException("A rectangle has two corners");
                    }
                    mask.rectangle(request.points().get(0), request.points().get(1), request.reveal());
                }
                case BRUSH -> {
                    if (request.radius() == null) {
                        throw new BadRequestException("A brush needs a radius");
                    }
                    mask.brush(request.points(), request.radius(), request.reveal());
                }
            }
        });
    }

    private MapFog changeMask(Long mapId, CampaignAccess access, Consumer<FogMask> change) {
        return change(mapId, access, map -> {
            if (!map.isFogEnabled()) {
                throw new ConflictException("Turn the fog on first");
            }
            FogMask mask = FogMask.of(map);
            change.accept(mask);
            mask.applyTo(map);
        });
    }

    /** One change at a time: holds the map row, as moving a token does, until the transaction ends. */
    private MapFog change(Long mapId, CampaignAccess access, Consumer<CampaignMap> change) {
        access.requireOwnerOrDm();
        CampaignMap map = mapRepository.lockByIdAndCampaign(mapId, access.campaign())
                .orElseThrow(() -> new NotFoundException("Map not found"));
        Map<Long, TokenSight> before = tokenService.sights(map);
        Map<Long, MapDrawingResponse> drawn = drawingService.inTheLight(map);
        change.accept(map);
        map.setFogVersion(map.getFogVersion() + 1);
        CampaignMap saved = mapRepository.save(map);
        MapFog fog = MapFog.of(saved);
        liveSessionService.fogChanged(saved, fog);
        tokenService.sightsChanged(saved, before);
        drawingService.fogChanged(saved, drawn);
        return fog;
    }
}
