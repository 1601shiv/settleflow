package com.settleflow.dto;

import com.settleflow.entity.User;

public class UserDto {
    private Long id;
    private String name;
    private String email;
    private String upiId;

    public UserDto() {
    }

    public UserDto(Long id, String name, String email, String upiId) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.upiId = upiId;
    }

    public static UserDto fromEntity(User user) {
        return new UserDto(user.getId(), user.getName(), user.getEmail(), user.getUpiId());
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getUpiId() {
        return upiId;
    }

    public void setUpiId(String upiId) {
        this.upiId = upiId;
    }
}
