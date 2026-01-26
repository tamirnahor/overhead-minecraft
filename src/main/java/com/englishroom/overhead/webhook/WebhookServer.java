package com.englishroom.overhead.webhook;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Manages the embedded HTTP server for receiving webhooks.
 */
public class WebhookServer {
    
    private final OverheadCursorPlugin plugin;
    private final WebhookConfig config;
    private final WebhookFunctionRegistry functionRegistry;
    
    private HttpServer server;
    private ExecutorService executor;
    private boolean running = false;
    
    public WebhookServer(OverheadCursorPlugin plugin, WebhookConfig config) {
        this.plugin = plugin;
        this.config = config;
        this.functionRegistry = new WebhookFunctionRegistry(plugin);
    }
    
    /**
     * Start the webhook server.
     */
    public void start() {
        if (running) {
            plugin.getLogger().warning("[Webhook] Server is already running");
            return;
        }
        
        if (!config.isEnabled()) {
            plugin.getLogger().info("[Webhook] Server is disabled in config");
            return;
        }
        
        try {
            // Create HTTP server
            server = HttpServer.create(new InetSocketAddress(config.getPort()), 0);
            
            // Create handler
            WebhookHandler handler = new WebhookHandler(plugin, config, functionRegistry);
            
            // Set up context for /api/webhook
            server.createContext("/api/webhook", handler);
            
            // Also handle root path for convenience
            server.createContext("/", exchange -> {
                String response = "{\"status\":\"ok\",\"service\":\"OverheadCursor Webhook Server\",\"endpoint\":\"/api/webhook\"}";
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, response.length());
                exchange.getResponseBody().write(response.getBytes());
                exchange.getResponseBody().close();
            });
            
            // Create executor with thread pool
            executor = Executors.newFixedThreadPool(5);
            server.setExecutor(executor);
            
            // Start the server
            server.start();
            running = true;
            
            plugin.getLogger().info("[Webhook] Server started on port " + config.getPort());
            plugin.getLogger().info("[Webhook] Endpoint: http://0.0.0.0:" + config.getPort() + "/api/webhook");
            plugin.getLogger().info("[Webhook] Registered " + functionRegistry.size() + " functions");
            
        } catch (IOException e) {
            plugin.getLogger().severe("[Webhook] Failed to start server: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Stop the webhook server.
     */
    public void stop() {
        if (!running) {
            return;
        }
        
        plugin.getLogger().info("[Webhook] Stopping server...");
        
        // Stop the HTTP server
        if (server != null) {
            server.stop(0);
            server = null;
        }
        
        // Shutdown executor
        if (executor != null) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
            }
            executor = null;
        }
        
        running = false;
        plugin.getLogger().info("[Webhook] Server stopped");
    }
    
    /**
     * Check if the server is running.
     */
    public boolean isRunning() {
        return running;
    }
    
    /**
     * Get the function registry.
     */
    public WebhookFunctionRegistry getFunctionRegistry() {
        return functionRegistry;
    }
    
    /**
     * Get the configuration.
     */
    public WebhookConfig getConfig() {
        return config;
    }
}

