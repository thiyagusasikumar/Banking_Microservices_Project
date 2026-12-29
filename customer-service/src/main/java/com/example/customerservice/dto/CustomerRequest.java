package com.example.customerservice.dto;


import com.example.customerservice.constants.Gender;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CustomerRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @Pattern(regexp = "^\\+?[0-9]{10,15}$") String phoneNumber,
        @Pattern(regexp = "^\\+?[0-9]{10,15}$") String alternatePhoneNumber,
        @Past LocalDate dateOfBirth,
        Gender gender,
        @Valid AddressRequest address
) {
}
