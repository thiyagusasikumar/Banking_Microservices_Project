
package com.example.customerservice.controller;

import com.example.customerservice.constants.CustomerStatus;
import com.example.customerservice.dto.CustomerRequest;
import com.example.customerservice.dto.CustomerProfileUpdateRequest;
import com.example.customerservice.dto.CustomerResponse;
import com.example.customerservice.service.CustomerService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    // 1. Register new customer
    @PostMapping
    public ResponseEntity<CustomerResponse> createCustomer(
            @Valid @RequestBody CustomerRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Customer-Id", required = false) UUID customerId) {

        CustomerResponse response =
                customerService.createCustomer(
                        request,
                        idempotencyKey,
                        customerId == null ? UUID.randomUUID() : customerId);

        return new ResponseEntity<>(
                response,
                HttpStatus.CREATED
        );
    }

    // 2. Get all customers
    @GetMapping
    public ResponseEntity<List<CustomerResponse>> getAllCustomers() {

        List<CustomerResponse> customers =
                customerService.getAllCustomers();

        return ResponseEntity.ok(customers);
    }

    // 3. Get customer by ID
    @GetMapping("/{id}")
    public ResponseEntity<CustomerResponse> getCustomerById(
            @PathVariable UUID id) {

        CustomerResponse response =
                customerService.getCustomerById(id);

        return ResponseEntity.ok(response);
    }

    // 4. Update customer
    @PutMapping("/{id}")
    public ResponseEntity<CustomerResponse> updateCustomer(
            @PathVariable UUID id,
            @Valid @RequestBody CustomerRequest request) {

        CustomerResponse response =
                customerService.updateCustomer(id, request);

        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/profile")
    public ResponseEntity<CustomerResponse> updateCustomerProfile(
            @PathVariable UUID id,
            @Valid @RequestBody CustomerProfileUpdateRequest request) {
        return ResponseEntity.ok(customerService.updateCustomerProfile(id, request));
    }

    // 5. Update customer status
    @PatchMapping("/{id}/status")
    public ResponseEntity<CustomerResponse> updateCustomerStatus(
            @PathVariable UUID id,
            @RequestParam CustomerStatus status) {

        CustomerResponse response =
                customerService.updateCustomerStatus(id, status);

        return ResponseEntity.ok(response);
    }

    // 6. Delete customer
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCustomer(
            @PathVariable UUID id) {

        customerService.deleteCustomer(id);

        return ResponseEntity.noContent().build();
    }
}
