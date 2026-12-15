package com.banking.ledgerservice.kafkaListener;

import com.banking.ledgerservice.dto.TransactionEvent;
import com.banking.ledgerservice.service.LedgerService;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;


@Component
public class TransactionEventListener {
    private static final Logger log = LoggerFactory.getLogger(TransactionEventListener.class);
    private final ObjectMapper objectMapper;

    private final LedgerService ledgerService;

    public TransactionEventListener(ObjectMapper objectMapper, LedgerService ledgerService) {
        this.objectMapper = objectMapper;
        this.ledgerService = ledgerService;
    }

    @KafkaListener(topics = "transaction-events")
    public void consume(String message) throws JsonProcessingException {
        TransactionEvent transactionEvent = objectMapper.readValue(message, TransactionEvent.class);
        if (transactionEvent == null || transactionEvent.eventType() == null) {
            log.warn("Ignoring transaction event without an event type");
            return;
        }

        String eventType = transactionEvent.eventType().trim().toUpperCase(java.util.Locale.ROOT);
        if (!switch (eventType) {
            case "TRANSACTION_COMPLETED", "DEPOSIT", "AMOUNT_DEPOSITED",
                 "WITHDRAWAL", "AMOUNT_WITHDRAWN", "MONEY_RECEIVED" -> true;
            default -> false;
        }) {
            log.debug("Ignoring unsupported transaction event type {} for event {}",
                    eventType, transactionEvent.eventId());
            return;
        }

        log.info("Received transaction event id={} type={}",
                transactionEvent.eventId(), eventType);
       ledgerService.createTransactionEvent(transactionEvent);
    }
}
