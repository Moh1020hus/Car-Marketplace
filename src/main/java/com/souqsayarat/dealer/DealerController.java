package com.souqsayarat.dealer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/dealers")
public class DealerController {

    private final DealerRepository dealerRepository;

    public DealerController(DealerRepository dealerRepository) {
        this.dealerRepository = dealerRepository;
    }

    @PostMapping
    public ResponseEntity<Dealer> register(@Valid @RequestBody RegisterDealerRequest request) {
        Dealer dealer = new Dealer();
        dealer.setName(request.name());
        dealer.setPhone(request.phone());
        dealer.setCity(request.city());
        Dealer saved = dealerRepository.save(dealer);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/{id}")
    public Dealer get(@PathVariable Long id) {
        return dealerRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dealer not found"));
    }

    public record RegisterDealerRequest(
            @NotBlank String name,
            @NotBlank String phone,
            @NotBlank String city
    ) {
    }
}
