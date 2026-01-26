package com.englishroom.overhead.webhook;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Handles incoming webhook HTTP requests.
 */
public class WebhookHandler implements HttpHandler {
    
    private final OverheadCursorPlugin plugin;
    private final WebhookConfig config;
    private final WebhookFunctionRegistry functionRegistry;
    
    // Rate limiting maps
    private final Map<String, RateLimitEntry> ipRateLimits = new ConcurrentHashMap<>();
    private final AtomicInteger globalRequestCount = new AtomicInteger(0);
    private long lastRateLimitReset = System.currentTimeMillis();
    
    public WebhookHandler(OverheadCursorPlugin plugin, WebhookConfig config, WebhookFunctionRegistry functionRegistry) {
        this.plugin = plugin;
        this.config = config;
        this.functionRegistry = functionRegistry;
    }
    
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String response;
        int statusCode;
        
        try {
            // Only accept POST requests
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                WebhookResponse resp = WebhookResponse.badRequest("Only POST method is allowed");
                sendResponse(exchange, resp);
                return;
            }
            
            // Get client IP
            String clientIp = getClientIp(exchange);
            
            // Check IP whitelist
            if (!config.isIpAllowed(clientIp)) {
                plugin.getLogger().warning("[Webhook] Blocked request from non-whitelisted IP: " + clientIp);
                WebhookResponse resp = WebhookResponse.forbidden("IP not in whitelist");
                sendResponse(exchange, resp);
                return;
            }
            
            // Check rate limiting
            if (config.isRateLimitEnabled() && isRateLimited(clientIp)) {
                plugin.getLogger().warning("[Webhook] Rate limited request from: " + clientIp);
                WebhookResponse resp = WebhookResponse.rateLimited("Too many requests. Try again later.");
                sendResponse(exchange, resp);
                return;
            }
            
            // Validate authorization
            String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
            if (!validateAuth(authHeader)) {
                plugin.getLogger().warning("[Webhook] Unauthorized request from: " + clientIp);
                WebhookResponse resp = WebhookResponse.unauthorized("Invalid or missing authorization token");
                sendResponse(exchange, resp);
                return;
            }
            
            // Read request body
            String requestBody = readRequestBody(exchange);
            
            // Parse payload
            WebhookPayload payload;
            try {
                payload = new WebhookPayload(requestBody);
            } catch (IllegalArgumentException e) {
                WebhookResponse resp = WebhookResponse.badRequest(e.getMessage());
                sendResponse(exchange, resp);
                return;
            }
            
            // Check if function is allowed
            String function = payload.getFunction();
            if (!config.isFunctionAllowed(function)) {
                plugin.getLogger().warning("[Webhook] Blocked function '" + function + "' from: " + clientIp);
                WebhookResponse resp = WebhookResponse.forbidden("Function '" + function + "' is not allowed");
                sendResponse(exchange, resp);
                return;
            }
            
            // Handle ping function
            if ("ping".equalsIgnoreCase(function)) {
                JsonObject data = new JsonObject();
                data.addProperty("pong", true);
                data.addProperty("server_time", System.currentTimeMillis());
                WebhookResponse resp = WebhookResponse.success("pong", data);
                sendResponse(exchange, resp);
                return;
            }
            
            // Execute the function
            WebhookResponse resp = functionRegistry.execute(function, payload);
            
            // Log successful request
            plugin.getLogger().info("[Webhook] Processed '" + function + "' for player " + payload.getPlayerUuid() + " from " + clientIp);
            
            sendResponse(exchange, resp);
            
        } catch (Exception e) {
            plugin.getLogger().severe("[Webhook] Error processing request: " + e.getMessage());
            e.printStackTrace();
            WebhookResponse resp = WebhookResponse.serverError("Internal server error: " + e.getMessage());
            sendResponse(exchange, resp);
        }
    }
    
    private void sendResponse(HttpExchange exchange, WebhookResponse response) throws IOException {
        String jsonResponse = response.toJson();
        byte[] responseBytes = jsonResponse.getBytes(StandardCharsets.UTF_8);
        
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(response.getHttpStatus(), responseBytes.length);
        
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(responseBytes);
        }
    }
    
    private String readRequestBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
    
    private String getClientIp(HttpExchange exchange) {
        // Check for X-Forwarded-For header (if behind proxy)
        String forwarded = exchange.getRequestHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isEmpty()) {
            // Take the first IP in the list
            return forwarded.split(",")[0].trim();
        }
        
        // Fall back to direct connection
        return exchange.getRemoteAddress().getAddress().getHostAddress();
    }
    
    private boolean validateAuth(String authHeader) {
        if (authHeader == null || authHeader.isEmpty()) {
            return false;
        }
        
        // Expect "Bearer <token>"
        if (!authHeader.startsWith("Bearer ")) {
            return false;
        }
        
        String token = authHeader.substring("Bearer ".length()).trim();
        String expectedToken = config.getSecretKey();
        
        // Constant-time comparison to prevent timing attacks
        return constantTimeEquals(token, expectedToken);
    }
    
    /**
     * Constant-time string comparison to prevent timing attacks.
     */
    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        
        byte[] aBytes = a.getBytes(StandardCharsets.UTF_8);
        byte[] bBytes = b.getBytes(StandardCharsets.UTF_8);
        
        if (aBytes.length != bBytes.length) {
            return false;
        }
        
        int result = 0;
        for (int i = 0; i < aBytes.length; i++) {
            result |= aBytes[i] ^ bBytes[i];
        }
        
        return result == 0;
    }
    
    private boolean isRateLimited(String clientIp) {
        long now = System.currentTimeMillis();
        
        // Reset counters every minute
        if (now - lastRateLimitReset > 60_000) {
            ipRateLimits.clear();
            globalRequestCount.set(0);
            lastRateLimitReset = now;
        }
        
        // Check global rate limit
        int globalCount = globalRequestCount.incrementAndGet();
        if (globalCount > config.getMaxRequestsPerMinute()) {
            return true;
        }
        
        // Check per-IP rate limit
        RateLimitEntry entry = ipRateLimits.computeIfAbsent(clientIp, k -> new RateLimitEntry());
        int ipCount = entry.count.incrementAndGet();
        
        return ipCount > config.getMaxRequestsPerIpPerMinute();
    }
    
    private static class RateLimitEntry {
        final AtomicInteger count = new AtomicInteger(0);
    }
}

