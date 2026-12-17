package com.settleflow.service;

import com.settleflow.dto.SettleRequest;
import com.settleflow.dto.SimplifiedTransaction;
import com.settleflow.dto.SimplifyResponse;
import com.settleflow.dto.SimplifyResponse.MemberBalanceItem;
import com.settleflow.dto.SimplifyResponse.RawDebtItem;
import com.settleflow.dto.UserDto;
import com.settleflow.entity.Expense;
import com.settleflow.entity.ExpenseGroup;
import com.settleflow.entity.ExpenseSplit;
import com.settleflow.entity.User;
import com.settleflow.exception.BadRequestException;
import com.settleflow.repository.ExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

@Service
public class DebtSimplificationService {

    private final GroupService groupService;
    private final ExpenseRepository expenseRepository;
    private final AuthService authService;

    public DebtSimplificationService(
            GroupService groupService,
            ExpenseRepository expenseRepository,
            AuthService authService
    ) {
        this.groupService = groupService;
        this.expenseRepository = expenseRepository;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public SimplifyResponse simplifyGroupDebts(Long groupId, String currentUserEmail) {
        User currentUser = authService.getUserByEmail(currentUserEmail);
        ExpenseGroup group = groupService.getGroupAndVerifyMember(groupId, currentUser.getId());
        List<Expense> expenses = expenseRepository.findByGroupIdOrderByCreatedAtDesc(groupId);
        return buildSimplifyResponse(group, expenses);
    }

    @Transactional
    public SimplifyResponse settleDebt(Long groupId, SettleRequest request, String currentUserEmail) {
        User currentUser = authService.getUserByEmail(currentUserEmail);
        ExpenseGroup group = groupService.getGroupAndVerifyMember(groupId, currentUser.getId());

        if (request.getFromUserId().equals(request.getToUserId())) {
            throw new BadRequestException("Payer and receiver cannot be the same user");
        }

        User fromUser = groupService.findMemberInGroup(group, request.getFromUserId());
        User toUser = groupService.findMemberInGroup(group, request.getToUserId());
        BigDecimal settleAmount = request.getAmount().setScale(2, RoundingMode.HALF_UP);

        // Verify settlement amount does not exceed what fromUser owes / toUser is owed
        List<Expense> existingExpenses = expenseRepository.findByGroupIdOrderByCreatedAtDesc(groupId);
        Map<Long, BigDecimal> balances = calculateNetBalances(group, existingExpenses);

        BigDecimal debtorBalance = balances.getOrDefault(fromUser.getId(), BigDecimal.ZERO);
        BigDecimal creditorBalance = balances.getOrDefault(toUser.getId(), BigDecimal.ZERO);

        if (debtorBalance.compareTo(BigDecimal.ZERO) >= 0) {
            throw new BadRequestException(fromUser.getName() + " does not owe any money in this group");
        }
        if (creditorBalance.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException(toUser.getName() + " is not owed any money in this group");
        }

        BigDecimal maxSettleable = debtorBalance.abs().min(creditorBalance);
        if (settleAmount.compareTo(maxSettleable) > 0) {
            throw new BadRequestException("Settlement amount exceeds remaining debt of " + maxSettleable);
        }

        String note = (request.getNote() != null && !request.getNote().isBlank())
                ? request.getNote().trim()
                : "Settlement: " + fromUser.getName() + " -> " + toUser.getName();

        // Store settlement as an Expense paid by the debtor with 1 split assigned to the creditor
        Expense settlement = new Expense(group, fromUser, note, settleAmount, true);
        settlement.getSplits().add(new ExpenseSplit(settlement, toUser, settleAmount));
        expenseRepository.save(settlement);

        List<Expense> updatedExpenses = expenseRepository.findByGroupIdOrderByCreatedAtDesc(groupId);
        return buildSimplifyResponse(group, updatedExpenses);
    }

    private SimplifyResponse buildSimplifyResponse(ExpenseGroup group, List<Expense> expenses) {
        Map<Long, User> userMap = new HashMap<>();
        for (User member : group.getMembers()) {
            userMap.put(member.getId(), member);
        }

        Map<Long, BigDecimal> netBalances = calculateNetBalances(group, expenses);
        List<RawDebtItem> rawTransactions = collectRawDebts(expenses);
        List<SimplifiedTransaction> simplified = runGreedyAlgorithm(group.getName(), userMap, netBalances);

        List<MemberBalanceItem> memberBalances = group.getMembers().stream()
                .sorted(Comparator.comparing(User::getName))
                .map(m -> new MemberBalanceItem(
                        UserDto.fromEntity(m),
                        netBalances.getOrDefault(m.getId(), BigDecimal.ZERO)
                ))
                .toList();

        SimplifyResponse response = new SimplifyResponse();
        response.setGroupId(group.getId());
        response.setGroupName(group.getName());
        response.setRawTransactionCount(rawTransactions.size());
        response.setSimplifiedTransactionCount(simplified.size());
        response.setRawTransactions(rawTransactions);
        response.setSimplifiedTransactions(simplified);
        response.setMemberBalances(memberBalances);
        return response;
    }

    private Map<Long, BigDecimal> calculateNetBalances(ExpenseGroup group, List<Expense> expenses) {
        Map<Long, BigDecimal> balances = new HashMap<>();
        for (User member : group.getMembers()) {
            balances.put(member.getId(), BigDecimal.ZERO);
        }

        for (Expense expense : expenses) {
            Long payerId = expense.getPaidBy().getId();
            balances.put(payerId, balances.getOrDefault(payerId, BigDecimal.ZERO).add(expense.getTotalAmount()));

            for (ExpenseSplit split : expense.getSplits()) {
                Long owerId = split.getUser().getId();
                balances.put(owerId, balances.getOrDefault(owerId, BigDecimal.ZERO).subtract(split.getOwedAmount()));
            }
        }
        return balances;
    }

    private List<RawDebtItem> collectRawDebts(List<Expense> expenses) {
        List<RawDebtItem> rawDebts = new ArrayList<>();
        for (Expense expense : expenses) {
            if (expense.isSettlement()) continue;

            for (ExpenseSplit split : expense.getSplits()) {
                boolean isSelfSplit = split.getUser().getId().equals(expense.getPaidBy().getId());
                if (!isSelfSplit && split.getOwedAmount().compareTo(BigDecimal.ZERO) > 0) {
                    rawDebts.add(new RawDebtItem(
                            expense.getId(),
                            expense.getDescription(),
                            UserDto.fromEntity(split.getUser()),
                            UserDto.fromEntity(expense.getPaidBy()),
                            split.getOwedAmount()
                    ));
                }
            }
        }
        return rawDebts;
    }

    /**
     * Greedy Two-Heap Debt Simplification:
     * 1. Separate members into Creditors (balance > 0) and Debtors (balance < 0).
     * 2. Always match the biggest creditor with the biggest debtor.
     * 3. Emit one transfer for min(credit, debt) and push any leftover back into the heap.
     */
    public List<SimplifiedTransaction> runGreedyAlgorithm(
            String groupName,
            Map<Long, User> userMap,
            Map<Long, BigDecimal> netBalances
    ) {
        Comparator<UserBalance> largestFirst = (a, b) -> b.amount.compareTo(a.amount);

        PriorityQueue<UserBalance> creditors = new PriorityQueue<>(largestFirst);
        PriorityQueue<UserBalance> debtors = new PriorityQueue<>(largestFirst);

        for (Map.Entry<Long, BigDecimal> entry : netBalances.entrySet()) {
            BigDecimal balance = entry.getValue();
            if (balance.compareTo(BigDecimal.ZERO) > 0) {
                creditors.add(new UserBalance(entry.getKey(), balance));
            } else if (balance.compareTo(BigDecimal.ZERO) < 0) {
                debtors.add(new UserBalance(entry.getKey(), balance.abs()));
            }
        }

        List<SimplifiedTransaction> transactions = new ArrayList<>();

        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            UserBalance creditor = creditors.poll();
            UserBalance debtor = debtors.poll();

            BigDecimal transferAmount = creditor.amount.min(debtor.amount);
            User fromUser = userMap.get(debtor.userId);
            User toUser = userMap.get(creditor.userId);

            String upiLink = buildUpiLink(toUser, transferAmount, groupName);

            transactions.add(new SimplifiedTransaction(
                    UserDto.fromEntity(fromUser),
                    UserDto.fromEntity(toUser),
                    transferAmount,
                    upiLink
            ));

            BigDecimal remainingCredit = creditor.amount.subtract(transferAmount);
            if (remainingCredit.compareTo(BigDecimal.ZERO) > 0) {
                creditors.add(new UserBalance(creditor.userId, remainingCredit));
            }

            BigDecimal remainingDebt = debtor.amount.subtract(transferAmount);
            if (remainingDebt.compareTo(BigDecimal.ZERO) > 0) {
                debtors.add(new UserBalance(debtor.userId, remainingDebt));
            }
        }

        return transactions;
    }

    private String buildUpiLink(User receiver, BigDecimal amount, String groupName) {
        if (receiver.getUpiId() == null || receiver.getUpiId().isBlank()) {
            return null;
        }
        String pa = URLEncoder.encode(receiver.getUpiId().trim(), StandardCharsets.UTF_8);
        String pn = URLEncoder.encode(receiver.getName(), StandardCharsets.UTF_8).replace("+", "%20");
        String tn = URLEncoder.encode("SettleFlow - " + groupName, StandardCharsets.UTF_8).replace("+", "%20");
        String am = amount.setScale(2, RoundingMode.HALF_UP).toPlainString();

        return "upi://pay?pa=" + pa + "&pn=" + pn + "&am=" + am + "&cu=INR&tn=" + tn;
    }

    private static class UserBalance {
        final Long userId;
        final BigDecimal amount;

        UserBalance(Long userId, BigDecimal amount) {
            this.userId = userId;
            this.amount = amount;
        }
    }
}
