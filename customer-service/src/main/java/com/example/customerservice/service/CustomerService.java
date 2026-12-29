package com.example.customerservice.service;

import com.example.customerservice.constants.CustomerStatus;
import com.example.customerservice.dto.AddressRequest;
import com.example.customerservice.dto.CustomerRequest;
import com.example.customerservice.dto.CustomerResponse;
import com.example.customerservice.dto.CustomerProfileUpdateRequest;
import com.example.customerservice.entity.Address;
import com.example.customerservice.entity.Customer;
import com.example.customerservice.exception.DuplicateResourceException;
import com.example.customerservice.exception.ResourceNotFoundException;
import com.example.customerservice.repository.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional
    public CustomerResponse createCustomer(CustomerRequest request) {
        return createCustomer(request, null, UUID.randomUUID());
    }

    @Transactional
    public CustomerResponse createCustomer(
            CustomerRequest request,
            String registrationAttemptId,
            UUID customerId) {
        if (registrationAttemptId != null && !registrationAttemptId.isBlank()) {
            var existingAttempt = customerRepository.findByRegistrationAttemptId(registrationAttemptId);
            if (existingAttempt.isPresent()) {
                Customer existing = existingAttempt.get();
                if (!sameDetails(existing, request) || !existing.getId().equals(customerId)) {
                    throw new DuplicateResourceException(
                            "Registration attempt was reused with different customer details");
                }
                return mapToResponse(existing);
            }
        }

        if (customerRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("Email address already exists");
        }
        if (customerRepository.existsByPhoneNumber(request.phoneNumber())) {
            throw new DuplicateResourceException("Phone number already exists");
        }

        Customer customer = new Customer();
        customer.setId(customerId);
        customer.setFirstName(request.firstName());
        customer.setLastName(request.lastName());
        customer.setEmail(request.email());
        customer.setPhoneNumber(request.phoneNumber());
        customer.setAlternatePhoneNumber(request.alternatePhoneNumber());
        customer.setDateOfBirth(request.dateOfBirth());
        customer.setGender(request.gender());
        customer.setAddress(toAddress(request.address()));
        customer.setRegistrationAttemptId(registrationAttemptId);
        customer.setCustomerStatus(CustomerStatus.ACTIVE);
        return mapToResponse(customerRepository.save(customer));
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> getAllCustomers() {
        return customerRepository.findAll().stream().map(this::mapToResponse).toList();
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(UUID id) {
        return mapToResponse(findCustomer(id));
    }

    @Transactional
    public CustomerResponse updateCustomer(UUID id, CustomerRequest request) {
        Customer customer = findCustomer(id);
        if (!customer.getEmail().equalsIgnoreCase(request.email())
                && customerRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("Email address already exists");
        }
        if (!customer.getPhoneNumber().equals(request.phoneNumber())
                && customerRepository.existsByPhoneNumber(request.phoneNumber())) {
            throw new DuplicateResourceException("Phone number already exists");
        }

        customer.setFirstName(request.firstName());
        customer.setLastName(request.lastName());
        customer.setEmail(request.email());
        customer.setPhoneNumber(request.phoneNumber());
        customer.setAlternatePhoneNumber(request.alternatePhoneNumber());
        customer.setDateOfBirth(request.dateOfBirth());
        customer.setGender(request.gender());
        customer.setAddress(toAddress(request.address()));
        return mapToResponse(customerRepository.save(customer));
    }

    @Transactional
    public CustomerResponse updateCustomerProfile(UUID id, CustomerProfileUpdateRequest request) {
        Customer customer = findCustomer(id);
        if (request.email() != null
                && !customer.getEmail().equalsIgnoreCase(request.email())
                && customerRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("Email address already exists");
        }
        if (request.phoneNumber() != null
                && !customer.getPhoneNumber().equals(request.phoneNumber())
                && customerRepository.existsByPhoneNumber(request.phoneNumber())) {
            throw new DuplicateResourceException("Phone number already exists");
        }
        if (request.firstName() != null) {
            customer.setFirstName(request.firstName());
        }
        if (request.lastName() != null) {
            customer.setLastName(request.lastName());
        }
        if (request.email() != null) {
            customer.setEmail(request.email());
        }
        if (request.phoneNumber() != null) {
            customer.setPhoneNumber(request.phoneNumber());
        }
        return mapToResponse(customerRepository.save(customer));
    }

    @Transactional
    public CustomerResponse updateCustomerStatus(UUID id, CustomerStatus status) {
        Customer customer = findCustomer(id);
        customer.setCustomerStatus(status);
        return mapToResponse(customerRepository.save(customer));
    }

    @Transactional
    public void deleteCustomer(UUID id) {
        customerRepository.delete(findCustomer(id));
    }

    private Customer findCustomer(UUID id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Customer not found with ID: " + id));
    }

    private Address toAddress(AddressRequest request) {
        if (request == null) {
            return null;
        }
        Address address = new Address();
        address.setHouseNumber(request.houseNumber());
        address.setStreet(request.street());
        address.setAddressLine2(request.addressLine2());
        address.setCity(request.city());
        address.setState(request.state());
        address.setCountry(request.country());
        address.setZipCode(request.zipCode());
        return address;
    }

    private AddressRequest toAddressRequest(Address address) {
        if (address == null) {
            return null;
        }
        return new AddressRequest(
                address.getHouseNumber(),
                address.getStreet(),
                address.getAddressLine2(),
                address.getCity(),
                address.getState(),
                address.getCountry(),
                address.getZipCode());
    }

    private boolean sameDetails(Customer customer, CustomerRequest request) {
        return customer.getEmail().equalsIgnoreCase(request.email())
                && Objects.equals(customer.getFirstName(), request.firstName())
                && Objects.equals(customer.getLastName(), request.lastName())
                && Objects.equals(customer.getPhoneNumber(), request.phoneNumber())
                && Objects.equals(customer.getAlternatePhoneNumber(), request.alternatePhoneNumber())
                && Objects.equals(customer.getDateOfBirth(), request.dateOfBirth())
                && Objects.equals(customer.getGender(), request.gender())
                && Objects.equals(toAddressRequest(customer.getAddress()), request.address());
    }

    private CustomerResponse mapToResponse(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getDateOfBirth(),
                customer.getGender(),
                customer.getEmail(),
                customer.getPhoneNumber(),
                customer.getAlternatePhoneNumber(),
                toAddressRequest(customer.getAddress()),
                customer.getCustomerStatus(),
                customer.getCreatedAt(),
                customer.getUpdatedAt());
    }
}
