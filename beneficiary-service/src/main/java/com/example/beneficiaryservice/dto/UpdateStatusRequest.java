package com.example.beneficiaryservice.dto;

import com.example.beneficiaryservice.constants.BeneficiaryStatus;

public record UpdateStatusRequest (
        BeneficiaryStatus status
){

}
