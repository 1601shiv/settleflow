package com.settleflow.config;

import com.settleflow.dto.CreateExpenseRequest;
import com.settleflow.entity.ExpenseGroup;
import com.settleflow.entity.User;
import com.settleflow.repository.ExpenseGroupRepository;
import com.settleflow.repository.UserRepository;
import com.settleflow.service.ExpenseService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ExpenseGroupRepository groupRepository;
    private final ExpenseService expenseService;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
            UserRepository userRepository,
            ExpenseGroupRepository groupRepository,
            ExpenseService expenseService,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.groupRepository = groupRepository;
        this.expenseService = expenseService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) return;

        String passwordHash = passwordEncoder.encode("password123");
        User aarav = userRepository.save(new User("Aarav", "aarav@settleflow.dev", passwordHash, "aarav@okicici"));
        User diya = userRepository.save(new User("Diya", "diya@settleflow.dev", passwordHash, "diya@okhdfcbank"));
        User kabir = userRepository.save(new User("Kabir", "kabir@settleflow.dev", passwordHash, "kabir@okaxis"));
        User meera = userRepository.save(new User("Meera", "meera@settleflow.dev", passwordHash, "meera@ybl"));

        ExpenseGroup trip = new ExpenseGroup("Goa Trip", aarav);
        trip.getMembers().addAll(List.of(aarav, diya, kabir, meera));
        trip = groupRepository.save(trip);

        addSampleExpense(trip.getId(), aarav, "Hotel Stay", "8000.00");
        addSampleExpense(trip.getId(), diya, "Scooter Rental", "2000.00");
        addSampleExpense(trip.getId(), kabir, "Beach Dinner", "3200.00");
        addSampleExpense(trip.getId(), meera, "Cab & Fuel", "1600.00");
    }

    private void addSampleExpense(Long groupId, User paidBy, String desc, String amount) {
        CreateExpenseRequest req = new CreateExpenseRequest();
        req.setDescription(desc);
        req.setTotalAmount(new BigDecimal(amount));
        req.setPaidByUserId(paidBy.getId());
        req.setSplitType("EQUAL");
        expenseService.addExpense(groupId, req, paidBy.getEmail());
    }
}
