package com.seanfulton.MythKeeper.campaign.safety.service;

import java.util.Comparator;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.safety.dto.SafetyTopicRequest;
import com.seanfulton.MythKeeper.campaign.safety.dto.SafetyTopicResponse;
import com.seanfulton.MythKeeper.campaign.safety.entity.SafetyTopic;
import com.seanfulton.MythKeeper.campaign.safety.repository.SafetyTopicRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Lines and veils. Everyone reads them and may add one; nobody learns who did, so a player who wants
 * theirs changed asks a GM or adds another.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SafetyTopicService {

    public static final int MAX_TOPICS = 100;

    private final SafetyTopicRepository repository;

    private final ApplicationEventPublisher events;

    /** Lines first, then by the alphabet: the order says nothing about which one is new. */
    public List<SafetyTopicResponse> list(CampaignAccess access) {
        return repository.findByCampaign(access.campaign()).stream()
                .sorted(Comparator.comparing(SafetyTopic::getKind)
                        .thenComparing(SafetyTopic::getText, String.CASE_INSENSITIVE_ORDER))
                .map(SafetyTopicResponse::of)
                .toList();
    }

    /** Takes the campaign and not who adds it, so that nothing can give them away. */
    @Transactional
    public SafetyTopicResponse add(SafetyTopicRequest request, Campaign campaign) {
        SafetyTopic topic = new SafetyTopic();
        topic.setCampaign(campaign);
        write(topic, request);
        if (repository.findByCampaign(campaign).size() >= MAX_TOPICS) {
            throw new ConflictException("The list is full (" + MAX_TOPICS + "); ask your GM to tidy it up");
        }
        return save(topic);
    }

    @Transactional
    public SafetyTopicResponse update(Long id, SafetyTopicRequest request, CampaignAccess access) {
        SafetyTopic topic = requireEditable(id, access);
        write(topic, request);
        return save(topic);
    }

    @Transactional
    public void delete(Long id, CampaignAccess access) {
        repository.delete(requireEditable(id, access));
        tellTable(access.campaign());
    }

    private void write(SafetyTopic topic, SafetyTopicRequest request) {
        String text = request.text().strip().replaceAll("\\s+", " ");
        boolean taken = repository.findByCampaign(topic.getCampaign()).stream()
                .anyMatch(other -> !other.getId().equals(topic.getId())
                        && other.getKind() == request.kind() && other.getText().equalsIgnoreCase(text));
        if (taken) {
            throw new ConflictException("That is already on the list");
        }
        topic.setKind(request.kind());
        topic.setText(text);
    }

    private SafetyTopicResponse save(SafetyTopic topic) {
        repository.saveAndFlush(topic);
        tellTable(topic.getCampaign());
        return SafetyTopicResponse.of(topic);
    }

    private SafetyTopic requireEditable(Long id, CampaignAccess access) {
        access.requireOwnerOrDm();
        return repository.findByIdAndCampaign(id, access.campaign())
                .orElseThrow(() -> new NotFoundException("Line or veil not found"));
    }

    private void tellTable(Campaign campaign) {
        events.publishEvent(LiveDelivery.toTable(new LiveEvent(LiveEvent.Type.SAFETY_CHANGED, campaign.getPublicId(), null, null)));
    }
}
