package com.example.beneficiaryservice.client;


import com.example.beneficiaryservice.dto.AccountResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "account-service", path = "/api/v1/accounts")
public interface AccountServiceClient {

    @GetMapping("/operations/by-number/{accountNumber}")
    AccountResponse getAccountByAccountNumber(
            @PathVariable("accountNumber") String accountNumber,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization);
}
