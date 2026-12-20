package com.seanfulton.MythKeeper.campaign.safety.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.safety.entity.SafetyTopic;

public interface SafetyTopicRepository extends JpaRepository<SafetyTopic, Long> {

    List<SafetyTopic> findByCampaign(Campaign campaign);

    Optional<SafetyTopic> findByIdAndCampaign(Long id, Campaign campaign);
}
