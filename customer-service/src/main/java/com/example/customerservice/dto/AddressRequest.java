package com.example.customerservice.dto;

import jakarta.validation.constraints.Size;

public record AddressRequest(
        @Size(max = 30) String houseNumber,
        @Size(max = 150) String street,
        @Size(max = 200) String addressLine2,
        @Size(max = 100) String city,
        @Size(max = 100) String state,
        @Size(max = 100) String country,
        @Size(max = 20) String zipCode
) {
}
