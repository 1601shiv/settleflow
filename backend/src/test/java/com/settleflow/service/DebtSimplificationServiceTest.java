package com.settleflow.service;

import com.settleflow.dto.SimplifiedTransaction;
import com.settleflow.entity.User;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DebtSimplificationServiceTest {

    private final DebtSimplificationService service = new DebtSimplificationService(null, null, null);

    @Test
    void greedyAlgorithmMinimizesTransactionsAndBuildsUpiLinks() {
        User alice = new User("Alice", "alice@test.com", "hash", "alice@okicici");
        alice.setId(1L);
        User bob = new User("Bob", "bob@test.com", "hash", "bob@okaxis");
        bob.setId(2L);
        User carol = new User("Carol", "carol@test.com", "hash", null);
        carol.setId(3L);

        Map<Long, User> users = Map.of(1L, alice, 2L, bob, 3L, carol);
        Map<Long, BigDecimal> balances = Map.of(
                1L, new BigDecimal("500.00"),
                2L, new BigDecimal("-300.00"),
                3L, new BigDecimal("-200.00")
        );

        List<SimplifiedTransaction> result = service.runGreedyAlgorithm("Goa Trip", users, balances);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getFromUser().getName()).isEqualTo("Bob");
        assertThat(result.get(0).getToUser().getName()).isEqualTo("Alice");
        assertThat(result.get(0).getAmount()).isEqualByComparingTo("300.00");
        assertThat(result.get(0).getUpiLink()).startsWith("upi://pay?pa=alice%40okicici");
    }
}
