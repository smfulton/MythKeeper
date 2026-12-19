package com.seanfulton.MythKeeper.campaign.map.fog;

import java.util.Base64;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;

/**
 * A map's fog as pages draw it. {@code revealed} is the bitmap of {@link FogMask} ({@code cols} ×
 * {@code rows}) in Base64, and null while the fog is off, so nobody reads what is being prepared.
 * Of two copies, the one with the higher {@code version} is newer.
 */
public record MapFog(boolean enabled, int cols, int rows, String revealed, long version) {

    public static MapFog of(CampaignMap map) {
        byte[] bits = map.getFogRevealed();
        String revealed = !map.isFogEnabled() ? null : bits == null ? "" : Base64.getEncoder().encodeToString(bits);
        return new MapFog(map.isFogEnabled(), FogMask.cols(map), FogMask.rows(map), revealed, map.getFogVersion());
    }
}
