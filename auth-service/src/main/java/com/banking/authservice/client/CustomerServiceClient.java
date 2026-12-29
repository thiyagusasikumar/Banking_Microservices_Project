package com.banking.authservice.client;


import com.banking.authservice.dto.CustomerRequest;
import com.banking.authservice.dto.CustomerResponse;
import com.banking.authservice.dto.CustomerProfileUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;

@FeignClient(name = "customer-service", path = "/api/customers")
public interface CustomerServiceClient {
    @PostMapping
    ResponseEntity<CustomerResponse> createCustomer(
            @Valid @RequestBody CustomerRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("X-Customer-Id") String customerId);

    @GetMapping("/{id}")
    ResponseEntity<CustomerResponse> getCustomer(@PathVariable("id") String customerId);

    @PatchMapping("/{id}/profile")
    ResponseEntity<CustomerResponse> updateCustomerProfile(
            @PathVariable("id") String customerId,
            @RequestBody CustomerProfileUpdateRequest request);
}
