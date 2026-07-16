package com.souqsayarat.dealer.application;

import com.souqsayarat.auth.application.port.PasswordHasher;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DealerService {

    private final DealerRepository dealerRepository;
    private final PasswordHasher passwordHasher;
    private final ContactVerificationService contactVerificationService;

    /**
     * Creates the dealer account service with persistence and security ports.
     *
     * @param dealerRepository repository used to read and persist dealer accounts
     * @param passwordHasher abstraction used to hash registration passwords
     * @param contactVerificationService service that sends the initial email verification code
     */
    public DealerService(DealerRepository dealerRepository, PasswordHasher passwordHasher,
                         ContactVerificationService contactVerificationService) {
        this.dealerRepository = dealerRepository;
        this.passwordHasher = passwordHasher;
        this.contactVerificationService = contactVerificationService;
    }

    /**
     * Registers a unique local dealer account, hashes its password, and sends a verification code.
     *
     * @param command validated dealer registration data
     * @return persisted unverified dealer
     * @throws ApplicationException when the email is already registered
     */
    @Transactional
    public RegisteredDealer register(RegisterDealerCommand command) {
        if (dealerRepository.existsByEmailIgnoreCase(command.email())) {
            throw new ApplicationException(ErrorType.CONFLICT, "Email already registered");
        }

        Dealer dealer = new Dealer();
        dealer.setName(command.name());
        dealer.setEmail(command.email());
        dealer.setPasswordHash(passwordHasher.hash(command.password()));
        dealer.setPhone(command.phone());
        dealer.setCity(command.city());
        Dealer saved = dealerRepository.save(dealer);
        contactVerificationService.startEmailVerification(saved);

        return new RegisteredDealer(saved);
    }

    /**
     * Retrieves a dealer by identifier.
     *
     * @param dealerId dealer identifier
     * @return persisted dealer
     * @throws ApplicationException when no dealer exists
     */
    @Transactional(readOnly = true)
    public Dealer get(Long dealerId) {
        return findDealer(dealerId);
    }

    /**
     * Updates and normalizes the required phone and city fields for the authenticated dealer.
     *
     * @param dealerId authenticated dealer identifier
     * @param phone dealer phone number
     * @param city dealer city
     * @return updated managed dealer
     */
    @Transactional
    public Dealer updateProfile(Long dealerId, String phone, String city) {
        Dealer dealer = findDealer(dealerId);
        dealer.setPhone(phone.trim());
        dealer.setCity(city.trim());
        return dealer;
    }

    /**
     * Resolves a dealer or raises the shared not-found application error.
     *
     * @param dealerId dealer identifier
     * @return persisted dealer
     */
    private Dealer findDealer(Long dealerId) {
        return dealerRepository.findById(dealerId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Dealer not found"));
    }

    public record RegisterDealerCommand(String name, String email, String password, String phone, String city) {
    }

    public record RegisteredDealer(Dealer dealer) {
    }
}
