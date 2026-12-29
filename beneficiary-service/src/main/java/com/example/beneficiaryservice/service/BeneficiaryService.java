package com.example.beneficiaryservice.service;


import com.example.beneficiaryservice.client.AccountServiceClient;
import com.example.beneficiaryservice.constants.BeneficiaryStatus;
import com.example.beneficiaryservice.dto.*;
import com.example.beneficiaryservice.entity.Beneficiary;
import com.example.beneficiaryservice.mapper.BeneficiaryMapper;
import com.example.beneficiaryservice.repository.BeneficiaryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BeneficiaryService {
    private final BeneficiaryRepository beneficiaryRepository;
    private final BeneficiaryMapper beneficiaryMapper;
    private final AccountServiceClient accountServiceClient;

    public BeneficiaryResponse createBeneficiary(BeneficiaryRequest beneficiaryRequest, UUID customerId) {
        Beneficiary beneficiary = new Beneficiary();
        beneficiary.setBeneficiaryName(beneficiaryRequest.beneficiaryName());
        beneficiary.setBankName(beneficiaryRequest.bankName());
        beneficiary.setAccountNumber(beneficiaryRequest.accountNumber());
        beneficiary.setIfscCode(beneficiaryRequest.ifscCode());
        beneficiary.setNickName(beneficiaryRequest.nickName());
        beneficiary.setCustomerId(customerId);
        beneficiary.setStatus(BeneficiaryStatus.ACTIVE);

        return beneficiaryMapper.toBeneficiaryResponse(beneficiaryRepository.save(beneficiary));
    }

    public BeneficiaryResponse getBeneficiaryById(Long id, UUID customerId) {
        return beneficiaryMapper.toBeneficiaryResponse(findBeneficiary(id, customerId));
    }

    public BeneficiaryResponse updateBeneficiaryById(
            Long id, UpdateRequest updateRequest, UUID customerId) {
        Beneficiary beneficiary = findBeneficiary(id, customerId);
        if (updateRequest.nickName() != null) {
            beneficiary.setNickName(updateRequest.nickName());
        }
        return beneficiaryMapper.toBeneficiaryResponse(beneficiaryRepository.save(beneficiary));
    }

    public BeneficiaryResponse updateStatusById(
            Long id, UpdateStatusRequest updateStatusRequest, UUID customerId) {
        Beneficiary beneficiary = findBeneficiary(id, customerId);
        if (updateStatusRequest.status() != null) {
            beneficiary.setStatus(updateStatusRequest.status());
        }
        return beneficiaryMapper.toBeneficiaryResponse(beneficiaryRepository.save(beneficiary));
    }

    public void deleteBeneficiaryById(Long id, UUID customerId) {
        beneficiaryRepository.delete(findBeneficiary(id, customerId));
    }

    public AccountResponse getAccountByAccountNumber(String accountNumber, Jwt jwt) {
        if (jwt == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        return accountServiceClient.getAccountByAccountNumber(
                accountNumber, "Bearer " + jwt.getTokenValue());
    }

    private Beneficiary findBeneficiary(Long id, UUID customerId) {
        return beneficiaryRepository.findByIdAndCustomerId(id, customerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Beneficiary not found"));
    }

}
