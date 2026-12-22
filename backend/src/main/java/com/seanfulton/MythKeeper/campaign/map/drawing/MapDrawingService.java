package com.seanfulton.MythKeeper.campaign.map.drawing;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.fog.FogMask;
import com.seanfulton.MythKeeper.campaign.map.repository.CampaignMapRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.campaign.screen.entity.TableScreen;
import com.seanfulton.MythKeeper.campaign.screen.repository.TableScreenRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/**
 * Drawing on a map. GMs draw on any map, for everyone or for the GMs alone, and erase anything. Players draw on
 * the map the table sees (unless a GM turned that off) and erase only what they drew themselves.
 *
 * What a GM drew where players see fog stays on the server, like tokens there: players get the parts in the
 * light, and the rest as it is revealed. What a player drew tells nothing, so everyone gets all of it.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MapDrawingService {

    static final int MAX_ON_MAP = 1_500;
    static final int MAX_PER_PLAYER = 400;
    static final int MAX_POINTS = 1_000;

    /** Areas are only rectangles and ellipses to begin with; cutting them is slow with many points. */
    static final int MAX_FILL_POINTS = 100;

    /** How far back someone can undo on one map. */
    static final int KEPT_ACTIONS = 50;

    private final MapDrawingRepository drawings;
    private final DrawingActionRepository actions;
    private final DrawingStepRepository steps;
    private final CampaignMapRepository maps;
    private final CampaignRepository campaigns;
    private final CampaignMemberRepository members;
    private final TableScreenRepository screens;
    private final LiveSessionService live;
    private final ApplicationEventPublisher events;
    private final JsonMapper mapper;
    private final Clock clock;

    public MapDrawingsResponse list(Long mapId, CampaignAccess access, User user) {
        CampaignMap map = maps.findByIdAndCampaign(mapId, access.campaign()).orElseThrow(MapDrawingService::noMap);
        requireSight(map, access);
        return new MapDrawingsResponse(
                access.isOwnerOrDm() ? drawings.findByMapAndStateIsNotNullOrderByIdAsc(map).stream().map(this::whole).toList() : seenByPlayers(map),
                access.campaign().isPlayersDraw(),
                actions.existsByMapAndUserAndUndone(map, user, false),
                actions.existsByMapAndUserAndUndone(map, user, true));
    }

    /** What any player, and so the table screen, sees on a map that is shown. */
    public List<MapDrawingResponse> seenByPlayers(CampaignMap map) {
        return List.copyOf(playerViews(drawings.findByMapAndStateIsNotNullOrderByIdAsc(map)).values());
    }

    @Transactional
    public DrawingChange add(Long mapId, AddDrawingRequest request, CampaignAccess access, User user) {
        CampaignMap map = lock(mapId, access);
        boolean gm = access.isOwnerOrDm();
        if (!gm && !access.campaign().isPlayersDraw()) {
            throw new ForbiddenException("Your GM turned drawing off for players");
        }
        if (!gm && isTrue(request.gmOnly())) {
            throw new ForbiddenException("Only a GM can draw for the GMs alone");
        }
        DrawingState state = stateOf(request);
        if (drawings.countByMapAndStateIsNotNull(map) >= MAX_ON_MAP) {
            throw new ConflictException("This map is full of drawings. Erase some first.");
        }
        if (!gm && drawings.countByMapAndAuthorAndStateIsNotNull(map, user) >= MAX_PER_PLAYER) {
            throw new ConflictException("You have " + MAX_PER_PLAYER + " drawings on this map. Erase some first.");
        }

        MapDrawing drawing = new MapDrawing();
        drawing.setMap(map);
        drawing.setAuthor(user);
        drawing.setByGm(gm);
        drawing.setGmOnly(isTrue(request.gmOnly()));
        drawing.setColor(request.color().toLowerCase());
        drawing.setSize(request.size());
        drawing.setMarker(isTrue(request.marker()) && request.text() == null);
        drawing.setCreatedAt(clock.instant());
        drawings.save(drawing);
        return act(map, access, user, List.of(drawing), before -> state);
    }

    @Transactional
    public DrawingChange erase(Long mapId, EraseDrawingsRequest request, CampaignAccess access, User user) {
        CampaignMap map = lock(mapId, access);
        requirePoints(request.points(), 1);
        DrawingGeometry geometry = geometry(map);
        List<MapDrawing> reached = drawings.findByMapAndStateIsNotNullOrderByIdAsc(map).stream()
                .filter(drawing -> access.isOwnerOrDm() && !isTrue(request.onlyMine()) || isBy(drawing, user))
                .toList();
        Map<Long, DrawingState> left = new LinkedHashMap<>();
        for (MapDrawing drawing : reached) {
            DrawingState state = read(drawing.getState());
            DrawingState rest = geometry.erase(state, drawing.getSize(), request.points(), request.radius());
            if (rest != state) {
                left.put(drawing.getId(), rest.isEmpty() ? null : rest);
            }
        }
        return act(map, access, user, reached.stream().filter(drawing -> left.containsKey(drawing.getId())).toList(),
                drawing -> left.get(drawing.getId()));
    }

    /** Takes away all of one person's drawings, or (GMs) everyone's. */
    @Transactional
    public DrawingChange clear(Long mapId, ClearDrawingsRequest request, CampaignAccess access, User user) {
        CampaignMap map = lock(mapId, access);
        if (!access.isOwnerOrDm() && !user.getUsername().equals(request.username())) {
            throw new ForbiddenException("You can only erase your own drawings");
        }
        List<MapDrawing> theirs = drawings.findByMapAndStateIsNotNullOrderByIdAsc(map).stream()
                .filter(drawing -> request.username() == null
                        || drawing.getAuthor() != null && drawing.getAuthor().getUsername().equals(request.username()))
                .toList();
        return act(map, access, user, theirs, drawing -> null);
    }

    @Transactional
    public DrawingChange undo(Long mapId, CampaignAccess access, User user) {
        return replay(lock(mapId, access), access, user, true);
    }

    @Transactional
    public DrawingChange redo(Long mapId, CampaignAccess access, User user) {
        return replay(lock(mapId, access), access, user, false);
    }

    /** Lets players see what was drawn for the GMs alone. Can't be undone: they have seen it. */
    @Transactional
    public DrawingChange show(Long mapId, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        CampaignMap map = lock(mapId, access);
        List<MapDrawing> hidden = drawings.findByMapAndStateIsNotNullOrderByIdAsc(map).stream().filter(MapDrawing::isGmOnly).toList();
        for (MapDrawing drawing : hidden) {
            drawing.setGmOnly(false);
            drawing.setVersion(drawing.getVersion() + 1);
        }
        return publish(map, access, user, hidden, Map.of());
    }

    /** Whether players may draw in this campaign. What they drew stays. */
    @Transactional
    public void letPlayersDraw(boolean allowed, CampaignAccess access) {
        access.requireOwnerOrDm();
        Campaign campaign = access.campaign();
        if (campaign.isPlayersDraw() == allowed) {
            return;
        }
        campaign.setPlayersDraw(allowed);
        campaigns.save(campaign);
        events.publishEvent(LiveDelivery.toTable(new LiveEvent(LiveEvent.Type.DRAWINGS_CHANGED, campaign.getPublicId(), null, null)));
    }

    // --- The fog ---

    /** What players see of the GMs' drawings, to compare after the fog changed. */
    public Map<Long, MapDrawingResponse> inTheLight(CampaignMap map) {
        return playerViews(drawings.findByMapAndStateIsNotNullAndByGmTrueAndGmOnlyFalseOrderByIdAsc(map));
    }

    /** Called after the fog changed: players get what came into the light and lose what is in the dark now. */
    @Transactional
    public void fogChanged(CampaignMap map, Map<Long, MapDrawingResponse> before) {
        List<MapDrawing> all = drawings.findByMapAndStateIsNotNullAndByGmTrueAndGmOnlyFalseOrderByIdAsc(map);
        if (!all.isEmpty() && live.isShownToTable(map.getCampaign(), map.getId())) {
            send(map, players(map.getCampaign()), playerChange(all, before));
        }
    }

    // --- Doing and undoing ---

    /** Gives each drawing its new state (null when nothing is left), remembers it for an undo, and tells everyone. */
    private DrawingChange act(CampaignMap map, CampaignAccess access, User user, List<MapDrawing> changed, StateChange change) {
        if (changed.isEmpty()) {
            return publish(map, access, user, List.of(), Map.of());
        }
        Map<Long, MapDrawingResponse> before = playerViews(changed);
        actions.deleteUndone(map, user);
        DrawingAction action = new DrawingAction();
        action.setMap(map);
        action.setUser(user);
        actions.save(action);
        for (MapDrawing drawing : changed) {
            DrawingState state = change.of(drawing);
            DrawingStep step = new DrawingStep();
            step.setAction(action);
            step.setDrawing(drawing);
            step.setBefore(drawing.getState());
            step.setAfter(state == null ? null : mapper.writeValueAsString(state));
            steps.save(step);
            put(drawing, step.getAfter());
        }
        actions.deleteOld(map.getId(), user.getId(), KEPT_ACTIONS);
        drawings.deleteForgotten(map);
        return publish(map, access, user, changed, before);
    }

    @FunctionalInterface
    private interface StateChange {
        DrawingState of(MapDrawing drawing);
    }

    /**
     * Takes back the user's last action, or does it again. A drawing that someone else changed since is left as it
     * is; when that goes for all of them, the action before it is next.
     */
    private DrawingChange replay(CampaignMap map, CampaignAccess access, User user, boolean undo) {
        while (true) {
            Optional<DrawingAction> next = undo ? actions.findFirstByMapAndUserAndUndoneFalseOrderByIdDesc(map, user)
                    : actions.findFirstByMapAndUserAndUndoneTrueOrderByIdAsc(map, user);
            if (next.isEmpty()) {
                return publish(map, access, user, List.of(), Map.of());
            }
            next.get().setUndone(undo);
            List<DrawingStep> open = steps.findByActionOrderByIdAsc(next.get()).stream()
                    // Whoever is no GM any more keeps their hands off the rest.
                    .filter(step -> access.isOwnerOrDm() || isBy(step.getDrawing(), user) && !step.getDrawing().isGmOnly())
                    .filter(step -> Objects.equals(step.getDrawing().getState(), undo ? step.getAfter() : step.getBefore()))
                    .toList();
            if (!open.isEmpty()) {
                List<MapDrawing> changed = open.stream().map(DrawingStep::getDrawing).toList();
                Map<Long, MapDrawingResponse> before = playerViews(changed);
                open.forEach(step -> put(step.getDrawing(), undo ? step.getBefore() : step.getAfter()));
                return publish(map, access, user, changed, before);
            }
            actions.flush();
        }
    }

    private static void put(MapDrawing drawing, String state) {
        drawing.setState(state);
        drawing.setVersion(drawing.getVersion() + 1);
    }

    // --- Telling ---

    /** Tells the GMs, and the players when they see this map. Returns the change as this user sees it. */
    private DrawingChange publish(CampaignMap map, CampaignAccess access, User user, List<MapDrawing> changed, Map<Long, MapDrawingResponse> before) {
        DrawingChange all = new DrawingChange(
                changed.stream().filter(drawing -> drawing.getState() != null).map(this::whole).toList(),
                changed.stream().filter(drawing -> drawing.getState() == null).map(MapDrawingService::gone).toList(), null, null);
        DrawingChange seen = playerChange(changed, before);
        send(map, gameMasters(map.getCampaign()), all);
        if (live.isShownToTable(map.getCampaign(), map.getId())) {
            send(map, players(map.getCampaign()), seen);
        }
        DrawingChange mine = access.isOwnerOrDm() ? all : seen;
        return new DrawingChange(mine.drawings(), mine.removed(),
                actions.existsByMapAndUserAndUndone(map, user, false), actions.existsByMapAndUserAndUndone(map, user, true));
    }

    private void send(CampaignMap map, Set<String> readers, DrawingChange change) {
        if (!change.isEmpty() && !readers.isEmpty()) {
            events.publishEvent(LiveDelivery.toUsers(LiveEvent.drawings(map.getCampaign().getPublicId(), map.getPublicId(), change), readers));
        }
    }

    /** Only of drawings players know: that a hidden one is gone would tell them it was there. */
    private DrawingChange playerChange(List<MapDrawing> changed, Map<Long, MapDrawingResponse> before) {
        Map<Long, MapDrawingResponse> now = playerViews(changed);
        List<DrawingChange.Gone> gone = new ArrayList<>();
        for (MapDrawing drawing : changed) {
            if (before.containsKey(drawing.getId()) && !now.containsKey(drawing.getId())) {
                gone.add(gone(drawing));
            }
        }
        return new DrawingChange(changed.stream().map(drawing -> now.get(drawing.getId()))
                .filter(view -> view != null && !before.containsValue(view)).toList(), gone, null, null);
    }

    private Set<String> gameMasters(Campaign campaign) {
        return usernames(campaign, true);
    }

    private Set<String> players(Campaign campaign) {
        Set<String> players = usernames(campaign, false);
        if (screens.existsByCampaign(campaign)) {
            players.add(TableScreen.readerOf(campaign));
        }
        return players;
    }

    private Set<String> usernames(Campaign campaign, boolean gms) {
        Set<String> usernames = new HashSet<>();
        for (CampaignMember member : members.findByCampaignOrderByJoinedAtAsc(campaign)) {
            if (Visibility.isGameMaster(member.getRole()) == gms) {
                usernames.add(member.getUser().getUsername());
            }
        }
        return usernames;
    }

    // --- Who sees what ---

    private MapDrawingResponse whole(MapDrawing drawing) {
        return response(drawing, read(drawing.getState()));
    }

    /** How players see these, without those they don't. */
    private Map<Long, MapDrawingResponse> playerViews(List<MapDrawing> all) {
        Map<Long, MapDrawingResponse> views = new LinkedHashMap<>();
        for (MapDrawing drawing : all) {
            if (drawing.getState() == null || drawing.isGmOnly()) {
                continue;
            }
            DrawingState state = read(drawing.getState());
            CampaignMap map = drawing.getMap();
            if (drawing.isByGm() && map.isFogEnabled()) {
                state = geometry(map).visible(state, drawing.getSize(), (x, y) -> FogMask.shows(map, x, y), 0.4 / FogMask.CELLS);
            }
            if (state != null) {
                views.put(drawing.getId(), response(drawing, state));
            }
        }
        return views;
    }

    private static MapDrawingResponse response(MapDrawing drawing, DrawingState state) {
        User author = drawing.getAuthor();
        return new MapDrawingResponse(drawing.getPublicId(),
                author == null ? null : author.getUsername(),
                author == null ? null : author.getDisplayName() != null ? author.getDisplayName() : author.getUsername(),
                drawing.getColor(), drawing.getSize(), drawing.isMarker(), drawing.isGmOnly(),
                state.lines(), state.fill(), state.text(), state.x(), state.y(), drawing.getVersion());
    }

    private static DrawingChange.Gone gone(MapDrawing drawing) {
        return new DrawingChange.Gone(drawing.getPublicId(), drawing.getVersion());
    }

    // --- Helpers ---

    /** One change of a map's drawings at a time. */
    private CampaignMap lock(Long mapId, CampaignAccess access) {
        CampaignMap map = maps.lockByIdAndCampaign(mapId, access.campaign()).orElseThrow(MapDrawingService::noMap);
        requireSight(map, access);
        return map;
    }

    private void requireSight(CampaignMap map, CampaignAccess access) {
        if (!access.isOwnerOrDm() && !live.isShownToTable(access.campaign(), map.getId())) {
            throw noMap();
        }
    }

    /** Left out is no. */
    private static boolean isTrue(Boolean value) {
        return Boolean.TRUE.equals(value);
    }

    private static NotFoundException noMap() {
        return new NotFoundException("Map not found");
    }

    private static boolean isBy(MapDrawing drawing, User user) {
        return drawing.getAuthor() != null && drawing.getAuthor().getId().equals(user.getId());
    }

    private static DrawingGeometry geometry(CampaignMap map) {
        return new DrawingGeometry(map.getWidth(), map.getHeight());
    }

    private DrawingState read(String state) {
        return mapper.readValue(state, DrawingState.class);
    }

    private static DrawingState stateOf(AddDrawingRequest request) {
        List<List<Double>> lines = request.lines() == null ? List.of() : request.lines();
        List<List<Double>> fill = request.fill() == null ? List.of() : request.fill();
        if (request.text() != null) {
            String text = request.text().strip();
            if (text.isEmpty() || request.x() == null || request.y() == null || !lines.isEmpty() || !fill.isEmpty()) {
                throw new BadRequestException("Write something, and say where");
            }
            return new DrawingState(null, null, text, DrawingGeometry.round(request.x()), DrawingGeometry.round(request.y()));
        }
        if (lines.isEmpty() && fill.isEmpty()) {
            throw new BadRequestException("Draw something first");
        }
        lines.forEach(line -> requirePoints(line, 1));
        fill.forEach(ring -> requirePoints(ring, 3));
        if (lines.stream().mapToInt(List::size).sum() > 2 * MAX_POINTS || fill.stream().mapToInt(List::size).sum() > 2 * MAX_FILL_POINTS) {
            throw new BadRequestException("That drawing has too many points");
        }
        UnaryOperator<List<Double>> rounded = line -> line.stream().map(DrawingGeometry::round).toList();
        return DrawingState.of(lines.stream().map(rounded).toList(), fill.stream().map(rounded).toList());
    }

    private static void requirePoints(List<Double> line, int atLeast) {
        if (line.size() % 2 != 0 || line.size() < 2 * atLeast) {
            throw new BadRequestException("Points come as pairs of x and y");
        }
    }
}
