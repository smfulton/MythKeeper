package com.seanfulton.MythKeeper.campaign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import com.seanfulton.MythKeeper.campaign.map.token.service.MapTokenService;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.seanfulton.MythKeeper.campaign.character.dto.CreatePlayerCharacterRequest;
import com.seanfulton.MythKeeper.campaign.character.dto.PlayerCharacterResponse;
import com.seanfulton.MythKeeper.campaign.character.dto.UpdatePlayerCharacterRequest;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

@ExtendWith(MockitoExtension.class)
class PlayerCharacterServiceTest {

    @Mock
    private PlayerCharacterRepository repository;

    @Mock
    private CampaignMemberRepository memberRepository;

    @Mock
    private MapTokenService tokenService;

    @InjectMocks
    private PlayerCharacterService service;

    private Campaign campaign;
    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        campaign = new Campaign();
        campaign.setId(10L);

        alice = user(1L, "alice");
        bob = user(2L, "bob");
    }

    // --- My characters ---

    @Test
    void forUser_noMemberships_returnsEmpty_withoutQueryingCharacters() {
        when(memberRepository.findMembershipsForUser(alice)).thenReturn(List.of());

        assertTrue(service.getCharactersForUser(alice).isEmpty());
        verify(repository, never()).findByOwnerAndCampaignInOrderByNameAsc(any(), any());
    }

    @Test
    void forUser_onlyQueriesCampaignsStillJoined_andIncludesCampaignName() {
        campaign.setName("Lost Mines");
        Campaign other = new Campaign();
        other.setId(11L);
        other.setName("Curse of Strahd");
        when(memberRepository.findMembershipsForUser(alice)).thenReturn(List.of(
                TestData.member(campaign, alice, CampaignRole.PLAYER),
                TestData.member(other, alice, CampaignRole.OWNER)));

        PlayerCharacter thorin = character(5L, alice);
        when(repository.findByOwnerAndCampaignInOrderByNameAsc(alice, List.of(campaign, other)))
                .thenReturn(List.of(thorin));

        List<PlayerCharacterResponse> result = service.getCharactersForUser(alice);

        assertEquals(1, result.size());
        assertEquals("Lost Mines", result.get(0).getCampaignName());
        assertTrue(result.get(0).isEditable());
    }

    @Test
    void create_defaultsLevelAndBlanksToNull() {
        CreatePlayerCharacterRequest request = new CreatePlayerCharacterRequest();
        request.setName("  Thorin  ");
        request.setRace("  ");

        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PlayerCharacterResponse response =
                service.createCharacter(request, campaign, alice, CampaignRole.PLAYER);

        assertEquals("Thorin", response.getName());
        assertEquals(1, response.getLevel());
        assertNull(response.getRace());
        assertEquals("alice", response.getOwnerUsername());
        assertTrue(response.isEditable());
    }

    @Test
    void update_byOwner_isAllowed() {
        PlayerCharacter character = character(5L, alice);
        when(repository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(character));
        when(repository.saveAndFlush(character)).thenReturn(character);

        PlayerCharacterResponse response =
                service.updateCharacter(5L, update("Gimli", 4), campaign, alice, CampaignRole.PLAYER);

        assertEquals("Gimli", response.getName());
        assertEquals(4, response.getLevel());
    }

    @Test
    void update_byOtherPlayer_isForbidden() {
        PlayerCharacter character = character(5L, alice);
        when(repository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(character));

        assertThrows(ForbiddenException.class, () ->
                service.updateCharacter(5L, update("Hacked", 2), campaign, bob, CampaignRole.PLAYER));

        assertEquals("Thorin", character.getName());
    }

    @Test
    void update_byDm_isAllowed() {
        PlayerCharacter character = character(5L, alice);
        when(repository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(character));
        when(repository.saveAndFlush(character)).thenReturn(character);

        service.updateCharacter(5L, update("Renamed by DM", 3), campaign, bob, CampaignRole.DM);

        assertEquals("Renamed by DM", character.getName());
    }

    @Test
    void delete_byOtherPlayer_isForbidden() {
        PlayerCharacter character = character(5L, alice);
        when(repository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(character));

        assertThrows(ForbiddenException.class, () ->
                service.deleteCharacter(5L, campaign, bob, CampaignRole.PLAYER));

        verify(repository, never()).delete(any());
    }

    @Test
    void delete_byCampaignOwner_isAllowed() {
        PlayerCharacter character = character(5L, alice);
        when(repository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(character));

        service.deleteCharacter(5L, campaign, bob, CampaignRole.OWNER);

        verify(tokenService).characterDeleted(character);
        verify(repository).delete(character);
    }

    @Test
    void characterFromAnotherCampaign_isNotFound() {
        when(repository.findByIdAndCampaign(99L, campaign)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () ->
                service.getCharacter(99L, campaign, alice, CampaignRole.OWNER));
    }

    @Test
    void list_marksEditableOnlyForOwnCharacters() {
        when(repository.findByCampaignOrderByNameAsc(campaign))
                .thenReturn(java.util.List.of(character(5L, alice), character(6L, bob)));

        var list = service.getCharacters(campaign, bob, CampaignRole.PLAYER);

        assertFalse(list.get(0).isEditable());
        assertTrue(list.get(1).isEditable());
    }

    private static User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setDisplayName(username.toUpperCase());
        return user;
    }

    private PlayerCharacter character(Long id, User owner) {
        PlayerCharacter character = new PlayerCharacter();
        character.setId(id);
        character.setCampaign(campaign);
        character.setOwner(owner);
        character.setName("Thorin");
        character.setLevel(1);
        return character;
    }

    private static UpdatePlayerCharacterRequest update(String name, int level) {
        UpdatePlayerCharacterRequest request = new UpdatePlayerCharacterRequest();
        request.setName(name);
        request.setLevel(level);
        return request;
    }
}
