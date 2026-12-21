package com.banking.accountservice.mapper;

import com.banking.accountservice.dto.BranchCreateRequest;
import com.banking.accountservice.dto.BranchResponse;
import com.banking.accountservice.entity.Branch;
import org.springframework.stereotype.Component;

@Component
public final class BranchMapper {

     public BranchResponse toBranchResponse(Branch  branch){
          return  BranchResponse.builder()
                  .id(branch.getId())
                  .branchCode(branch.getBranchCode())
                  .branchName(branch.getBranchName())
                  .ifscCode(branch.getIfscCode())
                  .addressLine1(branch.getAddressLine1())
                  .addressLine2(branch.getAddressLine2())
                  .city(branch.getCity())
                  .state(branch.getState())
                  .district(branch.getDistrict())
                  .pincode(branch.getPincode())
                  .phoneNumber(branch.getPhoneNumber())
                  .email(branch.getEmail())
                  .status(branch.getStatus())
                  .createdAt(branch.getCreatedAt())
                  .updatedAt(branch.getUpdatedAt())
                  .build();
     }
}
