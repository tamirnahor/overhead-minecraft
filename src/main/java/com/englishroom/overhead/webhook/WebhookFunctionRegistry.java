package com.englishroom.overhead.webhook;

import com.englishroom.overhead.OverheadCursorPlugin;

import java.util.HashMap;
import java.util.Map;

/**
 * Registry for webhook functions.
 * Maps function names to their implementations.
 */
public class WebhookFunctionRegistry {
    
    private final OverheadCursorPlugin plugin;
    private final Map<String, WebhookFunction> functions = new HashMap<>();
    
    public WebhookFunctionRegistry(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Register a function.
     */
    public void register(WebhookFunction function) {
        functions.put(function.getName().toLowerCase(), function);
        plugin.getLogger().info("[Webhook] Registered function: " + function.getName());
    }
    
    /**
     * Check if a function is registered.
     */
    public boolean hasFunction(String name) {
        return functions.containsKey(name.toLowerCase());
    }
    
    /**
     * Execute a function by name.
     */
    public WebhookResponse execute(String functionName, WebhookPayload payload) {
        WebhookFunction function = functions.get(functionName.toLowerCase());
        
        if (function == null) {
            return WebhookResponse.notFound("Function '" + functionName + "' is not implemented");
        }
        
        try {
            return function.execute(payload);
        } catch (Exception e) {
            plugin.getLogger().severe("[Webhook] Error executing function '" + functionName + "': " + e.getMessage());
            e.printStackTrace();
            return WebhookResponse.serverError("Error executing function: " + e.getMessage());
        }
    }
    
    /**
     * Get the number of registered functions.
     */
    public int size() {
        return functions.size();
    }
}

