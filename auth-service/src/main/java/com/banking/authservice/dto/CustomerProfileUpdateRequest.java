package com.banking.authservice.dto;

public record CustomerProfileUpdateRequest(
        String firstName,
        String lastName,
        String email,
        String phoneNumber
) {
}
