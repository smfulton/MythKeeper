package com.seanfulton.MythKeeper.campaign.screen.controller;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.image.ImageFile;
import com.seanfulton.MythKeeper.campaign.image.TokenImage;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.service.CampaignMapService.MapImage;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.campaign.screen.dto.ScreenStateResponse;
import com.seanfulton.MythKeeper.campaign.screen.service.ScreenCode;
import com.seanfulton.MythKeeper.campaign.screen.service.TableScreenService;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

/**
 * What the table screen reads, without signing in: "Authorization: Screen CODE". The code is never in an address,
 * so it doesn't end up in logs.
 */
@Tag(name = "Screen", description = "What a table screen shows, for whoever has its link (watch only)")
@RestController
@RequestMapping("/api/v1/screen")
@RequiredArgsConstructor
public class ScreenController {

    private final TableScreenService screenService;

    @Operation(summary = "Everything the screen shows now; 401 when the link doesn't work any more")
    @GetMapping
    public ScreenStateResponse state(@RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return screenService.state(ScreenCode.from(authorization));
    }

    @GetMapping("/maps/{mapId}/image")
    public ResponseEntity<Resource> mapImage(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable @PublicId(CampaignMap.class) Long mapId
    ) {
        MapImage image = screenService.mapImage(ScreenCode.from(authorization), mapId);
        return new ImageFile(image.resource(), image.contentType(), image.sizeBytes()).toResponse("map");
    }

    @GetMapping("/maps/{mapId}/tokens/{tokenId}/image/{imageId}")
    public ResponseEntity<Resource> tokenImage(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable @PublicId(CampaignMap.class) Long mapId,
            @PathVariable @PublicId(MapToken.class) Long tokenId,
            @PathVariable @PublicId(TokenImage.class) Long imageId
    ) {
        return screenService.tokenImage(ScreenCode.from(authorization), mapId, tokenId, imageId).toResponse();
    }

    @GetMapping("/handout/image/{imageId}")
    public ResponseEntity<Resource> handoutImage(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable String imageId
    ) {
        return screenService.handoutImage(ScreenCode.from(authorization), imageId).toResponse("handout");
    }
}
