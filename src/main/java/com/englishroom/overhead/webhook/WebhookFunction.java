package com.englishroom.overhead.webhook;

/**
 * Interface for webhook functions.
 */
public interface WebhookFunction {
    
    /**
     * Get the function name (used in payload's "function" field).
     */
    String getName();
    
    /**
     * Execute the function with the given payload.
     * @param payload The parsed webhook payload
     * @return The response to send back to the caller
     */
    WebhookResponse execute(WebhookPayload payload);
}

