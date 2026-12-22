package com.seanfulton.MythKeeper.campaign.screen.service;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.event.GameMasterLostEvent;
import com.seanfulton.MythKeeper.campaign.event.InviteRevokedEvent;
import com.seanfulton.MythKeeper.campaign.handout.entity.Handout;
import com.seanfulton.MythKeeper.campaign.handout.repository.HandoutRepository;
import com.seanfulton.MythKeeper.campaign.handout.service.HandoutService;
import com.seanfulton.MythKeeper.campaign.image.ImageFile;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveMapResponse;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveSessionRepository;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.live.websocket.LiveConnections;
import com.seanfulton.MythKeeper.campaign.map.dto.MapGrid;
import com.seanfulton.MythKeeper.campaign.map.drawing.MapDrawingResponse;
import com.seanfulton.MythKeeper.campaign.map.drawing.MapDrawingService;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.fog.MapFog;
import com.seanfulton.MythKeeper.campaign.map.service.CampaignMapService;
import com.seanfulton.MythKeeper.campaign.map.service.CampaignMapService.MapImage;
import com.seanfulton.MythKeeper.campaign.map.token.service.CombatService;
import com.seanfulton.MythKeeper.campaign.map.token.service.MapTokenService;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.screen.dto.ScreenStateResponse;
import com.seanfulton.MythKeeper.campaign.screen.dto.ScreenStateResponse.ScreenHandout;
import com.seanfulton.MythKeeper.campaign.screen.dto.TableScreenResponse;
import com.seanfulton.MythKeeper.campaign.screen.dto.TableScreenSettingsRequest;
import com.seanfulton.MythKeeper.campaign.screen.entity.TableScreen;
import com.seanfulton.MythKeeper.campaign.screen.repository.TableScreenRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignInviteService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.common.exception.UnauthorizedException;
import com.seanfulton.MythKeeper.common.publicid.PublicIds;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * The table screen: the live table on a TV or projector, for everyone in the room. The GMs make a private link and
 * choose what it shows; whoever has the link watches without signing in, and can do nothing else.
 *
 * It reads as a player who plays nobody: hidden tokens, those in the fog and other maps are never sent to it. As
 * for players, the map's picture is whole and the page draws the fog over it.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TableScreenService {

    private final TableScreenRepository repository;
    private final LiveSessionRepository sessions;
    private final CampaignMemberRepository members;
    private final HandoutRepository handouts;
    private final HandoutService handoutService;
    private final CampaignMapService mapService;
    private final MapTokenService tokenService;
    private final MapDrawingService drawingService;
    private final CombatService combatService;
    private final CampaignInviteService inviteService;
    private final LiveConnections connections;
    private final ApplicationEventPublisher events;

    // --- For the GMs ---

    public TableScreenResponse get(CampaignAccess access) {
        access.requireOwnerOrDm();
        return repository.findByCampaign(access.campaign())
                .map(this::toResponse)
                .orElse(new TableScreenResponse(null, true, true, true, false, null, false, 0));
    }

    /** Switches it on, or gives it a new link: the old one stops working at once. */
    @Transactional
    public TableScreenResponse newLink(CampaignAccess access) {
        access.requireOwnerOrDm();
        TableScreen screen = repository.findByCampaign(access.campaign()).orElseGet(TableScreen::new);
        screen.setCampaign(access.campaign());
        screen.setCode(PublicIds.newId() + PublicIds.newId());
        repository.saveAndFlush(screen);
        close(access.campaign());
        changed(access.campaign());
        return toResponse(screen);
    }

    @Transactional
    public void switchOff(CampaignAccess access) {
        access.requireOwnerOrDm();
        repository.findByCampaign(access.campaign()).ifPresent(this::delete);
    }

    @Transactional
    public TableScreenResponse change(TableScreenSettingsRequest request, CampaignAccess access) {
        TableScreen screen = requireOn(access);
        set(request.initiative(), screen::setShowInitiative);
        set(request.dice(), screen::setShowDice);
        set(request.followTurn(), screen::setFollowTurn);
        set(request.curtain(), screen::setCurtain);
        repository.saveAndFlush(screen);
        changed(access.campaign());
        return toResponse(screen);
    }

    /** Shows a handout over the map, also one no player has yet; null puts it away. */
    @Transactional
    public TableScreenResponse showHandout(Long handoutId, CampaignAccess access) {
        TableScreen screen = requireOn(access);
        screen.setHandout(handoutId == null ? null : handouts.findByIdAndCampaign(handoutId, access.campaign())
                .orElseThrow(() -> new NotFoundException("Handout not found")));
        repository.saveAndFlush(screen);
        changed(access.campaign());
        return toResponse(screen);
    }

    /** Shows the QR code of an invite, or puts it away. */
    @Transactional
    public TableScreenResponse showInvite(boolean shown, CampaignAccess access, User user) {
        TableScreen screen = requireOn(access);
        screen.setInvite(shown ? inviteService.forTheRoom(access, user) : null);
        repository.saveAndFlush(screen);
        changed(access.campaign());
        return toResponse(screen);
    }

    /** A code that doesn't work any more shouldn't stay on the TV. */
    @EventListener
    @Transactional
    public void onInviteRevoked(InviteRevokedEvent event) {
        repository.findByCampaignId(event.campaignId())
                .filter(screen -> screen.getInvite() != null && screen.getInvite().getId().equals(event.inviteId()))
                .ifPresent(screen -> {
                    screen.setInvite(null);
                    repository.saveAndFlush(screen);
                    changed(screen.getCampaign());
                });
    }

    /** Someone who knew the link is no longer a GM. */
    @EventListener
    @Transactional
    public void onGameMasterLost(GameMasterLostEvent event) {
        repository.findByCampaignId(event.campaignId()).ifPresent(this::delete);
    }

    // --- For the screen ---

    public ScreenStateResponse state(String code) {
        TableScreen screen = requireCode(code);
        Campaign campaign = screen.getCampaign();
        CampaignAccess access = asPlayer(campaign);
        User nobody = nobody(campaign);
        var session = sessions.findByCampaignAndEndedAtIsNull(campaign);
        CampaignMap map = session.map(running -> running.getActiveMap()).orElse(null);
        Handout handout = screen.getHandout();
        return new ScreenStateResponse(
                campaign.getPublicId(),
                campaign.getName(),
                screen.isShowInitiative(),
                screen.isShowDice(),
                screen.isFollowTurn(),
                screen.isCurtain(),
                session.isPresent(),
                map == null ? null : new LiveMapResponse(map.getPublicId(), map.getName(), map.getWidth(), map.getHeight(),
                        MapGrid.of(map), MapFog.of(map)),
                map == null ? List.of() : ScreenView.tokens(tokenService.list(map.getId(), access, nobody)),
                map == null ? List.of() : drawingService.seenByPlayers(map).stream().map(MapDrawingResponse::withoutUsername).toList(),
                map == null || !campaign.isInitiativeEnabled() ? null : combatService.get(map.getId(), access, nobody),
                handout == null ? null : new ScreenHandout(handout.getTitle(), handout.getBody(), handout.getImageId()),
                showsInvite(screen) ? screen.getInvite().getInviteCode() : null);
    }

    /** Only of the map the table sees. */
    public MapImage mapImage(String code, Long mapId) {
        return mapService.image(mapId, asPlayer(requireCode(code).getCampaign()));
    }

    /** Only of a token the screen shows. */
    public ImageFile tokenImage(String code, Long mapId, Long tokenId, Long imageId) {
        Campaign campaign = requireCode(code).getCampaign();
        return tokenService.image(mapId, tokenId, imageId, asPlayer(campaign), nobody(campaign));
    }

    /** Only of the handout it shows now. */
    public ImageFile handoutImage(String code, String imageId) {
        Handout handout = requireCode(code).getHandout();
        if (handout == null) {
            throw new NotFoundException("Handout not found");
        }
        return handoutService.picture(handout, imageId);
    }

    // --- Helpers ---

    private static boolean showsInvite(TableScreen screen) {
        return screen.getInvite() != null && CampaignInviteService.isUsable(screen.getInvite());
    }

    private static CampaignAccess asPlayer(Campaign campaign) {
        return new CampaignAccess(campaign, CampaignRole.PLAYER);
    }

    /** A reader who plays no character. Never saved. */
    private static User nobody(Campaign campaign) {
        User user = new User();
        user.setUsername(TableScreen.readerOf(campaign));
        return user;
    }

    private TableScreen requireCode(String code) {
        return repository.findByCode(code).orElseThrow(() -> new UnauthorizedException("This screen link doesn't work any more"));
    }

    private TableScreen requireOn(CampaignAccess access) {
        access.requireOwnerOrDm();
        return repository.findByCampaign(access.campaign()).orElseThrow(() -> new ConflictException("Switch the table screen on first"));
    }

    private void delete(TableScreen screen) {
        Campaign campaign = screen.getCampaign();
        repository.delete(screen);
        repository.flush();
        close(campaign);
        changed(campaign);
    }

    private void close(Campaign campaign) {
        events.publishEvent(new ScreenClosedEvent(TableScreen.readerOf(campaign)));
    }

    /** The screens load everything again, and the GMs their switches. */
    private void changed(Campaign campaign) {
        var readers = members.findByCampaignOrderByJoinedAtAsc(campaign).stream()
                .filter(member -> Visibility.isGameMaster(member.getRole()))
                .map(member -> member.getUser().getUsername())
                .collect(Collectors.toSet());
        readers.add(TableScreen.readerOf(campaign));
        events.publishEvent(LiveDelivery.toUsers(new LiveEvent(LiveEvent.Type.SCREEN_CHANGED, campaign.getPublicId(), null, null), readers));
    }

    private static void set(Boolean value, Consumer<Boolean> setter) {
        if (value != null) {
            setter.accept(value);
        }
    }

    private TableScreenResponse toResponse(TableScreen screen) {
        return new TableScreenResponse(
                screen.getCode(),
                screen.isShowInitiative(),
                screen.isShowDice(),
                screen.isFollowTurn(),
                screen.isCurtain(),
                screen.getHandout() == null ? null : screen.getHandout().getPublicId(),
                showsInvite(screen),
                connections.count(TableScreen.readerOf(screen.getCampaign())));
    }
}
