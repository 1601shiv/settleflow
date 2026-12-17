package com.settleflow.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class ExpenseResponse {
    private Long id;
    private Long groupId;
    private UserDto paidBy;
    private String description;
    private BigDecimal totalAmount;
    private boolean settlement;
    private LocalDateTime createdAt;
    private List<SplitResponse> splits;

    public static class SplitResponse {
        private Long id;
        private UserDto user;
        private BigDecimal owedAmount;

        public SplitResponse() {
        }

        public SplitResponse(Long id, UserDto user, BigDecimal owedAmount) {
            this.id = id;
            this.user = user;
            this.owedAmount = owedAmount;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public UserDto getUser() {
            return user;
        }

        public void setUser(UserDto user) {
            this.user = user;
        }

        public BigDecimal getOwedAmount() {
            return owedAmount;
        }

        public void setOwedAmount(BigDecimal owedAmount) {
            this.owedAmount = owedAmount;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getGroupId() {
        return groupId;
    }

    public void setGroupId(Long groupId) {
        this.groupId = groupId;
    }

    public UserDto getPaidBy() {
        return paidBy;
    }

    public void setPaidBy(UserDto paidBy) {
        this.paidBy = paidBy;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public boolean isSettlement() {
        return settlement;
    }

    public void setSettlement(boolean settlement) {
        this.settlement = settlement;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<SplitResponse> getSplits() {
        return splits;
    }

    public void setSplits(List<SplitResponse> splits) {
        this.splits = splits;
    }
}
