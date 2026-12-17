package com.settleflow.controller;

import com.settleflow.dto.*;
import com.settleflow.service.DebtSimplificationService;
import com.settleflow.service.ExpenseService;
import com.settleflow.service.GroupService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/groups")
public class GroupController {

    private final GroupService groupService;
    private final ExpenseService expenseService;
    private final DebtSimplificationService debtSimplificationService;

    public GroupController(
            GroupService groupService,
            ExpenseService expenseService,
            DebtSimplificationService debtSimplificationService
    ) {
        this.groupService = groupService;
        this.expenseService = expenseService;
        this.debtSimplificationService = debtSimplificationService;
    }

    @PostMapping
    public ResponseEntity<GroupResponse> createGroup(
            @Valid @RequestBody CreateGroupRequest request,
            Authentication authentication
    ) {
        GroupResponse created = groupService.createGroup(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<GroupResponse>> getGroups(Authentication authentication) {
        return ResponseEntity.ok(groupService.getUserGroups(authentication.getName()));
    }

    @GetMapping("/{groupId}")
    public ResponseEntity<GroupResponse> getGroupDetails(
            @PathVariable Long groupId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(groupService.getGroupDetails(groupId, authentication.getName()));
    }

    @DeleteMapping("/{groupId}")
    public ResponseEntity<Void> deleteGroup(
            @PathVariable Long groupId,
            Authentication authentication
    ) {
        groupService.deleteGroup(groupId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{groupId}/members")
    public ResponseEntity<GroupResponse> addMember(
            @PathVariable Long groupId,
            @Valid @RequestBody AddMemberRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(groupService.addMember(groupId, request.getEmail(), authentication.getName()));
    }

    @PostMapping("/{groupId}/expenses")
    public ResponseEntity<ExpenseResponse> addExpense(
            @PathVariable Long groupId,
            @Valid @RequestBody CreateExpenseRequest request,
            Authentication authentication
    ) {
        ExpenseResponse saved = expenseService.addExpense(groupId, request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PutMapping("/{groupId}/expenses/{expenseId}")
    public ResponseEntity<ExpenseResponse> updateExpense(
            @PathVariable Long groupId,
            @PathVariable Long expenseId,
            @Valid @RequestBody CreateExpenseRequest request,
            Authentication authentication
    ) {
        ExpenseResponse updated = expenseService.updateExpense(groupId, expenseId, request, authentication.getName());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{groupId}/expenses/{expenseId}")
    public ResponseEntity<Void> deleteExpense(
            @PathVariable Long groupId,
            @PathVariable Long expenseId,
            Authentication authentication
    ) {
        expenseService.deleteExpense(groupId, expenseId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{groupId}/expenses/{expenseId}/members/{userId}")
    public ResponseEntity<ExpenseResponse> removeMemberFromExpense(
            @PathVariable Long groupId,
            @PathVariable Long expenseId,
            @PathVariable Long userId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                expenseService.removeMemberFromExpense(groupId, expenseId, userId, authentication.getName())
        );
    }

    @GetMapping("/{groupId}/simplify")
    public ResponseEntity<SimplifyResponse> simplifyDebts(
            @PathVariable Long groupId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(debtSimplificationService.simplifyGroupDebts(groupId, authentication.getName()));
    }

    @PostMapping("/{groupId}/settle")
    public ResponseEntity<SimplifyResponse> settleDebt(
            @PathVariable Long groupId,
            @Valid @RequestBody SettleRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(debtSimplificationService.settleDebt(groupId, request, authentication.getName()));
    }
}
