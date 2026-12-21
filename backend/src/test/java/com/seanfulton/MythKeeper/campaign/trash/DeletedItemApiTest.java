package com.seanfulton.MythKeeper.campaign.trash;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** Recently deleted over HTTP and against PostgreSQL: deleted things come back with their links. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DeletedItemApiTest {

    @TestConfiguration
    static class Clocks {
        @Bean
        @Primary
        SettableClock settableClock() {
            return new SettableClock();
        }
    }

    static class SettableClock extends Clock {
        Instant now = Instant.parse("2026-12-01T12:00:00Z");

        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;
    @Autowired private SettableClock clock;

    private User gm;
    private User alice;
    private Campaign campaign;

    @BeforeEach
    void setUp() {
        clock.now = Instant.parse("2026-12-01T12:00:00Z");
        gm = user("gm");
        alice = user("alice");
        campaign = new Campaign();
        campaign.setName("The Hollow King");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(alice, CampaignRole.PLAYER);
    }

    @Test
    void aDeletedLocationComesBack_withWhatWasInIt() throws Exception {
        String region = create("/locations", "{\"name\": \"The Vale\"}");
        String town = create("/locations", "{\"name\": \"Thornwick\", \"parentId\": \"" + region + "\", \"gmNotes\": \"Cursed\"}");
        String inn = create("/locations", "{\"name\": \"The Gilded Goose\", \"parentId\": \"" + town + "\"}");
        String mayor = create("/npcs", "{\"name\": \"Mayor Bell\", \"locationId\": \"" + town + "\"}");
        String quest = create("/quests", "{\"title\": \"Lift the curse\", \"giverNpcId\": \"" + mayor + "\", \"locationId\": \"" + town + "\"}");

        send(gm, delete(url("/locations/" + town)), null).andExpect(status().isNoContent());
        send(gm, get(url("/locations/" + inn)), null).andExpect(jsonPath("$.parentId").value(region));
        send(gm, get(url("/deleted")), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(town))
                .andExpect(jsonPath("$[0].kind").value("LOCATION"))
                .andExpect(jsonPath("$[0].title").value("Thornwick"))
                .andExpect(jsonPath("$[0].detail").value("3 things were in it; they go back in"))
                .andExpect(jsonPath("$[0].deletedBy").value("gm"))
                .andExpect(jsonPath("$[0].keptUntil").value("2026-12-31T12:00:00Z"));
        send(alice, get(url("/deleted")), null).andExpect(status().isForbidden());
        send(alice, post(url("/deleted/" + town + "/restore")), null).andExpect(status().isForbidden());

        send(gm, post(url("/deleted/" + town + "/restore")), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Thornwick"))
                .andExpect(jsonPath("$.note").isEmpty());
        send(gm, get(url("/locations/" + town)), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentId").value(region))
                .andExpect(jsonPath("$.gmNotes").value("Cursed"));
        send(gm, get(url("/locations/" + inn)), null).andExpect(jsonPath("$.parentId").value(town));
        send(gm, get(url("/npcs/" + mayor)), null).andExpect(jsonPath("$.locationId").value(town));
        send(gm, get(url("/quests/" + quest)), null).andExpect(jsonPath("$.locationId").value(town));
        send(gm, get(url("/deleted")), null).andExpect(jsonPath("$.length()").value(0));
        send(gm, post(url("/deleted/" + town + "/restore")), null).andExpect(status().isNotFound());
    }

    @Test
    void anNpcAndAQuest_comeBackLinked() throws Exception {
        String mayor = create("/npcs", "{\"name\": \"Mayor Bell\", \"visibility\": \"GM_ONLY\"}");
        String quest = create("/quests", "{\"title\": \"Lift the curse\", \"giverNpcId\": \"" + mayor + "\"}");

        send(gm, delete(url("/npcs/" + mayor)), null).andExpect(status().isNoContent());
        send(gm, get(url("/quests/" + quest)), null).andExpect(jsonPath("$.giverNpcId").isEmpty());
        send(gm, delete(url("/quests/" + quest)), null).andExpect(status().isNoContent());
        send(gm, get(url("/deleted")), null)
                .andExpect(jsonPath("$[0].kind").value("QUEST"))
                .andExpect(jsonPath("$[1].kind").value("NPC"))
                .andExpect(jsonPath("$[1].detail").value("Its map tokens won't come back"));

        // The quest first: its giver isn't back yet, so it comes back without one; bringing the NPC back fills it.
        send(gm, post(url("/deleted/" + quest + "/restore")), null).andExpect(status().isOk());
        send(gm, post(url("/deleted/" + mayor + "/restore")), null).andExpect(status().isOk());
        send(gm, get(url("/npcs/" + mayor)), null).andExpect(jsonPath("$.visibility").value("GM_ONLY"));
        send(gm, get(url("/quests/" + quest)), null).andExpect(jsonPath("$.giverNpcId").value(mayor));
    }

    @Test
    void aSessionComesBack_underANewNumberIfItsWasTaken() throws Exception {
        String first = create("/sessions", "{\"title\": \"The road\", \"summary\": \"We left town\"}");
        String journal = create("/journal", "{\"title\": \"Day one\", \"body\": \"Tired\", \"shared\": false, \"sessionId\": \"" + first + "\"}");
        send(gm, delete(url("/sessions/" + first)), null).andExpect(status().isNoContent());
        create("/sessions", "{\"sessionNumber\": 1, \"title\": \"A new start\"}");

        send(gm, post(url("/deleted/" + first + "/restore")), null)
                .andExpect(jsonPath("$.title").value("Session 2: The road"))
                .andExpect(jsonPath("$.note").value("Session 1 was taken, so it is session 2 now."));
        send(gm, get(url("/sessions/" + first)), null)
                .andExpect(jsonPath("$.sessionNumber").value(2))
                .andExpect(jsonPath("$.summary").value("We left town"));
        send(gm, get(url("/journal")), null).andExpect(jsonPath("$[?(@.id == '" + journal + "')].session.id").value(first));
    }

    @Test
    void itGoesForGood_byHandOrAfterThirtyDays() throws Exception {
        String a = create("/quests", "{\"title\": \"A\"}");
        String b = create("/quests", "{\"title\": \"B\"}");
        send(gm, delete(url("/quests/" + a)), null);
        send(gm, delete(url("/quests/" + b)), null);

        send(alice, delete(url("/deleted/" + a)), null).andExpect(status().isForbidden());
        send(gm, delete(url("/deleted/" + a)), null).andExpect(status().isNoContent());
        send(gm, delete(url("/deleted/" + a)), null).andExpect(status().isNotFound());
        send(gm, get(url("/deleted")), null).andExpect(jsonPath("$.length()").value(1));

        clock.now = clock.now.plus(Duration.ofDays(30)).plusSeconds(1);
        send(gm, get(url("/deleted")), null).andExpect(jsonPath("$.length()").value(0));
        send(gm, post(url("/deleted/" + b + "/restore")), null).andExpect(status().isNotFound());
    }

    // --- Helpers ---

    private String create(String path, String body) throws Exception {
        String response = send(gm, post(url(path)), body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private String url(String path) {
        return "/api/v1/campaigns/" + campaign.getPublicId() + path;
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        em.flush();
        em.clear();
        request.header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername()));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request);
    }

    private void member(User user, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setId(new CampaignMemberId(campaign.getId(), user.getId()));
        member.setCampaign(em.getReference(Campaign.class, campaign.getId()));
        member.setUser(em.getReference(User.class, user.getId()));
        member.setRole(role);
        em.persist(member);
        em.flush();
    }

    private User user(String name) {
        User user = new User();
        user.setUsername(name + "_" + System.nanoTime());
        user.setEmail(user.getUsername() + "@example.test");
        user.setPasswordHash("x");
        user.setDisplayName(name);
        user.setEnabled(true);
        em.persist(user);
        return user;
    }
}
