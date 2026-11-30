package com.ishika.pocketpay;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentFlowIntegrationTest extends IntegrationTestBase {

    @Test
    void topUpThenTransferMovesMoneyAndKeepsLedgerBalanced() throws Exception {
        Account parent = registerParent();
        Account teen = registerTeen(parent);

        topUp(parent, "1000");
        assertThat(balance(parent)).isEqualByComparingTo("1000");

        transfer(parent, teen.phone(), "250.50", "FRIENDS")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.balanceAfter").value(749.50))
                .andExpect(jsonPath("$.replayed").value(false));

        assertThat(balance(parent)).isEqualByComparingTo("749.50");
        assertThat(balance(teen)).isEqualByComparingTo("250.50");

        // Statement me latest entry upar, aur counterparty ka naam dikhna chahiye
        mvc.perform(get("/api/wallet/statement").header("Authorization", bearer(teen)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].direction").value("CREDIT"))
                .andExpect(jsonPath("$.items[0].amount").value(250.50))
                .andExpect(jsonPath("$.items[0].counterparty").value("Parent " + parent.phone() + " (" + parent.phone() + ")"));

        mvc.perform(get("/api/admin/reconciliation").header("Authorization", bearer(parent)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.healthy").value(true))
                .andExpect(jsonPath("$.ledgerNetTotal").value(0.0));
    }

    @Test
    void retryWithSameIdempotencyKeyDoesNotChargeTwice() throws Exception {
        Account a = registerParent();
        Account b = registerParent();
        topUp(a, "500");

        JsonNode first = read(transfer(a, b.phone(), "100", "OTHER", "pay-123").andExpect(status().isCreated()));
        JsonNode retry = read(transfer(a, b.phone(), "100", "OTHER", "pay-123").andExpect(status().isOk()));

        assertThat(retry.get("transactionId").asText()).isEqualTo(first.get("transactionId").asText());
        assertThat(retry.get("replayed").asBoolean()).isTrue();
        assertThat(balance(a)).isEqualByComparingTo("400");
        assertThat(balance(b)).isEqualByComparingTo("100");
    }

    @Test
    void reusingIdempotencyKeyForDifferentPaymentIsRejected() throws Exception {
        Account a = registerParent();
        Account b = registerParent();
        topUp(a, "500");

        transfer(a, b.phone(), "100", "OTHER", "key-x").andExpect(status().isCreated());
        transfer(a, b.phone(), "200", "OTHER", "key-x")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void transferFailsCleanlyOnInsufficientBalance() throws Exception {
        Account a = registerParent();
        Account b = registerParent();
        topUp(a, "50");

        transfer(a, b.phone(), "50.01", "OTHER")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_BALANCE"));
        assertThat(balance(a)).isEqualByComparingTo("50");
        assertThat(balance(b)).isEqualByComparingTo("0");
    }

    @Test
    void validationErrors() throws Exception {
        Account a = registerParent();
        topUp(a, "100");

        transfer(a, a.phone(), "10", "OTHER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SELF_TRANSFER"));
        transfer(a, "123", "10", "OTHER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        transfer(a, nextPhone(), "10", "OTHER")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        transfer(a, registerParent().phone(), "10.001", "OTHER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_AMOUNT"));

        // Idempotency-Key header hi nahi bheja
        mvc.perform(post("/api/transfers").header("Authorization", bearer(a))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toPhone\":\"9999999999\",\"amount\":10,\"category\":\"OTHER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MISSING_IDEMPOTENCY_KEY"));
    }

    @Test
    void securityRules() throws Exception {
        mvc.perform(get("/api/wallet")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/wallet").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());

        Account parent = registerParent();
        Account teen = registerTeen(parent);
        // Teen parent wale endpoints nahi khol sakta
        mvc.perform(get("/api/parent/teens").header("Authorization", bearer(teen)))
                .andExpect(status().isForbidden());

        // Ek parent doosre parent ke teen ka statement nahi dekh sakta
        Account otherParent = registerParent();
        mvc.perform(get("/api/parent/teens/" + teen.id() + "/statement").header("Authorization", bearer(otherParent)))
                .andExpect(status().isNotFound());

        // Galat password
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + parent.phone() + "\",\"password\":\"wrong-pass\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void duplicatePhoneAndTeenWithoutParentAreRejected() throws Exception {
        Account parent = registerParent();
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"phone\":\"" + parent.phone()
                                + "\",\"password\":\"secret123\",\"role\":\"PARENT\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"T\",\"phone\":\"" + nextPhone()
                                + "\",\"password\":\"secret123\",\"role\":\"TEEN\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void balanceIsZeroForNewUser() throws Exception {
        assertThat(balance(registerParent())).isEqualByComparingTo(BigDecimal.ZERO);
    }
}
