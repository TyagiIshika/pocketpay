package com.ishika.pocketpay;

import com.fasterxml.jackson.databind.JsonNode;
import com.ishika.pocketpay.topup.WebhookController;
import com.ishika.pocketpay.topup.WebhookSigner;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WebhookIntegrationTest extends IntegrationTestBase {

    @Autowired
    private WebhookSigner signer;

    private String createOrder(Account acc, String rupees) throws Exception {
        JsonNode order = read(mvc.perform(post("/api/topups").header("Authorization", bearer(acc))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": " + rupees + "}"))
                .andExpect(status().isCreated()));
        return order.get("orderId").asText();
    }

    private ResultActions webhook(String body, String signature) throws Exception {
        var request = post("/api/webhooks/payment").contentType(MediaType.APPLICATION_JSON).content(body);
        if (signature != null) {
            request.header(WebhookController.SIGNATURE_HEADER, signature);
        }
        return mvc.perform(request);
    }

    private static String event(String orderId, String status, long amountPaise) {
        return "{\"orderId\":\"" + orderId + "\",\"status\":\"" + status
                + "\",\"gatewayRef\":\"gw_1\",\"amountPaise\":" + amountPaise + "}";
    }

    @Test
    void validWebhookCreditsWalletExactlyOnceEvenIfDelivered3Times() throws Exception {
        Account acc = registerParent();
        String orderId = createOrder(acc, "300");
        String body = event(orderId, "SUCCESS", 30000);
        String sig = signer.sign(body);

        webhook(body, sig).andExpect(status().isOk()).andExpect(jsonPath("$.processedNow").value(true));
        webhook(body, sig).andExpect(status().isOk()).andExpect(jsonPath("$.processedNow").value(false));
        webhook(body, sig).andExpect(status().isOk()).andExpect(jsonPath("$.processedNow").value(false));

        assertThat(balance(acc)).isEqualByComparingTo("300");
        mvc.perform(get("/api/topups/" + orderId).header("Authorization", bearer(acc)))
                .andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    void forgedOrTamperedWebhookIsRejected() throws Exception {
        Account acc = registerParent();
        String orderId = createOrder(acc, "300");
        String body = event(orderId, "SUCCESS", 30000);

        webhook(body, "deadbeef").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_SIGNATURE"));
        webhook(body, null).andExpect(status().isUnauthorized());

        // Signature asli body ka hai, par body me amount badal diya
        String tampered = event(orderId, "SUCCESS", 9_999_900);
        webhook(tampered, signer.sign(body)).andExpect(status().isUnauthorized());

        assertThat(balance(acc)).isEqualByComparingTo("0");
    }

    @Test
    void amountMismatchIsRejectedEvenWithValidSignature() throws Exception {
        Account acc = registerParent();
        String orderId = createOrder(acc, "300");
        String body = event(orderId, "SUCCESS", 100);
        webhook(body, signer.sign(body)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("AMOUNT_MISMATCH"));
        assertThat(balance(acc)).isEqualByComparingTo("0");
    }

    @Test
    void failedPaymentDoesNotCreditAndCannotBeFlippedLater() throws Exception {
        Account acc = registerParent();
        String orderId = createOrder(acc, "300");
        String failed = event(orderId, "FAILED", 30000);
        webhook(failed, signer.sign(failed)).andExpect(status().isOk());

        String success = event(orderId, "SUCCESS", 30000);
        webhook(success, signer.sign(success)).andExpect(jsonPath("$.processedNow").value(false))
                .andExpect(jsonPath("$.orderStatus").value("FAILED"));
        assertThat(balance(acc)).isEqualByComparingTo("0");
    }

    @Test
    void userCannotPaySomeoneElsesOrder() throws Exception {
        Account owner = registerParent();
        Account attacker = registerParent();
        String orderId = createOrder(owner, "300");
        mvc.perform(post("/api/mock-gateway/orders/" + orderId + "/pay").header("Authorization", bearer(attacker)))
                .andExpect(status().isNotFound());
    }
}
