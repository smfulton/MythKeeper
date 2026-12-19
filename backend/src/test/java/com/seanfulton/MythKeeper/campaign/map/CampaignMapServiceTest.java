package com.seanfulton.MythKeeper.campaign.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.image.TokenImage;
import com.seanfulton.MythKeeper.campaign.image.TokenImageService;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.repository.LocationRepository;
import com.seanfulton.MythKeeper.campaign.map.dto.CampaignMapResponse;
import com.seanfulton.MythKeeper.campaign.map.dto.MapGrid;
import com.seanfulton.MythKeeper.campaign.map.dto.UpdateCampaignMapRequest;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.entity.GridDiagonals;
import com.seanfulton.MythKeeper.campaign.map.repository.CampaignMapRepository;
import com.seanfulton.MythKeeper.campaign.map.service.CampaignMapService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.common.storage.StorageService;
import com.seanfulton.MythKeeper.common.storage.StoredFileCleanup;
import com.seanfulton.MythKeeper.user.entity.User;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;

@ExtendWith(MockitoExtension.class)
class CampaignMapServiceTest {

    @Mock
    private CampaignMapRepository mapRepository;

    @Mock
    private LocationRepository locationRepository;

    @Mock
    private StorageService storage;

    @Mock
    private ApplicationEventPublisher events;

    @Mock
    private com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService liveSessionService;

    @Mock
    private TokenImageService tokenImages;

    private CampaignMapService service;

    private Campaign campaign;
    private User gm;
    private byte[] png;

