package com.souqsayarat.auth.infrastructure.security;

import com.souqsayarat.auth.infrastructure.security.JwtService.JwtIdentity;
import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final DealerRepository dealerRepository;

    /**
     * Creates the request filter with JWT parsing and current account-state dependencies.
     *
     * @param jwtService JWT adapter used to validate tokens
     * @param dealerRepository repository used to reject banned or role-changed accounts
     */
    public JwtAuthenticationFilter(JwtService jwtService, DealerRepository dealerRepository) {
        this.jwtService = jwtService;
        this.dealerRepository = dealerRepository;
    }

    /**
     * Resolves a bearer token into a dealer principal and continues the servlet filter chain.
     *
     * @param request current HTTP request
     * @param response current HTTP response
     * @param chain remaining servlet filter chain
     * @throws ServletException when downstream servlet processing fails
     * @throws IOException when request or response processing fails
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length());
            Optional<JwtIdentity> identity = jwtService.parseIdentity(token);

            if (identity.isPresent() && SecurityContextHolder.getContext().getAuthentication() == null) {
                JwtIdentity tokenIdentity = identity.get();
                Dealer dealer = dealerRepository.findById(tokenIdentity.dealerId())
                        .filter(current -> current.getBannedAt() == null)
                        .filter(current -> current.getRole() == tokenIdentity.role())
                        .orElse(null);
                if (dealer != null) {
                    var authentication = new UsernamePasswordAuthenticationToken(
                            new DealerPrincipal(dealer.getId(), dealer.getRole()), null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + dealer.getRole().name())));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        }

        chain.doFilter(request, response);
    }
}
