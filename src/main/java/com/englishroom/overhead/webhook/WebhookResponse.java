package com.englishroom.overhead.webhook;

import com.google.gson.JsonObject;

/**
 * Standard response format for webhook calls.
 */
public class WebhookResponse {
    
    private final boolean success;
    private final String error;
    private final String message;
    private final JsonObject data;
    private final int httpStatus;
    
    private WebhookResponse(boolean success, String error, String message, JsonObject data, int httpStatus) {
        this.success = success;
        this.error = error;
        this.message = message;
        this.data = data;
        this.httpStatus = httpStatus;
    }
    
    // Factory methods for common responses
    
    public static WebhookResponse success(String message) {
        return new WebhookResponse(true, null, message, null, 200);
    }
    
    public static WebhookResponse success(String message, JsonObject data) {
        return new WebhookResponse(true, null, message, data, 200);
    }
    
    public static WebhookResponse unauthorized(String message) {
        return new WebhookResponse(false, "unauthorized", message, null, 401);
    }
    
    public static WebhookResponse badRequest(String message) {
        return new WebhookResponse(false, "bad_request", message, null, 400);
    }
    
    public static WebhookResponse notFound(String message) {
        return new WebhookResponse(false, "not_found", message, null, 404);
    }
    
    public static WebhookResponse forbidden(String message) {
        return new WebhookResponse(false, "forbidden", message, null, 403);
    }
    
    public static WebhookResponse rateLimited(String message) {
        return new WebhookResponse(false, "rate_limited", message, null, 429);
    }
    
    public static WebhookResponse serverError(String message) {
        return new WebhookResponse(false, "server_error", message, null, 500);
    }
    
    // Getters
    
    public boolean isSuccess() {
        return success;
    }
    
    public String getError() {
        return error;
    }
    
    public String getMessage() {
        return message;
    }
    
    public JsonObject getData() {
        return data;
    }
    
    public int getHttpStatus() {
        return httpStatus;
    }
    
    /**
     * Convert to JSON string for HTTP response body.
     */
    public String toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("success", success);
        
        if (error != null) {
            json.addProperty("error", error);
        }
        
        if (message != null) {
            json.addProperty("message", message);
        }
        
        if (data != null) {
            json.add("data", data);
        }
        
        return json.toString();
    }
}

