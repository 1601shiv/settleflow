package com.settleflow.dto;

import java.math.BigDecimal;

public class SimplifiedTransaction {
    private UserDto fromUser;
    private UserDto toUser;
    private BigDecimal amount;
    private String upiLink;

    public SimplifiedTransaction() {
    }

    public SimplifiedTransaction(UserDto fromUser, UserDto toUser, BigDecimal amount, String upiLink) {
        this.fromUser = fromUser;
        this.toUser = toUser;
        this.amount = amount;
        this.upiLink = upiLink;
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

    public String getUpiLink() {
        return upiLink;
    }

    public void setUpiLink(String upiLink) {
        this.upiLink = upiLink;
    }
}
