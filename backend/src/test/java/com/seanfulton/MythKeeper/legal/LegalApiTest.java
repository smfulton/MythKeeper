package com.seanfulton.MythKeeper.legal;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** The legal pages are read before anyone signs up, so their details need no sign-in. */
@SpringBootTest(properties = {"app.legal.operator= Ana Rivera ", "app.legal.contact=", "app.legal.jurisdiction=Ontario, Canada"})
@AutoConfigureMockMvc
class LegalApiTest {

    @Autowired private MockMvc mvc;

    @Test
    void anyone_readsWhoRunsTheSite_withUnsetDetailsNull() throws Exception {
        mvc.perform(get("/api/v1/legal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operator").value("Ana Rivera"))
                .andExpect(jsonPath("$.contact").value(nullValue()))
                .andExpect(jsonPath("$.jurisdiction").value("Ontario, Canada"));
    }
}
