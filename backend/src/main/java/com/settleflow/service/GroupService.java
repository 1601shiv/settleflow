package com.settleflow.service;

import com.settleflow.dto.CreateGroupRequest;
import com.settleflow.dto.ExpenseResponse;
import com.settleflow.dto.GroupResponse;
import com.settleflow.dto.UserDto;
import com.settleflow.entity.Expense;
import com.settleflow.entity.ExpenseGroup;
import com.settleflow.entity.ExpenseSplit;
import com.settleflow.entity.User;
import com.settleflow.exception.BadRequestException;
import com.settleflow.exception.ResourceNotFoundException;
import com.settleflow.repository.ExpenseGroupRepository;
import com.settleflow.repository.ExpenseRepository;
import com.settleflow.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class GroupService {

    private final ExpenseGroupRepository groupRepository;
    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final AuthService authService;

    public GroupService(
            ExpenseGroupRepository groupRepository,
            ExpenseRepository expenseRepository,
            UserRepository userRepository,
            AuthService authService
    ) {
        this.groupRepository = groupRepository;
        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
        this.authService = authService;
    }

    @Transactional
    public GroupResponse createGroup(CreateGroupRequest request, String creatorEmail) {
        User creator = authService.getUserByEmail(creatorEmail);
        ExpenseGroup group = new ExpenseGroup(request.getName().trim(), creator);
        group.getMembers().add(creator);

        if (request.getMemberEmails() != null) {
            for (String rawEmail : request.getMemberEmails()) {
                if (rawEmail == null || rawEmail.isBlank()) continue;
                String email = rawEmail.trim().toLowerCase();
                User member = userRepository.findByEmailIgnoreCase(email)
                        .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
                group.getMembers().add(member);
            }
        }

        group = groupRepository.save(group);
        return mapToGroupResponse(group, List.of(), creator.getId(), false);
    }

    @Transactional(readOnly = true)
    public List<GroupResponse> getUserGroups(String userEmail) {
        User currentUser = authService.getUserByEmail(userEmail);
        List<ExpenseGroup> groups = groupRepository.findByMembersIdOrderByCreatedAtDesc(currentUser.getId());

        List<GroupResponse> result = new ArrayList<>();
        for (ExpenseGroup group : groups) {
            List<Expense> expenses = expenseRepository.findByGroupIdOrderByCreatedAtDesc(group.getId());
            result.add(mapToGroupResponse(group, expenses, currentUser.getId(), false));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public GroupResponse getGroupDetails(Long groupId, String userEmail) {
        User currentUser = authService.getUserByEmail(userEmail);
        ExpenseGroup group = getGroupAndVerifyMember(groupId, currentUser.getId());
        List<Expense> expenses = expenseRepository.findByGroupIdOrderByCreatedAtDesc(groupId);
        return mapToGroupResponse(group, expenses, currentUser.getId(), true);
    }

    @Transactional
    public void deleteGroup(Long groupId, String currentUserEmail) {
        User currentUser = authService.getUserByEmail(currentUserEmail);
        ExpenseGroup group = getGroupAndVerifyMember(groupId, currentUser.getId());

        List<Expense> expenses = expenseRepository.findByGroupIdOrderByCreatedAtDesc(groupId);
        if (!expenses.isEmpty()) {
            expenseRepository.deleteAll(expenses);
            expenseRepository.flush();
        }

        group.getMembers().clear();
        groupRepository.saveAndFlush(group);
        groupRepository.delete(group);
    }

    @Transactional
    public GroupResponse addMember(Long groupId, String memberEmail, String currentUserEmail) {
        User currentUser = authService.getUserByEmail(currentUserEmail);
        ExpenseGroup group = getGroupAndVerifyMember(groupId, currentUser.getId());

        String email = memberEmail.trim().toLowerCase();
        User newMember = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("No registered user with email: " + email));

        if (group.getMembers().contains(newMember)) {
            throw new BadRequestException(newMember.getName() + " is already in this group");
        }

        group.getMembers().add(newMember);
        groupRepository.save(group);

        List<Expense> expenses = expenseRepository.findByGroupIdOrderByCreatedAtDesc(groupId);
        return mapToGroupResponse(group, expenses, currentUser.getId(), true);
    }

    public ExpenseGroup getGroupAndVerifyMember(Long groupId, Long userId) {
        ExpenseGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found: " + groupId));

        boolean isMember = group.getMembers().stream().anyMatch(m -> m.getId().equals(userId));
        if (!isMember) {
            throw new AccessDeniedException("You are not a member of this group");
        }
        return group;
    }

    public User findMemberInGroup(ExpenseGroup group, Long userId) {
        return group.getMembers().stream()
                .filter(m -> m.getId().equals(userId))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("User " + userId + " is not a member of this group"));
    }

    private GroupResponse mapToGroupResponse(
            ExpenseGroup group,
            List<Expense> expenses,
            Long currentUserId,
            boolean includeExpenses
    ) {
        GroupResponse dto = new GroupResponse();
        dto.setId(group.getId());
        dto.setName(group.getName());
        dto.setCreatedBy(UserDto.fromEntity(group.getCreatedBy()));
        dto.setCreatedAt(group.getCreatedAt());

        List<UserDto> members = group.getMembers().stream()
                .sorted(Comparator.comparing(User::getName))
                .map(UserDto::fromEntity)
                .toList();
        dto.setMembers(members);

        int count = 0;
        BigDecimal totalSpend = BigDecimal.ZERO;
        BigDecimal netBalance = BigDecimal.ZERO;

        for (Expense exp : expenses) {
            if (!exp.isSettlement()) {
                count++;
                totalSpend = totalSpend.add(exp.getTotalAmount());
            }
            if (exp.getPaidBy().getId().equals(currentUserId)) {
                netBalance = netBalance.add(exp.getTotalAmount());
            }
            for (ExpenseSplit split : exp.getSplits()) {
                if (split.getUser().getId().equals(currentUserId)) {
                    netBalance = netBalance.subtract(split.getOwedAmount());
                }
            }
        }

        dto.setExpenseCount(count);
        dto.setTotalSpend(totalSpend);
        dto.setYourNetBalance(netBalance);

        if (includeExpenses) {
            dto.setExpenses(expenses.stream().map(this::mapToExpenseResponse).toList());
        }
        return dto;
    }

    public ExpenseResponse mapToExpenseResponse(Expense expense) {
        ExpenseResponse dto = new ExpenseResponse();
        dto.setId(expense.getId());
        dto.setGroupId(expense.getGroup().getId());
        dto.setPaidBy(UserDto.fromEntity(expense.getPaidBy()));
        dto.setDescription(expense.getDescription());
        dto.setTotalAmount(expense.getTotalAmount());
        dto.setSettlement(expense.isSettlement());
        dto.setCreatedAt(expense.getCreatedAt());
        dto.setSplits(expense.getSplits().stream()
                .map(s -> new ExpenseResponse.SplitResponse(
                        s.getId(),
                        UserDto.fromEntity(s.getUser()),
                        s.getOwedAmount()
                ))
                .toList());
        return dto;
    }
}
