package com.example.customerservice.dto;

import com.example.customerservice.constants.CustomerStatus;
import com.example.customerservice.constants.Gender;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record CustomerResponse(
        UUID id,
        String firstName,
        String lastName,
        LocalDate dateOfBirth,
        Gender gender,
        String email,
        String phoneNumber,
        String alternatePhoneNumber,
        AddressRequest address,
        CustomerStatus customerStatus,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
