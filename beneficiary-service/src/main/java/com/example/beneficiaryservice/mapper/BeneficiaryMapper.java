package com.example.beneficiaryservice.mapper;

import com.example.beneficiaryservice.dto.BeneficiaryResponse;
import com.example.beneficiaryservice.entity.Beneficiary;
import org.springframework.stereotype.Component;


@Component
public final class BeneficiaryMapper {

 public BeneficiaryResponse toBeneficiaryResponse(Beneficiary beneficiary) {
     return new BeneficiaryResponse(
             beneficiary.getId(),
             beneficiary.getBeneficiaryName(),
             beneficiary.getAccountNumber(),
             beneficiary.getIfscCode(),
             beneficiary.getBankName(),
             beneficiary.getNickName(),
             beneficiary.getStatus(),
             beneficiary.getCreatedAt()
     );
 }
}
