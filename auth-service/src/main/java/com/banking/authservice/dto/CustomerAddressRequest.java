package com.banking.authservice.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CustomerAddressRequest {
    @Size(max = 30)
    private String houseNumber;

    @Size(max = 150)
    private String street;

    @Size(max = 200)
    private String addressLine2;

    @Size(max = 100)
    private String city;

    @Size(max = 100)
    private String state;

    @Size(max = 100)
    private String country;

    @Size(max = 20)
    private String zipCode;

    public void setPostalCode(String postalCode) {
        this.zipCode = postalCode;
    }

    public void setZipcode(String zipcode) {
        this.zipCode = zipcode;
    }
}
