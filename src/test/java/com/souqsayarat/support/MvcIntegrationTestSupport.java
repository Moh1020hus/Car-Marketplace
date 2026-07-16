package com.souqsayarat.support;

import com.souqsayarat.auth.infrastructure.security.JwtService;
import com.souqsayarat.dealer.Dealer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// The authentication rate-limit budget is raised because every MockMvc request shares one
// client key; suite-wide auth traffic would otherwise trip the 20-per-minute product default.
@SpringBootTest(properties = {
        "storage.s3.auto-create-bucket=false",
        "app.rate-limit.authentication-requests=1000"
})
@AutoConfigureMockMvc
@Transactional
public abstract class MvcIntegrationTestSupport {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    /**
     * Generates the Authorization header value for a persisted dealer.
     *
     * @param dealer authenticated dealer fixture
     * @return bearer authorization header value
     */
    protected String authorizationFor(Dealer dealer) {
        return "Bearer " + jwtService.generateToken(
                dealer.getId(), dealer.getEmail(), dealer.getRole());
    }
}
