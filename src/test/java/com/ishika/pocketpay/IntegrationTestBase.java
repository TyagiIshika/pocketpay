package com.ishika.pocketpay;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sab integration tests ka common setup. Asli HTTP layer (security, validation, JSON) ke through test hota hai.
 * Rate limit test me bada rakha hai taaki baaki tests usse na takraye (uska alag test hai).
 */
@SpringBootTest(properties = "pocketpay.rate-limit.transfers-per-minute=10000")
@AutoConfigureMockMvc
public abstract class IntegrationTestBase {

    // Har test naye phone numbers use kare, taaki tests ek doosre ka data na chhede
    private static final AtomicLong PHONE = new AtomicLong(9000000000L);

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    protected record Account(Long id, String phone, String token) {
    }

    protected static String nextPhone() {
        return String.valueOf(PHONE.incrementAndGet());
    }

    protected Account registerParent() throws Exception {
        return register("PARENT", null);
    }

    protected Account registerTeen(Account parent) throws Exception {
        return register("TEEN", parent.phone());
    }

    private Account register(String role, String parentPhone) throws Exception {
        String phone = nextPhone();
        var body = new java.util.HashMap<String, Object>(Map.of(
                "name", role.equals("PARENT") ? "Parent " + phone : "Teen " + phone,
                "phone", phone, "password", "secret123", "role", role));
        if (parentPhone != null) {
            body.put("parentPhone", parentPhone);
        }
        JsonNode res = read(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isCreated()));
        return new Account(res.get("userId").asLong(), phone, res.get("accessToken").asText());
    }

    /** Order banao aur mock gateway se pay karo = wallet me paisa */
    protected void topUp(Account acc, String rupees) throws Exception {
        JsonNode order = read(mvc.perform(post("/api/topups").header("Authorization", bearer(acc))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": " + rupees + "}"))
                .andExpect(status().isCreated()));
        mvc.perform(post("/api/mock-gateway/orders/" + order.get("orderId").asText() + "/pay")
                .header("Authorization", bearer(acc))).andExpect(status().isOk());
    }

    protected ResultActions transfer(Account from, String toPhone, String rupees, String category, String key)
            throws Exception {
        return mvc.perform(post("/api/transfers").header("Authorization", bearer(from))
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("toPhone", toPhone, "amount", new BigDecimal(rupees),
                        "category", category, "note", "test"))));
    }

    protected ResultActions transfer(Account from, String toPhone, String rupees, String category) throws Exception {
        return transfer(from, toPhone, rupees, category, UUID.randomUUID().toString());
    }

    protected BigDecimal balance(Account acc) throws Exception {
        JsonNode res = read(mvc.perform(get("/api/wallet").header("Authorization", bearer(acc)))
                .andExpect(status().isOk()));
        return res.get("balance").decimalValue();
    }

    protected JsonNode read(ResultActions actions) throws Exception {
        return json.readTree(actions.andReturn().getResponse().getContentAsString());
    }

    protected static String bearer(Account acc) {
        return "Bearer " + acc.token();
    }
}
