package com.seanfulton.MythKeeper.campaign.character.repository;


import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;


public interface PlayerCharacterRepository
        extends JpaRepository<PlayerCharacter, Long> {


    List<PlayerCharacter> findByCampaign(
            Campaign campaign
    );

}