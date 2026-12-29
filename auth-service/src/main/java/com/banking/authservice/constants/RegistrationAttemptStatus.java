package com.banking.authservice.constants;

public enum RegistrationAttemptStatus {
    STARTED,
    IDENTITY_CREATED,
    LOCAL_USER_CREATED,
    CUSTOMER_CREATED,
    COMPLETED,
    FAILED,
    COMPENSATED
}