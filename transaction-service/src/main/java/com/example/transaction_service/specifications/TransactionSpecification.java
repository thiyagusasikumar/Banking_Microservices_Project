package com.example.transaction_service.specifications;

import com.example.transaction_service.constants.Status;
import com.example.transaction_service.constants.Type;
import com.example.transaction_service.entity.TransactionRecord;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TransactionSpecification {

    public static Specification<TransactionRecord> filterTransactions(
            List<Long> accountIds,
            String query,
            Type type,
            Status status) {

        return (root, queryBuilder, cb) -> {

            List<Predicate> predicates = new ArrayList<>();

            Predicate sourceAccount = root
                    .get("sourceAccount")
                    .in(accountIds);

            Predicate destinationAccount = root
                    .get("destinationAccount")
                    .in(accountIds);

            predicates.add(
                    cb.or(sourceAccount, destinationAccount)
            );

            if (query != null && !query.isBlank()) {

                predicates.add(
                        cb.like(
                                cb.lower(root.get("transactionReference")),
                                "%" + query.trim().toLowerCase(Locale.ROOT) + "%"
                        )
                );
            }

            // Filter by type
            if (type != null) {
                predicates.add(
                        cb.equal(root.get("type"), type)
                );
            }

            // Filter by status
            if (status != null) {
                predicates.add(
                        cb.equal(root.get("status"), status)
                );
            }

            return cb.and(
                    predicates.toArray(new Predicate[0])
            );
        };
    }
}
