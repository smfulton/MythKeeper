package com.seanfulton.MythKeeper.campaign.sample;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.backup.CampaignBackup;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;
import jakarta.validation.Validator;
import tools.jackson.databind.json.JsonMapper;

/** The sample campaign arrives whole. Against PostgreSQL, rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SampleCampaignApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;
    @Autowired private JsonMapper mapper;
    @Autowired private Validator validator;

    private User gm;
    private String base;

    @BeforeEach
    void setUp() throws Exception {
        gm = new User();
        gm.setUsername("gm_" + System.nanoTime());
        gm.setEmail(gm.getUsername() + "@example.test");
        gm.setPasswordHash("x");
        gm.setDisplayName("gm");
        em.persist(gm);
        em.flush();
        base = "/api/v1/campaigns/" + JsonPath.read(send(post("/api/v1/campaigns/sample")), "$.id");
        em.flush();
        em.clear();
    }

    /** An import leaves out what a sheet refuses, without a word: here nothing may go missing. */
    @Test
    void theFileIsValid_andNoSheetValueIsLost() throws Exception {
        SampleFile file = mapper.readValue(new ClassPathResource("sample/campaign.json").getContentAsByteArray(), SampleFile.class);
        assertThat(validator.validate(file.backup())).isEmpty();
        CampaignBackup made = mapper.readValue(send(get(base + "/export")), CampaignBackup.class);
        assertThat(made.characters()).hasSize(5);
        for (CampaignBackup.Hero hero : file.backup().characters()) {
            CampaignBackup.Hero got = made.characters().stream().filter(other -> other.name().equals(hero.name())).findFirst().orElseThrow();
            assertThat(got.template()).isEqualTo("fifth-edition");
            assertThat(mapper.readTree(mapper.writeValueAsString(got.sheet()))).as(hero.name())
                    .isEqualTo(mapper.readTree(mapper.writeValueAsString(hero.sheet())));
        }
        assertThat(made.locations()).hasSameSizeAs(file.backup().locations());
        assertThat(made.npcs()).hasSameSizeAs(file.backup().npcs());
        assertThat(made.quests()).hasSameSizeAs(file.backup().quests());
        assertThat(made.sessions()).extracting(session -> session.playedOn() == null).containsExactly(false, false, false, true);
    }

    @Test
    void mapsHandoutsLootAndJournal_areThere() throws Exception {
        String maps = send(get(base + "/maps"));
        assertThat(JsonPath.<List<String>>read(maps, "$[*].name")).containsExactlyInAnyOrder("Reedmere", "Lantern Road", "The Sunken Chapel");
        assertThat(JsonPath.<List<Object>>read(maps, "$[*].location")).doesNotContainNull();
        String chapel = JsonPath.<List<String>>read(maps, "$[?(@.name == 'The Sunken Chapel')].id").get(0);
        List<Map<String, Object>> tokens = JsonPath.read(send(get(base + "/maps/" + chapel + "/tokens")), "$");
        assertThat(tokens).hasSize(13);
        // The surprises are hidden; the party isn't.
        assertThat(tokens).allSatisfy(token -> assertThat(token.get("hidden")).isEqualTo(!"PC".equals(token.get("kind"))));

        String handouts = send(get(base + "/handouts"));
        assertThat(JsonPath.<List<Object>>read(handouts, "$[*]")).hasSize(5);
        String loot = send(get(base + "/loot"));
        assertThat(JsonPath.<List<Object>>read(loot, "$.stash.items")).hasSize(3);
        assertThat(JsonPath.<List<Object>>read(loot, "$.treasures")).hasSize(2);
        assertThat(JsonPath.<List<Object>>read(loot, "$.treasures[*].items[*]")).hasSize(4);
        assertThat(JsonPath.<List<Boolean>>read(send(get(base + "/journal")), "$[*].shared")).containsExactlyInAnyOrder(true, false);
    }

    @Test
    void askingAgain_opensTheSame_andItIsNoFirstCampaign() throws Exception {
        assertThat("/api/v1/campaigns/" + JsonPath.<String>read(send(post("/api/v1/campaigns/sample")), "$.id")).isEqualTo(base);
        assertThat(JsonPath.<Object>read(send(get("/api/v1/users/me/first-steps")), "$.campaign")).isNull();

        // A copy is a campaign like any other.
        String copy = send(post(base + "/duplicate").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Mine\"}"));
        assertThat(JsonPath.<Boolean>read(copy, "$.sample")).isFalse();
        assertThat(JsonPath.<String>read(send(get("/api/v1/users/me/first-steps")), "$.campaign.name")).isEqualTo("Mine");
        assertThat(Set.copyOf(JsonPath.<List<Boolean>>read(send(get("/api/v1/campaigns")), "$[*].sample"))).containsExactlyInAnyOrder(true, false);
    }

    private String send(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + jwtService.generateToken(gm.getUsername())))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }
}
