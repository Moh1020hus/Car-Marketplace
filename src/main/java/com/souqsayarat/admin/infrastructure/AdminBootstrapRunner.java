package com.souqsayarat.admin.infrastructure;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.application.DealerModerationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final DealerModerationService dealerModerationService;
    private final String bootstrapEmail;

    /**
     * Creates the idempotent administrator bootstrap runner.
     *
     * @param dealerModerationService dealer role-management service
     * @param bootstrapEmail configured existing account email, or blank to disable bootstrap
     */
    public AdminBootstrapRunner(
            DealerModerationService dealerModerationService,
            @Value("${admin.bootstrap-email:}") String bootstrapEmail) {
        this.dealerModerationService = dealerModerationService;
        this.bootstrapEmail = bootstrapEmail;
    }

    /**
     * Promotes the configured existing dealer account when bootstrap is enabled.
     *
     * @param arguments application startup arguments
     */
    @Override
    public void run(ApplicationArguments arguments) {
        if (bootstrapEmail == null || bootstrapEmail.isBlank()) {
            return;
        }
        Dealer admin = dealerModerationService.promoteAdminByEmail(bootstrapEmail.trim());
        log.info("Administrator bootstrap applied to dealer id {}", admin.getId());
    }
}
