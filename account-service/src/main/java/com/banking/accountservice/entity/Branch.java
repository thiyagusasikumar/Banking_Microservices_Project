package com.banking.accountservice.entity;


import com.banking.accountservice.constant.BranchStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Getter
@Setter
@Table(
        name = "branches",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = "branch_code"),
                @UniqueConstraint(columnNames = "ifsc_code")
        }
)
@NoArgsConstructor
@AllArgsConstructor
public class Branch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String branchCode;

    @Column(nullable = false)
    private String branchName;

    @Column(nullable = false)
    private String ifscCode;

    private String addressLine1;

    private String addressLine2;

    private String city;

    private String state;

    private String district;

    private String pincode;

    private String phoneNumber;

    private String email;

    @Enumerated(EnumType.STRING)
    private BranchStatus status;

    private Instant createdAt;

    private Instant updatedAt;


    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();

    }
}