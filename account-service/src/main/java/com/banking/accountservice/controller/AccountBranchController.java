package com.banking.accountservice.controller;


import com.banking.accountservice.dto.BranchCreateRequest;
import com.banking.accountservice.dto.BranchResponse;
import com.banking.accountservice.service.BranchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/v1/branches")
@RequiredArgsConstructor
public class AccountBranchController {
    private final BranchService branchService;

    @PostMapping("/create-branch")
    public ResponseEntity<BranchResponse> createAccountBranch(@Valid @RequestBody BranchCreateRequest branchCreateRequest) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(branchService.createBranch(branchCreateRequest));
    }
}
