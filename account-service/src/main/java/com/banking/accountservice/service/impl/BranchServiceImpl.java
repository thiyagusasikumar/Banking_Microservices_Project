package com.banking.accountservice.service.impl;

import com.banking.accountservice.constant.BranchStatus;
import com.banking.accountservice.dto.BranchCreateRequest;
import com.banking.accountservice.dto.BranchResponse;
import com.banking.accountservice.entity.Branch;
import com.banking.accountservice.mapper.BranchMapper;
import com.banking.accountservice.repository.BranchRepository;
import com.banking.accountservice.service.BranchService;
import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.InvalidParameterException;

@Service
@RequiredArgsConstructor
public class BranchServiceImpl implements BranchService {
    private final BranchRepository branchRepository;
    private final BranchMapper branchMapper;

    @Value("${bank-code}")
    private String bankCode;

    @Override
    public BranchResponse createBranch(BranchCreateRequest branchCreateRequest) {
        validateBranchRequest(branchCreateRequest);
        String ifscCode=generateIfscCode(branchCreateRequest);
        Branch branch = new Branch();
        branch.setBranchCode(branchCreateRequest.branchCode());
        branch.setBranchName(branchCreateRequest.branchName());
        branch.setCity(branchCreateRequest.city());
        branch.setState(branchCreateRequest.state());
        branch.setEmail(branchCreateRequest.email());
        branch.setPhoneNumber(branchCreateRequest.phoneNumber());
        branch.setAddressLine1(branchCreateRequest.addressLine1());
        branch.setAddressLine2(branchCreateRequest.addressLine2());
        branch.setPincode(branchCreateRequest.pincode());
        branch.setDistrict(branchCreateRequest.district());
        branch.setIfscCode(ifscCode);
        branch.setStatus(BranchStatus.ACTIVE);
        Branch savedBranch= branchRepository.save(branch);
        return branchMapper.toBranchResponse(savedBranch);
    }

    public void validateBranchRequest(BranchCreateRequest branchCreateRequest) {
        if(branchCreateRequest.branchCode()==null|branchCreateRequest.branchName()==null|branchCreateRequest.city()==null){
            throw new InvalidParameterException("branchCode,ifscCode,city,branchName");
        }
    }
    public String generateIfscCode(BranchCreateRequest branchCreateRequest) {
        return bankCode+ "0" +branchCreateRequest.branchCode();
    }
}
