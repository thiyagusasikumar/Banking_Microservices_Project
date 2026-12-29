package com.banking.authservice.Service;


import com.banking.authservice.client.CustomerServiceClient;
import com.banking.authservice.constants.*;
import com.banking.authservice.dto.*;
import com.banking.authservice.entity.RegistrationAttempt;
import com.banking.authservice.entity.User;
import com.banking.authservice.exception.AccountNotActiveException;
import com.banking.authservice.exception.DuplicateUserException;
import com.banking.authservice.exception.AuthenticationFailedException;
import com.banking.authservice.exception.InvalidCredentialsException;
import com.banking.authservice.exception.KeyCloakCreationException;
import com.banking.authservice.exception.DuplicateEmailException;


import com.banking.authservice.mapper.UserMapper;
import com.banking.authservice.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import feign.FeignException;
import feign.RetryableException;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {
    public static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "userName", "email", "role", "status");

    @Value("${keycloak.server-url}")
    private String serverUrl;

    @Value("${keycloak.realm}")
    private String realm;

    @Value("${keycloak.token-url}")
    private String tokenUrl;

    @Value("${keycloak.client-id}")
    private String clientId;

    @Value("${keycloak.client-secret}")
    private String clientSecret;

    private final UserRepository userRepository;
    private final KeycloakUserService keycloakUserService;
    private final RestClient restClient;
    private final UserMapper userMapper;
    private final RegistrationAttemptService registrationAttemptService;
    private final UserRegistrationPersistenceService userRegistrationPersistenceService;
    private final CustomerServiceClient customerServiceClient;


    public RegisterResponse register(RegisterRequest request) {
        request.setEmail(normalizeEmail(request.getEmail()));
        RegistrationAttempt attempt = findOrStartRegistrationAttempt(
                request.getUserName(),
                request.getEmail(),
                RegistrationType.CUSTOMER,
                Roles.CUSTOMER
        );

        Optional<UserRepresentation> keycloakUser = findKeycloakUserForAttempt(attempt);
        if (keycloakUser.isPresent()) {
            verifyMatchingIdentity(
                    keycloakUser.get(), request.getUserName(), request.getEmail(),
                    request.getFirstName(), request.getLastName(), request.getPhoneNumber());
            keycloakUserService.verifyCredentials(
                    request.getUserName(),
                    request.getPassword()
            );
            return completeRegistration(
                    attempt, keycloakUser.get().getId(), Roles.CUSTOMER,
                    request.getUserName(), request.getEmail(), request.getFirstName(),
                    request.getLastName(), request.getPhoneNumber(),
                    toCustomerRequest(request), true
            );
        }
        String keycloakUserId;
        try {
            keycloakUserId = keycloakUserService.createUser(
                    request,
                    attempt.getAttemptId()
            );
        } catch (DuplicateUserException ex) {
            return reconcileDuplicateRegistration(
                    attempt,
                    ex,
                    request.getUserName(),
                    request.getEmail(),
                    request.getPassword(),
                    true,
                    Roles.CUSTOMER,
                    request.getFirstName(),
                    request.getLastName(),
                    request.getPhoneNumber(),
                    toCustomerRequest(request)
            );
        } catch (KeyCloakCreationException ex) {
            markRegistrationFailedIfPermanent(attempt, ex.isRetryable());
            throw ex;
        }
        registrationAttemptService.updateKeycloakUserId(
                attempt.getAttemptId(),
                keycloakUserId
        );
        return completeRegistration(
                attempt, keycloakUserId, Roles.CUSTOMER,
                request.getUserName(), request.getEmail(), request.getFirstName(),
                request.getLastName(), request.getPhoneNumber(),
                toCustomerRequest(request), true
        );
    }

    public RegisterResponse registerEmployee(RegisterEmployeeRequest request) {
        request.setEmail(normalizeEmail(request.getEmail()));
        EmployeeRoles role;
        try {
            role = EmployeeRoles.valueOf(
                    request.getRole().trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new IllegalArgumentException("Invalid employee role");
        }
        RegistrationAttempt attempt = findOrStartRegistrationAttempt(
                request.getUserName(),
                request.getEmail(),
                RegistrationType.EMPLOYEE,
                Roles.valueOf(role.name())
        );

        Optional<UserRepresentation> keycloakUser = findKeycloakUserForAttempt(attempt);
        if (keycloakUser.isPresent()) {
            verifyMatchingIdentity(
                    keycloakUser.get(), request.getUserName(), request.getEmail(),
                    request.getFirstName(), request.getLastName(), request.getPhoneNumber());
            return completeRegistration(
                    attempt, keycloakUser.get().getId(), Roles.valueOf(role.name()),
                    request.getUserName(), request.getEmail(), request.getFirstName(),
                    request.getLastName(), request.getPhoneNumber(),
                    toCustomerRequest(request), true
            );
        }

        String keycloakUserId;
        try {
            keycloakUserId = keycloakUserService.createEmployee(
                    request,
                    role,
                    attempt.getAttemptId()
            );
        } catch (DuplicateUserException ex) {
            return reconcileDuplicateRegistration(
                    attempt,
                    ex,
                    request.getUserName(),
                    request.getEmail(),
                    request.getPassword(),
                    false,
                    Roles.valueOf(role.name()),
                    request.getFirstName(),
                    request.getLastName(),
                    request.getPhoneNumber(),
                    toCustomerRequest(request)
            );
        } catch (KeyCloakCreationException ex) {
            markRegistrationFailedIfPermanent(attempt, ex.isRetryable());
            throw ex;
        }
        registrationAttemptService.updateKeycloakUserId(
                attempt.getAttemptId(),
                keycloakUserId
        );


        return completeRegistration(
                attempt, keycloakUserId, Roles.valueOf(role.name()),
                request.getUserName(), request.getEmail(), request.getFirstName(),
                request.getLastName(), request.getPhoneNumber(),
                toCustomerRequest(request), true
        );
    }

    private RegistrationAttempt findOrStartRegistrationAttempt(
            String userName,
            String email,
            RegistrationType registrationType,
            Roles registrationRole
    ) {
        Optional<RegistrationAttempt> completedByUserName =
                registrationAttemptService.findCompletedAttemptByUserName(userName, registrationType);
        if (completedByUserName.isPresent()) {
            throw new DuplicateUserException("Username already exists");
        }
        Optional<RegistrationAttempt> completedByEmail =
                registrationAttemptService.findCompletedAttemptByEmail(email, registrationType);
        if (completedByEmail.isPresent()) {
            throw new DuplicateEmailException("Email already exists");
        }

        Optional<RegistrationAttempt> incompleteAttempt =
                registrationAttemptService.findIncompleteAttempt(userName, registrationType);
        if (incompleteAttempt.isPresent()) {
            RegistrationAttempt attempt = incompleteAttempt.get();
            if (attempt.getRegistrationRole() != registrationRole) {
                throw new DuplicateUserException(
                        "Username already exists with a different registration role");
            }
            if (attempt.getEmail() == null) {
                registrationAttemptService.updateEmail(attempt.getAttemptId(), email);
            } else if (!attempt.getEmail().equalsIgnoreCase(email)) {
                throw new DuplicateUserException(
                        "Username already exists with a different email");
            }
            return attempt;
        }

        Optional<RegistrationAttempt> attemptByEmail =
                registrationAttemptService.findIncompleteAttemptByEmail(email, registrationType);
        if (attemptByEmail.isPresent()) {
            throw new DuplicateEmailException("Email is already being registered");
        }

        userIsAvailable(userName, email);
        return registrationAttemptService.startRegistrationAttempt(
                userName,
                email,
                registrationType,
                registrationRole
        );
    }

    private RegisterResponse reconcileDuplicateRegistration(
            RegistrationAttempt attempt,
            DuplicateUserException exception,
            String userName,
            String email,
            String password,
            boolean verifyCredentials,
            Roles role,
            String firstName,
            String lastName,
            String phoneNumber,
            CustomerRequest customerRequest
    ) {
        Optional<UserRepresentation> existingUser = findKeycloakUserForAttempt(attempt);
        if (existingUser.isPresent()) {
            verifyMatchingIdentity(
                    existingUser.get(), userName, email,
                    firstName, lastName, phoneNumber);
            if (verifyCredentials) {
                keycloakUserService.verifyCredentials(userName, password);
            }
            return completeRegistration(
                    attempt, existingUser.get().getId(), role,
                    userName, email, firstName, lastName, phoneNumber,
                    customerRequest, true
            );
        }

        registrationAttemptService.updateStatus(
                attempt.getAttemptId(),
                RegistrationAttemptStatus.FAILED
        );
        throw exception;
    }

    private void userIsAvailable(String userName, String email) {

        if (userRepository.findByUserName(userName) != null) {
            throw new DuplicateUserException("Username already exists");
        }

        if (userRepository.findByEmail(email).isPresent()) {
            throw new DuplicateEmailException("Email already exists");
        }
    }

    private void markRegistrationFailedIfPermanent(
            RegistrationAttempt attempt,
            boolean retryable) {
        if (!retryable) {
            registrationAttemptService.updateStatus(
                    attempt.getAttemptId(),
                    RegistrationAttemptStatus.FAILED);
        }
    }

    private Optional<UserRepresentation> findKeycloakUserForAttempt(RegistrationAttempt attempt) {
        try {
            return keycloakUserService.findUserByRegistrationAttempt(attempt.getAttemptId());
        } catch (KeyCloakCreationException ex) {
            markRegistrationFailedIfPermanent(attempt, ex.isRetryable());
            throw ex;
        }
    }

    private void verifyMatchingIdentity(
            UserRepresentation keycloakUser,
            String userName,
            String email,
            String firstName,
            String lastName,
            String phoneNumber) {
        if (keycloakUser.getUsername() != null
                && !keycloakUser.getUsername().equals(userName)) {
            throw new DuplicateUserException(
                    "Username already exists with different registration details");
        }
        if (keycloakUser.getEmail() != null
                && !keycloakUser.getEmail().equalsIgnoreCase(email)) {
            throw new DuplicateUserException(
                    "Email already exists with different registration details");
        }
        if (!java.util.Objects.equals(keycloakUser.getFirstName(), firstName)
                || !java.util.Objects.equals(keycloakUser.getLastName(), lastName)) {
            throw new DuplicateUserException(
                    "Registration attempt was resumed with different name details");
        }
        String keycloakPhone = Optional.ofNullable(keycloakUser.getAttributes())
                .map(attributes -> attributes.get("phoneNumber"))
                .filter(values -> !values.isEmpty())
                .map(values -> values.get(0))
                .orElse(null);
        if (!java.util.Objects.equals(keycloakPhone, phoneNumber)) {
            throw new DuplicateUserException(
                    "Registration attempt was resumed with a different phone number");
        }
    }

    private User saveUser(
            String keycloakUserId,
            String username,
            String email,
            UUID customerId,
            Roles role,
            String firstName,
            String lastName,
            String phoneNumber) {
        User user = new User();
        user.setKeycloakUserId(keycloakUserId);
        user.setUserName(username);
        user.setEmail(email);
        user.setCustomerId(customerId);
        user.setRole(role);
        user.setEmailVerified(false);
        try {
            return userRegistrationPersistenceService.saveUser(user);
        } catch (DataIntegrityViolationException ex) {
            User existingUser = userRepository.findByKeycloakUserId(keycloakUserId).orElse(null);
            if (existingUser != null
                    && username.equals(existingUser.getUserName())
                    && email.equalsIgnoreCase(existingUser.getEmail())) {
                return existingUser;
            }
            if (userRepository.findByUserName(username) != null) {
                throw new DuplicateUserException("Username already exists");
            }
            if (userRepository.findByEmail(email).isPresent()) {
                throw new DuplicateEmailException("Email already exists");
            }
            throw ex;
        }
    }

    private RegisterResponse completeRegistration(
            RegistrationAttempt attempt,
            String keycloakUserId,
            Roles role,
            String username,
            String email,
            String firstName,
            String lastName,
            String phoneNumber,
            CustomerRequest customerRequest,
            boolean sendVerificationEmail) {
        registrationAttemptService.updateKeycloakUserId(
                attempt.getAttemptId(),
                keycloakUserId
        );
        keycloakUserService.ensureRealmRole(keycloakUserId, role.name());

        UUID customerId = registrationAttemptService.ensureCustomerId(attempt.getAttemptId());
        User user = userRepository.findByKeycloakUserId(keycloakUserId).orElse(null);
        if (user == null) {
            user = saveUser(
                    keycloakUserId, username, email, customerId,
                    role, firstName, lastName, phoneNumber
            );
        } else {
            user.setCustomerId(customerId);
            user.setUserName(username);
            user.setEmail(email);
            user.setRole(role);
            user = userRepository.save(user);
        }
        registrationAttemptService.updateLocalUserId(attempt.getAttemptId(), user.getId());

        CustomerResponse customerResponse = createCustomerWithRetry(
                customerRequest, attempt, customerId);
        if (customerResponse == null || customerResponse.getId() == null) {
            registrationAttemptService.updateStatus(
                    attempt.getAttemptId(), RegistrationAttemptStatus.FAILED);
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Customer service returned an invalid registration response"
            );
        }
        if (!customerId.equals(customerResponse.getId())) {
            registrationAttemptService.updateStatus(
                    attempt.getAttemptId(), RegistrationAttemptStatus.FAILED);
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Customer service returned a different customer ID than requested");
        }

        registrationAttemptService.updateStatus(
                attempt.getAttemptId(), RegistrationAttemptStatus.CUSTOMER_CREATED);
        keycloakUserService.updateCustomerIdAttribute(
                customerId,
                keycloakUserId
        );
        if (sendVerificationEmail) {
            keycloakUserService.sendVerificationEmail(keycloakUserId);
        }

        user.setCustomerId(customerResponse.getId());
        user = userRegistrationPersistenceService.completeRegistration(
                user, firstName + " " + lastName, attempt.getAttemptId());
        return userMapper.toRegisterResponse(user);
    }

    private CustomerResponse createCustomerWithRetry(
            CustomerRequest request,
            RegistrationAttempt attempt,
            UUID customerId) {
        FeignException lastFailure = null;
        for (int retry = 1; retry <= 3; retry++) {
            try {
                return customerServiceClient.createCustomer(
                        request,
                        attempt.getAttemptId(),
                        customerId.toString()
                ).getBody();
            } catch (FeignException ex) {
                log.error(
                        "Customer service registration failed (status {}): {}",
                        ex.status(),
                        ex.contentUTF8(),
                        ex);
                if (ex.status() == HttpStatus.CONFLICT.value()) {
                    CustomerResponse existingCustomer =
                            findCustomerAfterConflict(customerId);
                    if (existingCustomer != null
                            && matchesCustomerRequest(existingCustomer, request, customerId)) {
                        return existingCustomer;
                    }
                }
                if (!isTransientCustomerFailure(ex)) {
                    registrationAttemptService.updateStatus(
                            attempt.getAttemptId(), RegistrationAttemptStatus.FAILED);
                    HttpStatus downstreamStatus = HttpStatus.resolve(ex.status());
                    HttpStatus responseStatus = downstreamStatus != null
                            && downstreamStatus.is4xxClientError()
                            ? downstreamStatus
                            : HttpStatus.BAD_GATEWAY;
                    throw new ResponseStatusException(
                            responseStatus,
                            responseStatus.is4xxClientError()
                                    ? "Customer service rejected the registration request"
                                    : "Customer service could not complete registration",
                            ex
                    );
                }
                lastFailure = ex;
                if (retry < 3) {
                    pauseBeforeRegistrationRetry(retry);
                }
            }
        }
        throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "Customer service could not complete registration after retries",
                lastFailure
        );
    }

    private CustomerResponse findCustomerAfterConflict(UUID customerId) {
        try {
            CustomerResponse existingCustomer =
                    customerServiceClient.getCustomer(customerId.toString()).getBody();
            if (existingCustomer == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Customer service returned an invalid registration response");
            }
            return existingCustomer;
        } catch (FeignException ex) {
            if (ex.status() == HttpStatus.NOT_FOUND.value()) {
                return null;
            }
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Customer service could not verify the registration after a conflict",
                    ex);
        }
    }

    private boolean matchesCustomerRequest(
            CustomerResponse customer,
            CustomerRequest request,
            UUID customerId) {
        return customerId.equals(customer.getId())
                && java.util.Objects.equals(customer.getFirstName(), request.getFirstName())
                && java.util.Objects.equals(customer.getLastName(), request.getLastName())
                && customer.getEmail() != null
                && customer.getEmail().equalsIgnoreCase(request.getEmail())
                && java.util.Objects.equals(customer.getPhoneNumber(), request.getPhoneNumber())
                && java.util.Objects.equals(
                        customer.getAlternatePhoneNumber(), request.getAlternatePhoneNumber())
                && java.util.Objects.equals(customer.getDateOfBirth(), request.getDateOfBirth())
                && java.util.Objects.equals(customer.getGender(), request.getGender())
                && java.util.Objects.equals(customer.getAddress(), request.getAddress());
    }

    private boolean isTransientCustomerFailure(FeignException exception) {
        int status = exception.status();
        return exception instanceof RetryableException
                || status < 0
                || status == 408
                || status == 429
                || status >= 500;
    }

    private void pauseBeforeRegistrationRetry(int retry) {
        try {
            Thread.sleep(200L * retry);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Registration retry was interrupted",
                    ex
            );
        }
    }

    private CustomerRequest toCustomerRequest(RegisterRequest request) {
        CustomerRequest customerRequest = new CustomerRequest();
        customerRequest.setFirstName(request.getFirstName());
        customerRequest.setLastName(request.getLastName());
        customerRequest.setEmail(request.getEmail());
        customerRequest.setDateOfBirth(request.getDateOfBirth());
        customerRequest.setGender(request.getGender());
        customerRequest.setAddress(request.getAddress());
        customerRequest.setPhoneNumber(request.getPhoneNumber());
        customerRequest.setAlternatePhoneNumber(request.getAlternatePhoneNumber());
        return customerRequest;
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private CustomerRequest toCustomerRequest(RegisterEmployeeRequest request) {
        CustomerRequest customerRequest = new CustomerRequest();
        customerRequest.setFirstName(request.getFirstName());
        customerRequest.setLastName(request.getLastName());
        customerRequest.setEmail(request.getEmail());
        customerRequest.setDateOfBirth(request.getDateOfBirth());
        customerRequest.setGender(request.getGender());
        customerRequest.setAddress(request.getAddress());
        customerRequest.setPhoneNumber(request.getPhoneNumber());
        customerRequest.setAlternatePhoneNumber(request.getAlternatePhoneNumber());
        return customerRequest;
    }

    private CustomerAddressRequest toCustomerAddress(String address) {
        return address == null || address.isBlank()
                ? null
                : new CustomerAddressRequest(null, address, null, null, null, null, null);
    }

    public LoginResult login(LoginRequest loginRequest) {

        User user = userRepository.findByUserNameOrEmail(loginRequest.getLoginId(), loginRequest.getLoginId())
                .orElseThrow(() -> new AuthenticationFailedException(ErrorCode.INVALID_USERNAME_OR_PASSWORD, "Invalid username or password"));

        keycloakUserService.verifyCredentials(user.getUserName(), loginRequest.getPassword());

        if (user.getStatus().equals(UserStatus.INACTIVE)) {
            throw new AccountNotActiveException();
        }
        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("grant_type", "password");
        formData.add("client_id", clientId);
        formData.add("client_secret", clientSecret);
        formData.add("username", loginRequest.getLoginId());
        formData.add("password", loginRequest.getPassword());
        try {
            KeycloakTokenResponse tokenResponse = restClient.post().uri(tokenUrl).
                    contentType(MediaType.APPLICATION_FORM_URLENCODED).
                    body(formData).
                    retrieve().
                    body(KeycloakTokenResponse.class);

            if (tokenResponse == null || tokenResponse.getAccessToken() == null) {
                throw new RestClientException("Keycloak returned an invalid token response");
            }
            LoginResponse loginResponse = userMapper.toLoginResponse(tokenResponse);
            return new LoginResult(loginResponse, tokenResponse.getRefreshToken(), tokenResponse.getRefreshExpiresIn());

        } catch (HttpClientErrorException.BadRequest
                 | HttpClientErrorException.Unauthorized ex) {

            throw new AuthenticationFailedException(ErrorCode.INVALID_USERNAME_OR_PASSWORD,
                    "Invalid username or password");

        }
    }

    public LoginResult refreshToken(String refreshToken) {
        try {
            KeycloakTokenResponse tokenResponse = keycloakUserService.refreshToken(refreshToken);

            if (tokenResponse == null || tokenResponse.getAccessToken() == null || tokenResponse.getRefreshToken() == null) {
                throw new AuthenticationFailedException(ErrorCode.REFRESH_TOKEN_INVALID, "Invalid refresh token");
            }
            LoginResponse loginResponse = userMapper.toLoginResponse(tokenResponse);

            return new LoginResult(loginResponse, tokenResponse.getRefreshToken(), tokenResponse.getRefreshExpiresIn());
        } catch (HttpClientErrorException.BadRequest | HttpClientErrorException.Unauthorized ex) {
            throw new AuthenticationFailedException(ErrorCode.REFRESH_TOKEN_EXPIRED, "refresh token is invalid or expired");
        }
    }

    public UserUpdateResponse userUpdate(String keycloakUserId, UserUpdateRequest updateRequest) {
        User user = userRepository.findByKeycloakUserId(keycloakUserId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        if (user.getCustomerId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "User does not have an associated customer profile");
        }

        String updatedEmail = updateRequest.getEmail() == null
                ? null
                : normalizeEmail(updateRequest.getEmail());
        if (updatedEmail != null
                && !updatedEmail.equalsIgnoreCase(user.getEmail())
                && userRepository.findByEmail(updatedEmail).isPresent()) {
            throw new DuplicateUserException("Email is already in use");
        }

        CustomerResponse previousProfile = customerServiceClient
                .getCustomer(user.getCustomerId().toString())
                .getBody();
        if (previousProfile == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "Customer service returned an empty profile");
        }
        CustomerProfileUpdateRequest profileUpdate = new CustomerProfileUpdateRequest(
                updateRequest.getFirstName(),
                updateRequest.getLastName(),
                updatedEmail,
                updateRequest.getPhoneNumber());
        CustomerResponse updatedProfile = customerServiceClient
                .updateCustomerProfile(user.getCustomerId().toString(), profileUpdate)
                .getBody();
        if (updatedProfile == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "Customer service returned an empty updated profile");
        }
        UserUpdateRequest identityUpdate = new UserUpdateRequest(
                updatedEmail,
                updateRequest.getFirstName(),
                updateRequest.getLastName(),
                updateRequest.getPhoneNumber());
        try {
            keycloakUserService.updateProfile(keycloakUserId, identityUpdate);
        } catch (RuntimeException identityFailure) {
            try {
                customerServiceClient.updateCustomerProfile(
                        user.getCustomerId().toString(),
                        new CustomerProfileUpdateRequest(
                                previousProfile.getFirstName(),
                                previousProfile.getLastName(),
                                previousProfile.getEmail(),
                                previousProfile.getPhoneNumber()));
            } catch (RuntimeException compensationFailure) {
                identityFailure.addSuppressed(compensationFailure);
                log.error("Could not restore customer profile after identity update failed; customerId={}",
                        user.getCustomerId(), compensationFailure);
            }
            throw identityFailure;
        }

        boolean emailChanged = updatedEmail != null
                && !updatedEmail.equalsIgnoreCase(user.getEmail());
        boolean emailNeedsVerification = updatedEmail != null
                && (emailChanged || !user.isEmailVerified());
        if (emailChanged) {
            user.setEmail(updatedEmail);
            user.setEmailVerified(false);
        }
        User savedUser = userRepository.save(user);
        if (emailNeedsVerification) {
            keycloakUserService.sendVerificationEmail(keycloakUserId);
        }
        return new UserUpdateResponse(
                savedUser.getUserName(),
                savedUser.getEmail(),
                updatedProfile.getFirstName(),
                updatedProfile.getLastName(),
                updatedProfile.getPhoneNumber());
    }

    public void logout(String token) {
        String logoutUrl = serverUrl
                + "/realms/" + realm
                + "/protocol/openid-connect/logout";

        MultiValueMap<String, String> form =
                new LinkedMultiValueMap<>();

        form.add("client_id", clientId);
        form.add("refresh_token", token);

        if (clientSecret != null && !clientSecret.isBlank()) {
            form.add("client_secret", clientSecret);
        }

        try {
            restClient.post()
                    .uri(logoutUrl)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.BadRequest
                 | HttpClientErrorException.Unauthorized ex) {
            throw new AuthenticationFailedException(ErrorCode.REFRESH_TOKEN_EXPIRED, "Refresh token is invalid or expired");
        }
    }

    public CurrentUserResponse getCurrentUser(String keycloakUserId) {
        User user = userRepository.findByKeycloakUserId(keycloakUserId).orElseThrow(() -> new UsernameNotFoundException("User not found"));
        if (user.getCustomerId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "User does not have an associated customer profile");
        }
        CustomerResponse customer = customerServiceClient
                .getCustomer(user.getCustomerId().toString())
                .getBody();
        if (customer == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "Customer service returned an empty profile");
        }
        return new CurrentUserResponse(
                user.getId(),
                user.getKeycloakUserId(),
                user.getUserName(),
                user.getEmail(),
                customer.getPhoneNumber());
    }

    public AdminUserResponse getUser(Long id) {
        User user = userRepository.findById(id).orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return userMapper.toAdminUserResponse(user);
    }

    public void deactivateUser(String keycloakUserId) {
        User user = userRepository.findByKeycloakUserId(keycloakUserId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        updateUserStatus(user, UserStatus.INACTIVE);
    }

    public void activateUserByAdmin(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        updateUserStatus(user, UserStatus.ACTIVE);
    }

    public void deactivateUserByAdmin(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        updateUserStatus(user, UserStatus.INACTIVE);
    }

    private void updateUserStatus(User user, UserStatus newStatus) {
        UserStatus previousStatus = user.getStatus();
        if (previousStatus == newStatus) {
            throw new InvalidCredentialsException(
                    ErrorCode.USER_IS_INACTIVE, newStatus == UserStatus.ACTIVE ? "User is active" : "User is inactive"
            );
        }

        String keycloakUserId = user.getKeycloakUserId();
        try {
            setKeycloakStatus(keycloakUserId, newStatus);
        } catch (KeyCloakCreationException ex) {
            log.error(
                    "Could not change Keycloak account status; userId={}, status={}",
                    keycloakUserId,
                    newStatus,
                    ex
            );
            throw ex;
        }

        user.setStatus(newStatus);
        try {
            userRepository.save(user);
        } catch (DataAccessException ex) {
            user.setStatus(previousStatus);
            log.error(
                    "Could not persist account status; userId={}, status={}",
                    keycloakUserId,
                    newStatus,
                    ex
            );
            try {
                setKeycloakStatus(keycloakUserId, previousStatus);
            } catch (RuntimeException compensationFailure) {
                ex.addSuppressed(compensationFailure);
                log.error(
                        "Could not restore Keycloak status after local status update failed; userId={}",
                        keycloakUserId,
                        compensationFailure
                );
            }
            throw ex;
        }
    }

    private void setKeycloakStatus(String keycloakUserId, UserStatus status) {
        if (status == UserStatus.ACTIVE) {
            keycloakUserService.activateUser(keycloakUserId);
        } else {
            keycloakUserService.deactivateUser(keycloakUserId);
        }
    }

    public Page<AdminUserResponse> searchUsers(String query, int page, int size, String sortBy, String direction) {
        if (page < 0) {
            throw new IllegalArgumentException("page must not be negative");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }
        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new IllegalArgumentException("sort fields are invalid" + sortBy);
        }
        Sort.Direction sortDirection;
        try {
            sortDirection = Sort.Direction.fromString(direction);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid sort direction");
        }
        Pageable pageable = PageRequest.of(page, size, Sort.by(sortDirection, sortBy));

        Page<User> users = userRepository.searchUsers(query == null || query.isBlank() ? null : query.trim(), pageable);

        return users.map(user -> new AdminUserResponse(
                user.getId(),
                user.getUserName(),
                user.getEmail(),
                user.getStatus()
        ));
    }

    public void forgotPassword(ForgotPassword forgotPassword) {
        String loginId = forgotPassword.getLoginId().trim();
        userRepository.findByUserNameOrEmail(loginId, loginId)
                .ifPresent(user -> keycloakUserService.sendPasswordResetEmail(
                        user.getKeycloakUserId()
                ));
    }
}
