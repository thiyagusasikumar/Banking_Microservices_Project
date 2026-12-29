package com.banking.accountservice.dto;

import com.banking.accountservice.constant.AccountType;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import java.util.UUID;

@Getter
@Setter
public class CreateAccountRequest {

    // Set by AccountController from the validated access token, never from request JSON.
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private UUID customerId;

    @NotNull(message = "Account type is required")
    private AccountType accountType;

    @NotNull(message = "Branch id must not be null")
    private Long branchId;

    @NotBlank(message = "Currency is required")
    @Pattern(regexp = "INR", message = "Only INR currency is supported")
    private String currency;
}