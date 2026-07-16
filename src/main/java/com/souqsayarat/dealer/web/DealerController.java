package com.souqsayarat.dealer.web;

import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.dealer.application.DealerService;
import com.souqsayarat.dealer.application.DealerService.RegisterDealerCommand;
import com.souqsayarat.dealer.application.DealerService.RegisteredDealer;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dealers")
public class DealerController {

    private final DealerService dealerService;

    /**
     * Creates the dealer HTTP adapter.
     *
     * @param dealerService dealer account application service
     */
    public DealerController(DealerService dealerService) {
        this.dealerService = dealerService;
    }

    /**
     * Registers a local dealer account and returns the created profile and access token.
     *
     * @param request validated registration payload
     * @return HTTP 201 response containing the dealer and token
     */
    @PostMapping
    public ResponseEntity<RegisterDealerResponse> register(@Valid @RequestBody RegisterDealerRequest request) {
        RegisteredDealer registered = dealerService.register(new RegisterDealerCommand(
                request.name(), request.email(), request.password(), request.phone(), request.city()));
        RegisterDealerResponse response = new RegisterDealerResponse(
                DealerResponse.from(registered.dealer()), registered.token());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Returns a public dealer profile by identifier.
     *
     * @param id dealer identifier
     * @return dealer response
     */
    @GetMapping("/{id}")
    public PublicDealerResponse get(@PathVariable Long id) {
        return PublicDealerResponse.from(dealerService.get(id));
    }

    /**
     * Returns the complete private profile for the authenticated dealer.
     *
     * @param principal authenticated dealer principal
     * @return private dealer account response
     */
    @GetMapping("/me")
    public DealerResponse me(@AuthenticationPrincipal DealerPrincipal principal) {
        return DealerResponse.from(dealerService.get(principal.dealerId()));
    }

    /**
     * Updates phone and city for the currently authenticated dealer.
     *
     * @param principal authenticated dealer principal
     * @param request validated profile payload
     * @return updated dealer response
     */
    @PutMapping("/me")
    public DealerResponse updateProfile(@AuthenticationPrincipal DealerPrincipal principal,
                                        @Valid @RequestBody UpdateDealerProfileRequest request) {
        return DealerResponse.from(dealerService.updateProfile(
                principal.dealerId(), request.phone(), request.city()));
    }
}
