package com.seanfulton.MythKeeper.campaign.map.token.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.TokenGroupRequest;
import com.seanfulton.MythKeeper.campaign.map.token.dto.UpdateTokenGroupRequest;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenGroup;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;
import com.seanfulton.MythKeeper.campaign.map.token.repository.MapTokenRepository;
import com.seanfulton.MythKeeper.campaign.map.token.repository.TokenGroupRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/** The GM's groups of enemies. Players never see them: to them, a group's tokens are plain tokens. */
@Service
@RequiredArgsConstructor
public class TokenGroupService {

    public static final int MAX_TOKENS = 200;

    private final MapTokenService tokens;
    private final MapTokenRepository tokenRepository;
    private final TokenGroupRepository groupRepository;

    @Transactional
    public List<MapTokenResponse> create(Long mapId, TokenGroupRequest request, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        CampaignMap map = tokens.lockMap(mapId, access.campaign());
        Collection<String> ids = request.tokenIds() == null ? List.of() : new LinkedHashSet<>(request.tokenIds());
        if (ids.size() < 1 || ids.size() > MAX_TOKENS) {
            throw new BadRequestException("Pick between 1 and " + MAX_TOKENS + " enemies to group");
        }
        List<MapToken> members = tokenRepository.findByMapAndPublicIdIn(map, ids);
        if (members.size() != ids.size()) {
            throw new NotFoundException("Token not found on this map");
        }
        if (members.stream().anyMatch(token -> token.getKind() != TokenKind.ENEMY)) {
            throw new BadRequestException("Only enemies can be grouped");
        }
        members.sort((a, b) -> Integer.compare(a.getNumber(), b.getNumber()));

        TokenGroup group = new TokenGroup();
        group.setMap(map);
        group.setName(name(request.name() == null || request.name().isBlank()
                ? defaultName(members) : request.name()));
        group.setColor(TokenGroup.nextColor(groupRepository.colorsOn(map)));
        groupRepository.save(group);
        members.forEach(token -> {
            token.setGroup(group);
            token.bumpVersion();
        });
        List<MapToken> saved = tokenRepository.saveAll(members);
        groupRepository.deleteEmpty(map);
        return tokens.published(map, saved, Map.of(), user);
    }

    @Transactional
    public List<MapTokenResponse> update(Long mapId, Long groupId, UpdateTokenGroupRequest request, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        CampaignMap map = tokens.lockMap(mapId, access.campaign());
        TokenGroup group = find(groupId, map);
        List<MapToken> members = tokenRepository.findByMapAndGroup(map, group);
        var before = MapTokenService.sightsOf(members);
        if (request.name() != null) {
            group.setName(name(request.name()));
        }
        if (request.color() != null) {
            if (!request.color().isEmpty() && !TokenGroup.COLORS.contains(request.color())) {
                throw new BadRequestException("Pick one of the colours: " + String.join(", ", TokenGroup.COLORS));
            }
            group.setColor(request.color().isEmpty() ? null : request.color());
        }
        String playerName = request.playerName() == null ? null : MapTokenService.playerName(request.playerName());
        if (playerName != null && playerName.length() + 4 > 100) {
            throw new BadRequestException("The name players see must be 96 characters or fewer");
        }
        members.forEach(token -> {
            if (request.playerName() != null) {
                // Darkling 3 becomes Shadow 3: the number still tells them apart.
                Matcher number = NUMBER.matcher(token.getName());
                token.setPlayerName(playerName == null ? null : number.find() ? playerName + " " + number.group(1) : playerName);
            }
            if (request.hidden() != null) {
                token.setHidden(request.hidden());
            }
            if (request.locked() != null) {
                token.setLocked(request.locked());
            }
            token.bumpVersion();
        });
        List<MapToken> saved = tokenRepository.saveAll(members);
        List<MapTokenResponse> result = tokens.published(map, saved, before, user);
        if (request.hidden() != null && map.getTurnToken() != null
                && saved.stream().anyMatch(token -> token.getId().equals(map.getTurnToken().getId()))) {
            tokens.publishCombat(map);
        }
        return result;
    }

    /** Takes the group apart; its tokens stay where they are. */
    @Transactional
    public List<MapTokenResponse> ungroup(Long mapId, Long groupId, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        CampaignMap map = tokens.lockMap(mapId, access.campaign());
        TokenGroup group = find(groupId, map);
        List<MapToken> members = tokenRepository.findByMapAndGroup(map, group);
        members.forEach(token -> {
            token.setGroup(null);
            token.bumpVersion();
        });
        List<MapToken> saved = tokenRepository.saveAll(members);
        groupRepository.delete(group);
        return tokens.published(map, saved, Map.of(), user);
    }

    private TokenGroup find(Long groupId, CampaignMap map) {
        return groupRepository.findByIdAndMap(groupId, map)
                .orElseThrow(() -> new NotFoundException("Group not found on this map"));
    }

    private static String name(String given) {
        String name = given.strip();
        if (name.isEmpty() || name.length() > TokenGroup.MAX_NAME) {
            throw new BadRequestException("A group's name must be 1 to " + TokenGroup.MAX_NAME + " characters");
        }
        return name;
    }

    /** "Darkling" for Darklings; "Imp & Ogre" when kinds are mixed, the first three named, in number order. */
    static String defaultName(List<MapToken> members) {
        List<String> names = members.stream().map(token -> baseName(token.getName())).distinct().toList();
        String joined = String.join(" & ", names.subList(0, Math.min(3, names.size()))) + (names.size() > 3 ? " & others" : "");
        return joined.length() <= TokenGroup.MAX_NAME ? joined : joined.substring(0, TokenGroup.MAX_NAME).strip();
    }

    private static final Pattern NUMBER = Pattern.compile("\\s(\\d+)$");

    /** "Darkling 3" → "Darkling": the number only repeats the token's place in its batch. */
    static String baseName(String name) {
        String base = name.replaceFirst("\\s+\\d+$", "");
        return base.isEmpty() ? name : base;
    }
}
