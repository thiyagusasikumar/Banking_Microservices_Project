
package com.example.transaction_service.scheduler;

import com.example.transaction_service.constants.OutboxStatus;
import com.example.transaction_service.entity.TransactionOutbox;
import com.example.transaction_service.repository.OutboxRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;

@Service
@RequiredArgsConstructor
public class OutboxPublisher {

    private static final int MAX_RETRIES = 5;
    private static final long INITIAL_RETRY_DELAY_SECONDS = 60;
    private static final long MAX_RETRY_DELAY_SECONDS = 3600;

    private final OutboxRepository outboxRepository;

    private final KafkaTemplate<String, String> kafkaTemplate;

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void publishPendingEvents() {

        List<TransactionOutbox> events =
                outboxRepository.lockNextPendingBatch(Instant.now());

        for (TransactionOutbox event : events) {

            try {
                kafkaTemplate.send(
                        event.getTopic(),
                        event.getEventId(),
                        event.getPayload()
                ).get();

                markPublished(event);

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

                throw new IllegalStateException(
                        "Interrupted while publishing transaction event", e
                );

            } catch (ExecutionException | RuntimeException e) {

                recordFailure(event, e);
            }
        }
    }

    private void markPublished(TransactionOutbox event) {

        event.setStatus(OutboxStatus.PUBLISHED);
        event.setPublishedAt(Instant.now());
        event.setLastError(null);

        outboxRepository.save(event);
    }

    private void recordFailure(
            TransactionOutbox event,
            Exception error
    ) {

        int retryCount = event.getRetryCount() + 1;

        event.setRetryCount(retryCount);
        event.setLastError(error.getMessage());

        if (retryCount >= MAX_RETRIES) {

            event.setStatus(OutboxStatus.FAILED);

        } else {

            long delaySeconds = Math.min(
                    INITIAL_RETRY_DELAY_SECONDS * (1L << (retryCount - 1)),
                    MAX_RETRY_DELAY_SECONDS
            );

            event.setNextRetryAt(
                    Instant.now().plusSeconds(delaySeconds)
            );
        }

        outboxRepository.save(event);
    }
}
