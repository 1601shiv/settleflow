package com.settleflow.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public class SplitItemRequest {

    @NotNull(message = "User ID is required")
    private Long userId;

    @NotNull(message = "Owed amount is required")
    @DecimalMin(value = "0.00", message = "Owed amount cannot be negative")
    private BigDecimal owedAmount;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public BigDecimal getOwedAmount() {
        return owedAmount;
    }

    public void setOwedAmount(BigDecimal owedAmount) {
        this.owedAmount = owedAmount;
    }
}
