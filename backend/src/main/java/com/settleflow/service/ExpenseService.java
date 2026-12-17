package com.settleflow.service;

import com.settleflow.dto.CreateExpenseRequest;
import com.settleflow.dto.ExpenseResponse;
import com.settleflow.dto.SplitItemRequest;
import com.settleflow.entity.Expense;
import com.settleflow.entity.ExpenseGroup;
import com.settleflow.entity.ExpenseSplit;
import com.settleflow.entity.User;
import com.settleflow.exception.BadRequestException;
import com.settleflow.exception.ResourceNotFoundException;
import com.settleflow.repository.ExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final GroupService groupService;
    private final AuthService authService;

    public ExpenseService(
            ExpenseRepository expenseRepository,
            GroupService groupService,
            AuthService authService
    ) {
        this.expenseRepository = expenseRepository;
        this.groupService = groupService;
        this.authService = authService;
    }

    @Transactional
    public ExpenseResponse addExpense(Long groupId, CreateExpenseRequest request, String currentUserEmail) {
        User currentUser = authService.getUserByEmail(currentUserEmail);
        ExpenseGroup group = groupService.getGroupAndVerifyMember(groupId, currentUser.getId());

        Long payerId = request.getPaidByUserId() != null ? request.getPaidByUserId() : currentUser.getId();
        User paidBy = groupService.findMemberInGroup(group, payerId);

        BigDecimal totalAmount = request.getTotalAmount().setScale(2, RoundingMode.HALF_UP);
        Expense expense = new Expense(group, paidBy, request.getDescription().trim(), totalAmount, false);

        applySplits(expense, group, request, totalAmount);

        Expense saved = expenseRepository.save(expense);
        return groupService.mapToExpenseResponse(saved);
    }

    @Transactional
    public ExpenseResponse updateExpense(
            Long groupId,
            Long expenseId,
            CreateExpenseRequest request,
            String currentUserEmail
    ) {
        User currentUser = authService.getUserByEmail(currentUserEmail);
        ExpenseGroup group = groupService.getGroupAndVerifyMember(groupId, currentUser.getId());

        Expense expense = findExpenseInGroup(groupId, expenseId);
        if (expense.isSettlement()) {
            throw new BadRequestException("Settlement entries cannot be edited; delete and re-settle if needed");
        }

        Long payerId = request.getPaidByUserId() != null ? request.getPaidByUserId() : expense.getPaidBy().getId();
        User paidBy = groupService.findMemberInGroup(group, payerId);
        BigDecimal totalAmount = request.getTotalAmount().setScale(2, RoundingMode.HALF_UP);

        expense.setDescription(request.getDescription().trim());
        expense.setTotalAmount(totalAmount);
        expense.setPaidBy(paidBy);
        expense.getSplits().clear();
        expenseRepository.flush();

        applySplits(expense, group, request, totalAmount);

        Expense saved = expenseRepository.save(expense);
        return groupService.mapToExpenseResponse(saved);
    }

    @Transactional
    public void deleteExpense(Long groupId, Long expenseId, String currentUserEmail) {
        User currentUser = authService.getUserByEmail(currentUserEmail);
        groupService.getGroupAndVerifyMember(groupId, currentUser.getId());

        Expense expense = findExpenseInGroup(groupId, expenseId);
        expenseRepository.delete(expense);
    }

    @Transactional
    public ExpenseResponse removeMemberFromExpense(
            Long groupId,
            Long expenseId,
            Long userId,
            String currentUserEmail
    ) {
        User currentUser = authService.getUserByEmail(currentUserEmail);
        groupService.getGroupAndVerifyMember(groupId, currentUser.getId());

        Expense expense = findExpenseInGroup(groupId, expenseId);
        if (expense.isSettlement()) {
            throw new BadRequestException("Cannot remove a member from a settlement entry");
        }

        boolean memberInExpense = expense.getSplits().stream()
                .anyMatch(s -> s.getUser().getId().equals(userId));
        if (!memberInExpense) {
            throw new BadRequestException("User is not included in this expense");
        }

        List<ExpenseSplit> remaining = expense.getSplits().stream()
                .filter(s -> !s.getUser().getId().equals(userId))
                .sorted(Comparator.comparing(s -> s.getUser().getId()))
                .toList();

        if (remaining.isEmpty()) {
            throw new BadRequestException("Cannot remove the last participant; delete the expense instead");
        }

        long totalPaise = expense.getTotalAmount().multiply(BigDecimal.valueOf(100)).longValue();
        long remainingOldPaise = remaining.stream()
                .mapToLong(s -> s.getOwedAmount().multiply(BigDecimal.valueOf(100)).longValue())
                .sum();

        List<User> remainingUsers = remaining.stream().map(ExpenseSplit::getUser).toList();
        long[] newShares = new long[remaining.size()];
        long assigned = 0;

        for (int i = 0; i < remaining.size(); i++) {
            long oldShare = remaining.get(i).getOwedAmount().multiply(BigDecimal.valueOf(100)).longValue();
            newShares[i] = remainingOldPaise > 0
                    ? (totalPaise * oldShare) / remainingOldPaise
                    : totalPaise / remaining.size();
            assigned += newShares[i];
        }

        long leftover = totalPaise - assigned;
        for (int i = 0; i < remaining.size() && leftover > 0; i++) {
            newShares[i]++;
            leftover--;
        }

        expense.getSplits().clear();
        expenseRepository.flush();

        for (int i = 0; i < remainingUsers.size(); i++) {
            if (newShares[i] > 0) {
                expense.getSplits().add(
                        new ExpenseSplit(expense, remainingUsers.get(i), BigDecimal.valueOf(newShares[i], 2))
                );
            }
        }

        Expense saved = expenseRepository.save(expense);
        return groupService.mapToExpenseResponse(saved);
    }

    private Expense findExpenseInGroup(Long groupId, Long expenseId) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found: " + expenseId));
        if (!expense.getGroup().getId().equals(groupId)) {
            throw new ResourceNotFoundException("Expense " + expenseId + " does not belong to group " + groupId);
        }
        return expense;
    }

    private void applySplits(
            Expense expense,
            ExpenseGroup group,
            CreateExpenseRequest request,
            BigDecimal totalAmount
    ) {
        String splitType = request.getSplitType() != null ? request.getSplitType().toUpperCase() : "EQUAL";
        if ("CUSTOM".equals(splitType)) {
            createCustomSplits(expense, group, request.getCustomSplits(), totalAmount);
        } else {
            createEqualSplits(expense, group, request.getParticipantIds(), totalAmount);
        }
    }

    private void createEqualSplits(
            Expense expense,
            ExpenseGroup group,
            List<Long> participantIds,
            BigDecimal totalAmount
    ) {
        List<User> participants = new ArrayList<>();

        if (participantIds == null || participantIds.isEmpty()) {
            participants.addAll(group.getMembers());
        } else {
            Set<Long> seenIds = new HashSet<>();
            for (Long id : participantIds) {
                if (id != null && seenIds.add(id)) {
                    participants.add(groupService.findMemberInGroup(group, id));
                }
            }
        }

        if (participants.isEmpty()) {
            throw new BadRequestException("Select at least one participant");
        }

        participants.sort(Comparator.comparing(User::getId));

        int count = participants.size();
        BigDecimal baseShare = totalAmount.divide(BigDecimal.valueOf(count), 2, RoundingMode.DOWN);
        BigDecimal remainder = totalAmount.subtract(baseShare.multiply(BigDecimal.valueOf(count)));
        int extraPennies = remainder.multiply(BigDecimal.valueOf(100)).intValue();

        for (int i = 0; i < count; i++) {
            BigDecimal share = baseShare;
            if (i < extraPennies) {
                share = share.add(new BigDecimal("0.01"));
            }
            if (share.compareTo(BigDecimal.ZERO) > 0) {
                expense.getSplits().add(new ExpenseSplit(expense, participants.get(i), share));
            }
        }
    }

    private void createCustomSplits(
            Expense expense,
            ExpenseGroup group,
            List<SplitItemRequest> customSplits,
            BigDecimal totalAmount
    ) {
        if (customSplits == null || customSplits.isEmpty()) {
            throw new BadRequestException("Custom splits cannot be empty");
        }

        BigDecimal sum = BigDecimal.ZERO;
        Set<Long> seenUsers = new HashSet<>();

        for (SplitItemRequest item : customSplits) {
            if (!seenUsers.add(item.getUserId())) {
                throw new BadRequestException("Duplicate user in custom splits: " + item.getUserId());
            }
            User member = groupService.findMemberInGroup(group, item.getUserId());
            BigDecimal owed = item.getOwedAmount().setScale(2, RoundingMode.HALF_UP);
            sum = sum.add(owed);

            if (owed.compareTo(BigDecimal.ZERO) > 0) {
                expense.getSplits().add(new ExpenseSplit(expense, member, owed));
            }
        }

        if (sum.compareTo(totalAmount) != 0) {
            throw new BadRequestException("Split amounts (" + sum + ") must equal total amount (" + totalAmount + ")");
        }
    }
}