    @BeforeEach
    void setUp() throws IOException {
        service = new CampaignMapService(mapRepository, locationRepository, storage, events, liveSessionService, tokenImages);
        campaign = new Campaign();
        campaign.setId(3L);
        campaign.setPublicId("p" + campaign.getId());
        gm = new User();
        gm.setId(1L);
        gm.setUsername("gwen");
        png = image(400, 300);
        lenient().when(mapRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void upload_byGm_storesTheFile_andSavesItsDetails() {
        CampaignMapResponse map = service.upload(png, "Cragmaw_Hideout.png", null, null, access(CampaignRole.DM), gm);

        assertEquals("Cragmaw Hideout", map.name());
        assertEquals("image/png", map.contentType());
        assertEquals(400, map.width());
        assertEquals(300, map.height());
        assertEquals(png.length, map.sizeBytes());

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(storage).store(key.capture(), any());
        assertTrue(key.getValue().matches("campaigns/3/maps/[0-9a-f-]{36}\\.png"), key.getValue());
        // The file is removed again if the database save rolls back.
        verify(events).publishEvent(StoredFileCleanup.onRollback(key.getValue()));
    }

    @Test
    void upload_byPlayer_isForbidden_andStoresNothing() {
        assertThrows(ForbiddenException.class, () -> service.upload(png, "a.png", null, null, access(CampaignRole.PLAYER), gm));
        verify(storage, never()).store(anyString(), any());
    }

    @Test
    void upload_problems_areBadRequests_andStoreNothing() throws IOException {
        CampaignAccess owner = access(CampaignRole.OWNER);
        assertThrows(BadRequestException.class, () -> service.upload(new byte[0], "a.png", null, null, owner, gm));
        assertThrows(BadRequestException.class, () -> service.upload("not an image at all".getBytes(), "a.png", null, null, owner, gm));
        assertThrows(BadRequestException.class,
                () -> service.upload(new byte[(int) CampaignMapService.MAX_BYTES + 1], "a.png", null, null, owner, gm));
        // Too wide (the header says 9000 pixels).
        byte[] wide = image(10, 10);
        wide[16] = 0; wide[17] = 0; wide[18] = (byte) (9000 >> 8); wide[19] = (byte) (9000 & 0xFF);
        assertThrows(BadRequestException.class, () -> service.upload(wide, "a.png", null, null, owner, gm));
        // A location from another campaign.
        when(locationRepository.findByIdAndCampaign(77L, campaign)).thenReturn(Optional.empty());
        assertThrows(BadRequestException.class, () -> service.upload(png, "a.png", null, 77L, owner, gm));
        verify(storage, never()).store(anyString(), any());
    }

    @Test
    void upload_withNameAndLocation() {
        Location cave = new Location();
        cave.setId(8L);
        cave.setPublicId("p" + cave.getId());
        cave.setName("Cragmaw Cave");
        when(locationRepository.findByIdAndCampaign(8L, campaign)).thenReturn(Optional.of(cave));

        CampaignMapResponse map = service.upload(png, "x.png", "  Cave level 1 ", 8L, access(CampaignRole.OWNER), gm);

        assertEquals("Cave level 1", map.name());
        assertEquals("p8", map.locationId());
        assertEquals("Cragmaw Cave", map.locationName());
    }

    @Test
    void players_seeNoMaps_andGetNotFoundForImages() {
        assertEquals(List.of(), service.list(access(CampaignRole.PLAYER)));
        when(mapRepository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(map(5L)));

        assertThrows(NotFoundException.class, () -> service.image(5L, access(CampaignRole.PLAYER)));
        assertThrows(NotFoundException.class, () -> service.get(5L, access(CampaignRole.PLAYER)));
        verify(storage, never()).load(anyString());
    }

    @Test
    void players_seeTheMapShownLive_only() {
        when(mapRepository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(map(5L)));
        when(liveSessionService.isShownToTable(campaign, 5L)).thenReturn(true);

        assertEquals("image/png", service.image(5L, access(CampaignRole.PLAYER)).contentType());
        assertEquals("p5", service.get(5L, access(CampaignRole.PLAYER)).id());
        // ...but still never the list of every map.
        assertEquals(List.of(), service.list(access(CampaignRole.PLAYER)));
    }

    @Test
    void gm_getsTheImage() {
        when(mapRepository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(map(5L)));

        CampaignMapService.MapImage image = service.image(5L, access(CampaignRole.DM));

        assertEquals("image/png", image.contentType());
        verify(storage).load("campaigns/3/maps/m5.png");
    }

    @Test
    void mapFromAnotherCampaign_isNotFound() {
        when(mapRepository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.image(5L, access(CampaignRole.OWNER)));
        assertThrows(NotFoundException.class, () -> service.delete(5L, access(CampaignRole.OWNER), gm));
    }

    @Test
    void update_renames_andClearsTheLocation() {
        CampaignMap existing = map(5L);
        existing.setLocation(new Location());
        when(mapRepository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(existing));
        when(mapRepository.saveAndFlush(existing)).thenReturn(existing);

        CampaignMapResponse map = service.update(5L, new UpdateCampaignMapRequest(" Town ", null), access(CampaignRole.DM));

        assertEquals("Town", map.name());
        assertNull(map.locationId());
        assertThrows(ForbiddenException.class,
                () -> service.update(5L, new UpdateCampaignMapRequest("x", null), access(CampaignRole.PLAYER)));
    }

    @Test
    void setGrid_keepsTheOffsetInsideOneSquare_andTellsTheTable() {
        CampaignMap existing = map(5L);
        when(mapRepository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(existing));
        when(mapRepository.saveAndFlush(existing)).thenReturn(existing);
        MapGrid grid = new MapGrid(70.0, 150.0, -10.0, true, false, 1.5, " m ", GridDiagonals.ALTERNATE);

        assertEquals(new MapGrid(70.0, 10.0, 60.0, true, false, 1.5, "m", GridDiagonals.ALTERNATE),
                service.setGrid(5L, grid, access(CampaignRole.DM)).grid());
        assertNull(service.setGrid(5L, null, access(CampaignRole.OWNER)).grid());
        verify(liveSessionService, times(2)).mapChanged(existing);
        assertThrows(ForbiddenException.class, () -> service.setGrid(5L, grid, access(CampaignRole.PLAYER)));
    }

    @Test
    void delete_removesTheRow_thenTheFileAfterCommit() {
        CampaignMap existing = map(5L);
        when(mapRepository.lockByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(existing));
        TokenImage enemies = new TokenImage();
        when(tokenImages.onMap(existing)).thenReturn(java.util.List.of(enemies));

        service.delete(5L, access(CampaignRole.OWNER), gm);

        // The table is told first, if it was looking at this map.
        var order = org.mockito.Mockito.inOrder(liveSessionService, mapRepository);
        order.verify(liveSessionService).mapDeleted(existing, gm);
        order.verify(mapRepository).delete(existing);
        order.verify(mapRepository).flush();
        verify(tokenImages).delete(enemies);
        verify(events).publishEvent(StoredFileCleanup.afterCommit("campaigns/3/maps/m5.png"));
        verify(storage, never()).delete(anyString()); // not straight away
        assertThrows(ForbiddenException.class, () -> service.delete(5L, access(CampaignRole.PLAYER), gm));
    }

    @Test
    void names() {
        assertEquals("town-square", nameFor(null, "C:\\maps\\town-square.webp").replace(' ', '-'));
        assertEquals("Map", nameFor("  ", null));
        assertEquals("Map", nameFor(null, ".png"));
        assertEquals(100, nameFor(null, "x".repeat(150) + ".png").length());
        assertThrows(BadRequestException.class, () -> nameFor("y".repeat(101), "a.png"));
    }

    private String nameFor(String name, String file) {
        return service.upload(png, file, name, null, access(CampaignRole.OWNER), gm).name();
    }

    private CampaignMap map(Long id) {
        CampaignMap map = new CampaignMap();
        map.setId(id);
        map.setPublicId("p" + map.getId());
        map.setCampaign(campaign);
        map.setName("Map " + id);
        map.setStorageKey("campaigns/3/maps/m" + id + ".png");
        map.setContentType("image/png");
        map.setSizeBytes(100);
        map.setWidth(10);
        map.setHeight(10);
        return map;
    }

    private CampaignAccess access(CampaignRole role) {
        return new CampaignAccess(campaign, role);
    }

    private static byte[] image(int width, int height) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }
}
