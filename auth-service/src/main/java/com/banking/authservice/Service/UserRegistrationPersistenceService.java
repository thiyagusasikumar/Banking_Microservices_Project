package com.banking.authservice.Service;

import com.banking.authservice.entity.User;
import com.banking.authservice.entity.RegistrationAttempt;
import com.banking.authservice.constants.RegistrationAttemptStatus;
import com.banking.authservice.repository.RegistrationAttemptRepository;
import com.banking.authservice.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserRegistrationPersistenceService {

    private final UserRepository userRepository;
    private final OutboxService outboxService;
    private final RegistrationAttemptRepository registrationAttemptRepository;

    @Transactional
    public User saveUser(User user) {
        return userRepository.save(user);
    }

    @Transactional
    public User completeRegistration(User user, String customerName, String attemptId) {
        User savedUser = userRepository.save(user);
        outboxService.saveUserRegisteredEvent(savedUser, customerName);

        RegistrationAttempt attempt = registrationAttemptRepository.findByAttemptId(attemptId)
                .orElseThrow(() -> new IllegalStateException(
                        "Registration attempt not found: " + attemptId));
        attempt.setRegistrationStatus(RegistrationAttemptStatus.COMPLETED);
        registrationAttemptRepository.save(attempt);
        return savedUser;
    }
}
