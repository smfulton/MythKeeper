package com.seanfulton.MythKeeper.campaign.character.service;

import java.util.List;
import org.springframework.stereotype.Service;

import com.seanfulton.MythKeeper.campaign.character.dto.CreatePlayerCharacterRequest;
import com.seanfulton.MythKeeper.campaign.character.dto.PlayerCharacterResponse;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PlayerCharacterService {

    private final PlayerCharacterRepository repository;

    public PlayerCharacterResponse createCharacter(
            CreatePlayerCharacterRequest request,
            Campaign campaign,
            User owner
    ) {


        PlayerCharacter character =
                new PlayerCharacter();


        character.setCampaign(
                campaign
        );


        character.setOwner(
                owner
        );


        character.setName(
                request.getName()
        );


        character.setRace(
                request.getRace()
        );


        character.setClassName(
                request.getClassName()
        );


        character.setLevel(
                request.getLevel() == null
                        ? 1
                        : request.getLevel()
        );


        character.setDescription(
                request.getDescription()
        );


        return map(
                repository.save(character)
        );

    }

    public List<PlayerCharacterResponse> getCharacters(
            Campaign campaign
    ) {

        return repository
                .findByCampaign(campaign)
                .stream()
                .map(this::map)
                .toList();

    }

    private PlayerCharacterResponse map(
            PlayerCharacter character
    ) {

        return PlayerCharacterResponse.builder()

                .id(character.getId())

                .name(character.getName())

                .race(character.getRace())

                .className(character.getClassName())

                .level(character.getLevel())

                .description(character.getDescription())

                .ownerUsername(
                        character.getOwner().getUsername()
                )

                .createdAt(
                        character.getCreatedAt()
                )

                .build();

    }

}