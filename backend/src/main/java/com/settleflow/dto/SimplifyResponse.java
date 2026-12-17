package com.settleflow.dto;

import java.math.BigDecimal;
import java.util.List;

public class SimplifyResponse {
    private Long groupId;
    private String groupName;
    private int rawTransactionCount;
    private int simplifiedTransactionCount;
    private List<RawDebtItem> rawTransactions;
    private List<SimplifiedTransaction> simplifiedTransactions;
    private List<MemberBalanceItem> memberBalances;

    public static class RawDebtItem {
        private Long expenseId;
        private String description;
        private UserDto fromUser;
        private UserDto toUser;
        private BigDecimal amount;

        public RawDebtItem() {
        }

        public RawDebtItem(Long expenseId, String description, UserDto fromUser, UserDto toUser, BigDecimal amount) {
            this.expenseId = expenseId;
            this.description = description;
            this.fromUser = fromUser;
            this.toUser = toUser;
            this.amount = amount;
        }

        public Long getExpenseId() {
            return expenseId;
        }

        public void setExpenseId(Long expenseId) {
            this.expenseId = expenseId;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public UserDto getFromUser() {
            return fromUser;
        }

        public void setFromUser(UserDto fromUser) {
            this.fromUser = fromUser;
        }

        public UserDto getToUser() {
            return toUser;
        }

        public void setToUser(UserDto toUser) {
            this.toUser = toUser;
        }

        public BigDecimal getAmount() {
            return amount;
        }

        public void setAmount(BigDecimal amount) {
            this.amount = amount;
        }
    }

    public static class MemberBalanceItem {
        private UserDto user;
        private BigDecimal netBalance;

        public MemberBalanceItem() {
        }

        public MemberBalanceItem(UserDto user, BigDecimal netBalance) {
            this.user = user;
            this.netBalance = netBalance;
        }

        public UserDto getUser() {
            return user;
        }

        public void setUser(UserDto user) {
            this.user = user;
        }

        public BigDecimal getNetBalance() {
            return netBalance;
        }

        public void setNetBalance(BigDecimal netBalance) {
            this.netBalance = netBalance;
        }
    }

    public Long getGroupId() {
        return groupId;
    }

    public void setGroupId(Long groupId) {
        this.groupId = groupId;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public int getRawTransactionCount() {
        return rawTransactionCount;
    }

    public void setRawTransactionCount(int rawTransactionCount) {
        this.rawTransactionCount = rawTransactionCount;
    }

    public int getSimplifiedTransactionCount() {
        return simplifiedTransactionCount;
    }

    public void setSimplifiedTransactionCount(int simplifiedTransactionCount) {
        this.simplifiedTransactionCount = simplifiedTransactionCount;
    }

    public List<RawDebtItem> getRawTransactions() {
        return rawTransactions;
    }

    public void setRawTransactions(List<RawDebtItem> rawTransactions) {
        this.rawTransactions = rawTransactions;
    }

    public List<SimplifiedTransaction> getSimplifiedTransactions() {
        return simplifiedTransactions;
    }

    public void setSimplifiedTransactions(List<SimplifiedTransaction> simplifiedTransactions) {
        this.simplifiedTransactions = simplifiedTransactions;
    }

    public List<MemberBalanceItem> getMemberBalances() {
        return memberBalances;
    }

    public void setMemberBalances(List<MemberBalanceItem> memberBalances) {
        this.memberBalances = memberBalances;
    }
}
