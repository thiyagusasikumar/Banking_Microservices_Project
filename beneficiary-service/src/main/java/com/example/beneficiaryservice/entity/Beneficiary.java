package com.example.beneficiaryservice.entity;


import com.example.beneficiaryservice.constants.BeneficiaryStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Beneficiary {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String beneficiaryName;
    @Column(nullable = false)
    private UUID customerId;
    @Column(nullable = false)
    private String accountNumber;
    @Column(nullable = false)
    private String ifscCode;

    private String bankName;

    private String nickName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BeneficiaryStatus status;

    private Instant createdAt;

    private Instant updatedAt;

    @PrePersist
    public void prePersist()
    {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }
    @PreUpdate
    public void preUpdate()
    {
        this.updatedAt = Instant.now();
    }

}
