package com.example.beneficiaryservice.controller;


import com.example.beneficiaryservice.dto.*;
import com.example.beneficiaryservice.service.BeneficiaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;

@RestController
@RequestMapping("/beneficiary")
@RequiredArgsConstructor
public class BeneficiaryController {
    private final BeneficiaryService beneficiaryService;

    @PostMapping("/add")
    public ResponseEntity<BeneficiaryResponse> add(
            @RequestBody BeneficiaryRequest beneficiaryRequest,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(beneficiaryService.createBeneficiary(beneficiaryRequest, getCustomerId(jwt)));
    }

    @GetMapping("/get/{Id}")
    public ResponseEntity<BeneficiaryResponse> getById(
            @PathVariable Long Id,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(beneficiaryService.getBeneficiaryById(Id, getCustomerId(jwt)));
    }

    @PatchMapping("/update/{Id}")
    public ResponseEntity<BeneficiaryResponse> update(
            @PathVariable Long Id,
            @RequestBody UpdateRequest updateRequest,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(beneficiaryService.updateBeneficiaryById(Id, updateRequest, getCustomerId(jwt)));
    }

    @PatchMapping("/update-status/{Id}")
    public ResponseEntity<BeneficiaryResponse> updateStatus(
            @PathVariable Long Id,
            @RequestBody UpdateStatusRequest updateStatusRequest,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(
                beneficiaryService.updateStatusById(Id, updateStatusRequest, getCustomerId(jwt)));
    }

    @DeleteMapping("/delete/{Id}")
    public ResponseEntity<Void> delete(@PathVariable Long Id, @AuthenticationPrincipal Jwt jwt) {
        beneficiaryService.deleteBeneficiaryById(Id, getCustomerId(jwt));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/get-accountdetails/{accountNumber}")
    public ResponseEntity<AccountResponse> getTransactionByAccountNumber(
            @PathVariable String accountNumber,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(beneficiaryService.getAccountByAccountNumber(accountNumber, jwt));
    }

    private UUID getCustomerId(Jwt jwt) {
        if (jwt == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        String claim = jwt.getClaimAsString("customer_id");
        try {
            return UUID.fromString(claim);
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Access token is missing a valid customer_id claim", ex);
        }
    }
}
