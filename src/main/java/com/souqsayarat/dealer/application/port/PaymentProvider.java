package com.souqsayarat.dealer.application.port;

/**
 * Outbound port for confirming a subscription payment with an external payment rail.
 *
 * <p><strong>Intentionally unimplemented.</strong> Payments in this market are manual
 * (cash, hawala, mobile-wallet transfer confirmed by an administrator), so no adapter
 * exists yet. When a Syria-viable provider becomes available (e.g. a wallet merchant
 * API), it plugs in as a new adapter behind this port without redesigning the
 * subscription flow: the adapter confirms the reference and the caller invokes
 * {@code SubscriptionService.updateSubscription} exactly as the admin endpoint does today.</p>
 */
public interface PaymentProvider {

    /**
     * Confirms that a payment identified by an application-issued reference was received.
     *
     * @param reference unique payment reference issued to the paying dealer
     * @return {@code true} when the provider recognizes the reference as paid
     */
    boolean confirmPayment(String reference);
}
