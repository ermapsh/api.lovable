package com.ermapsh.lovable.account_service.controller;

import com.ermapsh.lovable.account_service.dto.subscription.*;
import com.ermapsh.lovable.account_service.service.PaymentProcessor;
import com.ermapsh.lovable.account_service.service.SubscriptionService;
import com.ermapsh.lovable.common_lib.dto.res.ApiResponse;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Slf4j
public class BillingController {

    private final SubscriptionService subscriptionService;
    private final PaymentProcessor paymentProcessor;

    @Value("${stripe.webhook.secret}")
    private String webhookSecret;

    @GetMapping("/api/me/subscription")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> getMySubscription() {
        return ApiResponse.ok(
                "Subscription fetched successfully",
                subscriptionService.getCurrentSubscription()
        );
    }

    @PostMapping("/api/payments/checkout")
    public ResponseEntity<ApiResponse<CheckoutResponse>> createCheckoutResponse(
            @RequestBody CheckoutRequest request
    ) {
        return ApiResponse.ok(
                "Checkout session created successfully",
                paymentProcessor.createCheckoutSessionUrl(request)
        );
    }

    @PostMapping("/api/payments/portal")
    public ResponseEntity<ApiResponse<PortalResponse>> openCustomerPortal() {
        return ApiResponse.ok(
                "Customer portal created successfully",
                paymentProcessor.openCustomerPortal()
        );
    }

    @PostMapping("/webhooks/payment")
    public ResponseEntity<ApiResponse<Void>> handlePaymentWebhooks(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader
    ) {
        try {
            Event event = Webhook.constructEvent(
                    payload,
                    sigHeader,
                    webhookSecret
            );

            EventDataObjectDeserializer deserializer =
                    event.getDataObjectDeserializer();

            StripeObject stripeObject;

            if (deserializer.getObject().isPresent()) {
                stripeObject = deserializer.getObject().get();
            } else {
                stripeObject = deserializer.deserializeUnsafe();

                if (stripeObject == null) {
                    log.warn(
                            "Failed to deserialize webhook object for event: {}",
                            event.getType()
                    );

                    return ApiResponse.error(
                            HttpStatus.INTERNAL_SERVER_ERROR,
                            "Webhook deserialization failed",
                            "Unable to deserialize Stripe event object"
                    );
                }
            }

            Map<String, String> metadata = new HashMap<>();

            if (stripeObject instanceof Session session
                    && session.getMetadata() != null) {
                metadata = session.getMetadata();
            }

            paymentProcessor.handleWebhookEvent(
                    event.getType(),
                    stripeObject,
                    metadata
            );

            return ApiResponse.ok(
                    "Webhook processed successfully",
                    null
            );

        } catch (SignatureVerificationException e) {
            log.warn("Invalid Stripe webhook signature: {}", e.getMessage());

            return ApiResponse.error(
                    HttpStatus.BAD_REQUEST,
                    "Invalid webhook signature",
                    e.getMessage()
            );

        } catch (Exception e) {
            log.error("Stripe webhook processing failed", e);

            return ApiResponse.error(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Webhook processing failed",
                    "An unexpected error occurred"
            );
        }
    }
}