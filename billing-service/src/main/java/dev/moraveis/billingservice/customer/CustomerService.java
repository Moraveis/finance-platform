package dev.moraveis.billingservice.customer;

import dev.moraveis.billingservice.helper.ConstraintViolationValidator;
import jakarta.transaction.Transactional;
import org.jspecify.annotations.NonNull;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class CustomerService {

    public static final String IDX_CUSTOMER_EMAIL_LOWER = "idx_customer_email_lower";

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public CustomerResponse findById(UUID id) {
        return CustomerResponse.from(findOrThrowException(id));
    }

    private @NonNull Customer findOrThrowException(UUID id) {
        return customerRepository.findById(id).orElseThrow(() -> new CustomerNotFoundException("Customer with id " + id + " not found"));
    }

    public Page<CustomerResponse> findAll(Pageable pageable) {
        return customerRepository.findAll(pageable).map(CustomerResponse::from);
    }

    @Transactional(rollbackOn = Exception.class)
    public CustomerResponse createCustomer(CreateCustomerRequest request) {
        try {
            return CustomerResponse.from(customerRepository.saveAndFlush(new Customer(request.name(), request.email(), request.currency())));
        } catch (DataIntegrityViolationException ex) {
            throw ConstraintViolationValidator.translate(ex, IDX_CUSTOMER_EMAIL_LOWER, EmailAlreadyExistsException::new);
        }
    }

}
