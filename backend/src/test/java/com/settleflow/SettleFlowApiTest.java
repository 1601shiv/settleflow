package com.settleflow;

import com.settleflow.repository.ExpenseGroupRepository;
import com.settleflow.repository.ExpenseRepository;
import com.settleflow.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class SettleFlowApiTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private ExpenseGroupRepository groupRepository;

    @Autowired
    private UserRepository userRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        expenseRepository.deleteAll();
        groupRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void fullFlowRegisterGroupExpenseSimplifyAndSettle() throws Exception {
        String aliceToken = register("Alice", "alice@test.com", "alice@okicici");
        long aliceId = getUserId("alice@test.com");
        String bobToken = register("Bob", "bob@test.com", "bob@okhdfcbank");
        long bobId = getUserId("bob@test.com");
        register("Carol", "carol@test.com", "carol@okaxis");
        long carolId = getUserId("carol@test.com");
        String outsiderToken = register("Outsider", "out@test.com", null);

        // Create group
        MvcResult groupRes = mockMvc.perform(post("/api/groups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Weekend Trip",
                                  "memberEmails": ["bob@test.com", "carol@test.com"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.members.length()").value(3))
                .andReturn();

        long groupId = objectMapper.readTree(groupRes.getResponse().getContentAsString()).get("id").asLong();

        // Non-member should get 403
        mockMvc.perform(get("/api/groups/" + groupId + "/simplify")
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        // Add equal expense (100.00 / 3 = 33.34 + 33.33 + 33.33)
        mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Cab Ride",
                                  "totalAmount": 100.00,
                                  "paidByUserId": %d,
                                  "splitType": "EQUAL"
                                }
                                """.formatted(aliceId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.splits.length()").value(3));

        // Add custom expense paid by Bob
        mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Hotel",
                                  "totalAmount": 200.00,
                                  "paidByUserId": %d,
                                  "splitType": "CUSTOM",
                                  "customSplits": [
                                    {"userId": %d, "owedAmount": 120.00},
                                    {"userId": %d, "owedAmount": 80.00}
                                  ]
                                }
                                """.formatted(bobId, aliceId, carolId)))
                .andExpect(status().isCreated());

        // Simplify debts (4 raw IOUs -> 2 simplified transfers)
        MvcResult simplifyRes = mockMvc.perform(get("/api/groups/" + groupId + "/simplify")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rawTransactionCount").value(4))
                .andExpect(jsonPath("$.simplifiedTransactionCount").value(2))
                .andReturn();

        JsonNode transfers = objectMapper.readTree(simplifyRes.getResponse().getContentAsString())
                .get("simplifiedTransactions");
        assertThat(transfers).hasSize(2);

        // Settle all transfers
        for (JsonNode tx : transfers) {
            mockMvc.perform(post("/api/groups/" + groupId + "/settle")
                            .header("Authorization", "Bearer " + aliceToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "fromUserId": %d,
                                      "toUserId": %d,
                                      "amount": %s
                                    }
                                    """.formatted(
                                    tx.get("fromUser").get("id").asLong(),
                                    tx.get("toUser").get("id").asLong(),
                                    tx.get("amount").asText())))
                    .andExpect(status().isOk());
        }

        // Everything should now be settled
        mockMvc.perform(get("/api/groups/" + groupId + "/simplify")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simplifiedTransactionCount").value(0));
    }

    @Test
    void editAndDeleteExpenseRecalculatesDebts() throws Exception {
        String aliceToken = register("Alice", "alice2@test.com", "alice@okicici");
        long aliceId = getUserId("alice2@test.com");
        register("Bob", "bob2@test.com", "bob@okhdfcbank");
        long bobId = getUserId("bob2@test.com");

        MvcResult groupRes = mockMvc.perform(post("/api/groups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Lunch",
                                  "memberEmails": ["bob2@test.com"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        long groupId = objectMapper.readTree(groupRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult expRes = mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Pizza",
                                  "totalAmount": 200.00,
                                  "paidByUserId": %d,
                                  "splitType": "EQUAL"
                                }
                                """.formatted(aliceId)))
                .andExpect(status().isCreated())
                .andReturn();

        long expenseId = objectMapper.readTree(expRes.getResponse().getContentAsString()).get("id").asLong();

        // Update expense to 400.00 paid by Bob
        mockMvc.perform(put("/api/groups/" + groupId + "/expenses/" + expenseId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Pizza & Drinks",
                                  "totalAmount": 400.00,
                                  "paidByUserId": %d,
                                  "splitType": "EQUAL"
                                }
                                """.formatted(bobId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Pizza & Drinks"))
                .andExpect(jsonPath("$.totalAmount").value(400.0));

        mockMvc.perform(get("/api/groups/" + groupId + "/simplify")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simplifiedTransactions[0].fromUser.id").value(aliceId))
                .andExpect(jsonPath("$.simplifiedTransactions[0].toUser.id").value(bobId))
                .andExpect(jsonPath("$.simplifiedTransactions[0].amount").value(200.0));

        // Delete expense -> debts become 0
        mockMvc.perform(delete("/api/groups/" + groupId + "/expenses/" + expenseId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/groups/" + groupId + "/simplify")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simplifiedTransactionCount").value(0));
    }

    @Test
    void removeMemberFromExpenseResplitsRemainingShares() throws Exception {
        String aliceToken = register("Alice", "alice3@test.com", "alice@okicici");
        long aliceId = getUserId("alice3@test.com");
        register("Bob", "bob3@test.com", "bob@okhdfcbank");
        long bobId = getUserId("bob3@test.com");
        register("Carol", "carol3@test.com", "carol@okaxis");
        long carolId = getUserId("carol3@test.com");

        MvcResult groupRes = mockMvc.perform(post("/api/groups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Dinner",
                                  "memberEmails": ["bob3@test.com", "carol3@test.com"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        long groupId = objectMapper.readTree(groupRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult expRes = mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Thali",
                                  "totalAmount": 300.00,
                                  "paidByUserId": %d,
                                  "splitType": "EQUAL"
                                }
                                """.formatted(aliceId)))
                .andExpect(status().isCreated())
                .andReturn();

        long expenseId = objectMapper.readTree(expRes.getResponse().getContentAsString()).get("id").asLong();

        // Remove Carol -> 300.00 resplit equally between Alice & Bob (150.00 each)
        mockMvc.perform(delete("/api/groups/" + groupId + "/expenses/" + expenseId + "/members/" + carolId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.splits.length()").value(2))
                .andExpect(jsonPath("$.splits[0].owedAmount").value(150.0));

        // Remove Bob -> 300.00 assigned only to Alice
        mockMvc.perform(delete("/api/groups/" + groupId + "/expenses/" + expenseId + "/members/" + bobId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.splits.length()").value(1));

        // Removing the last remaining participant (Alice) should return 400
        mockMvc.perform(delete("/api/groups/" + groupId + "/expenses/" + expenseId + "/members/" + aliceId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteGroupRemovesGroupAndItsExpenses() throws Exception {
        String aliceToken = register("Alice", "alice4@test.com", "alice@okicici");
        long aliceId = getUserId("alice4@test.com");
        register("Bob", "bob4@test.com", "bob@okhdfcbank");
        String outsiderToken = register("Outsider", "out4@test.com", null);

        MvcResult groupRes = mockMvc.perform(post("/api/groups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Temp Group",
                                  "memberEmails": ["bob4@test.com"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        long groupId = objectMapper.readTree(groupRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Snacks",
                                  "totalAmount": 100.00,
                                  "paidByUserId": %d,
                                  "splitType": "EQUAL"
                                }
                                """.formatted(aliceId)))
                .andExpect(status().isCreated());

        // Non-member cannot delete the group
        mockMvc.perform(delete("/api/groups/" + groupId)
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        // Member deletes the group along with its expenses
        mockMvc.perform(delete("/api/groups/" + groupId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/groups/" + groupId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound());
    }

    private String register(String name, String email, String upiId) throws Exception {
        String upiJson = upiId == null ? "null" : "\"" + upiId + "\"";
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "%s",
                                  "password": "password123",
                                  "upiId": %s
                                }
                                """.formatted(name, email, upiJson)))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    private long getUserId(String email) {
        return userRepository.findByEmailIgnoreCase(email).orElseThrow().getId();
    }
}
