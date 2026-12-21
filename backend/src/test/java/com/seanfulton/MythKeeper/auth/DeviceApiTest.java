package com.seanfulton.MythKeeper.auth;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.Cookie;

/** Signed-in devices over HTTP, against PostgreSQL: who is listed, and that signing out works at once. */
@SpringBootTest
@AutoConfigureMockMvc
class DeviceApiTest {

    private static final String PASSWORD = "right-password-1";
    private static final String LAPTOP = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0";
    private static final String PHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.5 Mobile/15E148 Safari/604.1";
    private static final String DEVICES = "/api/v1/users/me/devices";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder encoder;

    private String ana;
    private String ben;

    /** What a device holds: the access token and the refresh cookie. */
    private record Device(String token, Cookie cookie) {}

    @BeforeEach
    void setUp() {
        ana = "Ana" + System.nanoTime();
        ben = "Ben" + System.nanoTime();
        for (String name : new String[] {ana, ben}) {
            jdbc.update("insert into app_user (username, email, password_hash, display_name, enabled, created_at) values (?, ?, ?, 'X', true, now())",
                    name, name + "@example.test", encoder.encode(PASSWORD));
        }
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from app_user where username in (?, ?)", ana, ben);
    }

    @Test
    void lists_onlyMyDevices_thisOneFirst() throws Exception {
        Device laptop = signIn(ana, LAPTOP);
        signIn(ana, PHONE);
        signIn(ben, PHONE);

        as(laptop, get(DEVICES)).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("Firefox on Windows"))
                .andExpect(jsonPath("$[0].current").value(true))
                .andExpect(jsonPath("$[1].name").value("Safari on iPhone"))
                .andExpect(jsonPath("$[1].current").value(false));
        mvc.perform(get(DEVICES)).andExpect(status().isUnauthorized());
    }

    @Test
    void signingOutADevice_stopsItsAccessTokenAndItsCookie_atOnce() throws Exception {
        Device laptop = signIn(ana, LAPTOP);
        Device phone = signIn(ana, PHONE);
        as(phone, get("/api/v1/users/me")).andExpect(status().isOk());

        String id = JsonPath.read(as(laptop, get(DEVICES)).andReturn().getResponse().getContentAsString(), "$[1].id");
        as(laptop, delete(DEVICES + "/" + id)).andExpect(status().isNoContent());

        as(phone, get("/api/v1/users/me")).andExpect(status().isUnauthorized());
        renew(phone).andExpect(status().isUnauthorized());
        as(laptop, get(DEVICES)).andExpect(jsonPath("$", hasSize(1)));
        as(laptop, delete(DEVICES + "/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void someoneElsesDevice_isNotFound_andStaysSignedIn() throws Exception {
        Device mine = signIn(ana, LAPTOP);
        Device bens = signIn(ben, PHONE);
        String id = JsonPath.read(as(bens, get(DEVICES)).andReturn().getResponse().getContentAsString(), "$[0].id");

        as(mine, delete(DEVICES + "/" + id)).andExpect(status().isNotFound());
        as(mine, delete(DEVICES + "/" + UUID.randomUUID())).andExpect(status().isNotFound());
        as(bens, get("/api/v1/users/me")).andExpect(status().isOk());
    }

    @Test
    void everywhereElse_keepsThisDevice_andEverywhere_doesNot() throws Exception {
        Device laptop = signIn(ana, LAPTOP);
        Device phone = signIn(ana, PHONE);
        Device bens = signIn(ben, PHONE);

        as(laptop, delete(DEVICES).param("keepThis", "true")).andExpect(status().isNoContent())
                .andExpect(header().doesNotExist("Set-Cookie"));
        as(phone, get("/api/v1/users/me")).andExpect(status().isUnauthorized());
        as(laptop, get("/api/v1/users/me")).andExpect(status().isOk());

        as(laptop, delete(DEVICES)).andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
        as(laptop, get("/api/v1/users/me")).andExpect(status().isUnauthorized());
        renew(laptop).andExpect(status().isUnauthorized());
        as(bens, get("/api/v1/users/me")).andExpect(status().isOk());
    }

    @Test
    void renewing_keepsTheDeviceAndItsId() throws Exception {
        Device laptop = signIn(ana, LAPTOP);
        String before = as(laptop, get(DEVICES)).andReturn().getResponse().getContentAsString();

        Device renewed = device(renew(laptop).andExpect(status().isOk()));

        String after = as(renewed, get(DEVICES)).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].current").value(true)).andReturn().getResponse().getContentAsString();
        assertEquals(JsonPath.<String>read(before, "$[0].id"), JsonPath.<String>read(after, "$[0].id"));
        assertEquals(JsonPath.<String>read(before, "$[0].signedInAt"), JsonPath.<String>read(after, "$[0].signedInAt"));
    }

    private Device signIn(String name, String userAgent) throws Exception {
        return device(mvc.perform(post("/api/v1/auth/login").header("User-Agent", userAgent)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + name + "\",\"password\":\"" + PASSWORD + "\"}")).andExpect(status().isOk()));
    }

    private ResultActions renew(Device device) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh").header("User-Agent", LAPTOP).cookie(device.cookie()));
    }

    private static Device device(ResultActions result) throws Exception {
        MockHttpServletResponse response = result.andReturn().getResponse();
        return new Device(JsonPath.read(response.getContentAsString(), "$.token"), response.getCookie("mk_refresh"));
    }

    private ResultActions as(Device device, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + device.token()).cookie(device.cookie()));
    }
}
