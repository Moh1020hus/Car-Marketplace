package com.souqsayarat.dealer;

import com.souqsayarat.auth.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/dealers")
public class DealerController {

    private final DealerRepository dealerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public DealerController(DealerRepository dealerRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.dealerRepository = dealerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostMapping
    public ResponseEntity<RegisterDealerResponse> register(@Valid @RequestBody RegisterDealerRequest request) {
        if (dealerRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }

        Dealer dealer = new Dealer();
        dealer.setName(request.name());
        dealer.setEmail(request.email());
        dealer.setPasswordHash(passwordEncoder.encode(request.password()));
        dealer.setPhone(request.phone());
        dealer.setCity(request.city());
        Dealer saved = dealerRepository.save(dealer);

        String token = jwtService.generateToken(saved.getId(), saved.getEmail());
        return ResponseEntity.status(HttpStatus.CREATED).body(new RegisterDealerResponse(DealerResponse.from(saved), token));
    }

    @GetMapping("/{id}")
    public DealerResponse get(@PathVariable Long id) {
        return dealerRepository.findById(id)
                .map(DealerResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dealer not found"));
    }

    public record RegisterDealerRequest(
            @NotBlank String name,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8) String password,
            @NotBlank String phone,
            @NotBlank String city
    ) {
    }

    public record RegisterDealerResponse(DealerResponse dealer, String token) {
    }
}
