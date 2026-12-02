package com.lance.jobtracker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end tests of the REST API: real Spring context, real security
 * filter chain, in-memory H2 database.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApplicationApiTests {

    @Autowired
    private MockMvc mvc;

    private String aliceToken;
    private String bobToken;

    @BeforeEach
    void setUp() throws Exception {
        aliceToken = registerAndLogin();
        bobToken = registerAndLogin();
    }

    // ---------- helpers ----------

    private static String authJson(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    private static String applicationJson(String company, String status) {
        return """
                {"companyName":"%s","role":"Software Developer","status":"%s",
                 "dateApplied":"2026-11-20","notes":"referral","contactName":"Sam"}
                """.formatted(company, status);
    }

    /** Registers a new random user and returns a JWT for them. */
    private String registerAndLogin() throws Exception {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, "password123")))
                .andExpect(status().isCreated());
        return mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, "password123")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    /** Creates an application as the given user and returns its id. */
    private long createApplication(String token, String company) throws Exception {
        MvcResult result = mvc.perform(post("/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(applicationJson(company, "APPLIED")))
                .andExpect(status().isCreated())
                .andReturn();
        Matcher m = Pattern.compile("\"id\"\\s*:\\s*(\\d+)")
                .matcher(result.getResponse().getContentAsString());
        assertTrue(m.find(), "response should contain an id");
        return Long.parseLong(m.group(1));
    }

    // ---------- authentication ----------

    @Test
    void healthEndpointIsPublic() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk());
    }

    @Test
    void requestsWithoutTokenAreRejected() throws Exception {
        mvc.perform(get("/applications")).andExpect(status().isUnauthorized());
    }

    @Test
    void requestsWithInvalidTokenAreRejected() throws Exception {
        mvc.perform(get("/applications").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginWithWrongPasswordFails() throws Exception {
        String email = "carol-" + UUID.randomUUID() + "@example.com";
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, "password123")))
                .andExpect(status().isCreated());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, "wrong-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerRejectsDuplicatesAndBadInput() throws Exception {
        String email = "dave-" + UUID.randomUUID() + "@example.com";
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(authJson(email, "password123"))).andExpect(status().isCreated());
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(authJson(email, "password123"))).andExpect(status().isConflict());
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(authJson("not-an-email", "password123"))).andExpect(status().isBadRequest());
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(authJson("eve@example.com", "short"))).andExpect(status().isBadRequest());
    }

    // ---------- CRUD ----------

    @Test
    void createReadUpdateDelete() throws Exception {
        long id = createApplication(aliceToken, "Shopify");
        String auth = "Bearer " + aliceToken;

        mvc.perform(get("/applications/" + id).header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("Shopify"))
                .andExpect(jsonPath("$.status").value("APPLIED"));

        mvc.perform(put("/applications/" + id).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(applicationJson("Shopify", "INTERVIEW")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INTERVIEW"));

        mvc.perform(get("/applications").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mvc.perform(delete("/applications/" + id).header("Authorization", auth))
                .andExpect(status().isNoContent());
        mvc.perform(get("/applications/" + id).header("Authorization", auth))
                .andExpect(status().isNotFound());
    }

    @Test
    void responsesNeverIncludeUserOrPasswordHash() throws Exception {
        createApplication(aliceToken, "Wealthsimple");
        mvc.perform(get("/applications").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("password"))))
                .andExpect(content().string(not(containsString("\"user\""))));
    }

    // ---------- data isolation between users ----------

    @Test
    void usersOnlySeeTheirOwnApplications() throws Exception {
        createApplication(aliceToken, "Alice Co");
        createApplication(bobToken, "Bob Co");

        mvc.perform(get("/applications").header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].companyName").value("Bob Co"));
    }

    @Test
    void usersCannotReadUpdateOrDeleteOthersApplications() throws Exception {
        long aliceApp = createApplication(aliceToken, "Alice Co");
        String bob = "Bearer " + bobToken;

        mvc.perform(get("/applications/" + aliceApp).header("Authorization", bob))
                .andExpect(status().isNotFound());
        mvc.perform(put("/applications/" + aliceApp).header("Authorization", bob)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(applicationJson("Hacked", "REJECTED")))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/applications/" + aliceApp).header("Authorization", bob))
                .andExpect(status().isNotFound());

        // Alice's application is unchanged.
        mvc.perform(get("/applications/" + aliceApp).header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("Alice Co"))
                .andExpect(jsonPath("$.status").value("APPLIED"));
    }
}
