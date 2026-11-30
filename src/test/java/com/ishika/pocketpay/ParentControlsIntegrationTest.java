package com.ishika.pocketpay;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ParentControlsIntegrationTest extends IntegrationTestBase {

    private void setControls(Account parent, Account teen, String body) throws Exception {
        mvc.perform(put("/api/parent/teens/" + teen.id() + "/controls").header("Authorization", bearer(parent))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    @Test
    void dailyLimitIsEnforcedAcrossPayments() throws Exception {
        Account parent = registerParent();
        Account teen = registerTeen(parent);
        Account shop = registerParent();
        topUp(teen, "5000");
        setControls(parent, teen, "{\"dailyLimit\": 500, \"frozen\": false}");

        transfer(teen, shop.phone(), "300", "FOOD").andExpect(status().isCreated());
        transfer(teen, shop.phone(), "250", "FOOD")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DAILY_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.message").value("Daily limit reached. You can spend Rs 200.00 more today"));
        transfer(teen, shop.phone(), "200", "FOOD").andExpect(status().isCreated());

        assertThat(balance(teen)).isEqualByComparingTo("4500");
    }

    @Test
    void blockedCategoryPerTxnLimitAndFreeze() throws Exception {
        Account parent = registerParent();
        Account teen = registerTeen(parent);
        Account friend = registerParent();
        topUp(teen, "1000");

        setControls(parent, teen,
                "{\"dailyLimit\": 1000, \"perTransactionLimit\": 100, \"frozen\": false, \"blockedCategories\": [\"GAMING\"]}");

        transfer(teen, friend.phone(), "50", "GAMING")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CATEGORY_BLOCKED"));
        transfer(teen, friend.phone(), "150", "FOOD")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PER_TRANSACTION_LIMIT_EXCEEDED"));
        transfer(teen, friend.phone(), "100", "FOOD").andExpect(status().isCreated());

        setControls(parent, teen, "{\"dailyLimit\": 1000, \"frozen\": true}");
        transfer(teen, friend.phone(), "10", "FOOD")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("WALLET_FROZEN"));

        // Frozen wallet me paisa AA sakta hai
        topUp(friend, "100");
        transfer(friend, teen.phone(), "20", "FRIENDS").andExpect(status().isCreated());
        assertThat(balance(teen)).isEqualByComparingTo("920");
    }

    @Test
    void parentSeesTeenSummaryWithTodaysSpend() throws Exception {
        Account parent = registerParent();
        Account teen = registerTeen(parent);
        Account shop = registerParent();
        topUp(teen, "800");
        transfer(teen, shop.phone(), "120", "FOOD").andExpect(status().isCreated());

        mvc.perform(get("/api/parent/teens").header("Authorization", bearer(parent)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].teenId").value(teen.id()))
                .andExpect(jsonPath("$[0].balance").value(680.0))
                .andExpect(jsonPath("$[0].spentToday").value(120.0))
                .andExpect(jsonPath("$[0].controls.dailyLimit").value(2000.0));

        mvc.perform(get("/api/parent/teens/" + teen.id() + "/statement").header("Authorization", bearer(parent)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].direction").value("DEBIT"))
                .andExpect(jsonPath("$.items[0].category").value("FOOD"));
    }

    @Test
    void parentsOwnTransfersAreNotLimited() throws Exception {
        Account parent = registerParent();
        Account other = registerParent();
        topUp(parent, "5000");
        transfer(parent, other.phone(), "4000", "SHOPPING").andExpect(status().isCreated());
    }
}
