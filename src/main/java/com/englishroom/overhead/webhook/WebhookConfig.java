package com.englishroom.overhead.webhook;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Configuration holder for the webhook system.
 */
public class WebhookConfig {
    
    private boolean enabled;
    private int port;
    private String secretKey;
    private Set<String> allowedFunctions;
    private Set<String> allowedIps;
    
    // Rate limiting
    private boolean rateLimitEnabled;
    private int maxRequestsPerMinute;
    private int maxRequestsPerIpPerMinute;
    
    // RTP settings for students world
    private String rtpWorld;
    private int rtpCenterX;
    private int rtpCenterZ;
    private int rtpRadius;
    private int rtpMinY;
    private int rtpMaxY;
    
    // Chest settings
    private int chestTimeoutSeconds;
    
    public WebhookConfig() {
        // Defaults
        this.enabled = false;
        this.port = 25811;
        this.secretKey = "CHANGE_ME_TO_A_SECURE_RANDOM_KEY";
        this.allowedFunctions = new HashSet<>();
        this.allowedIps = new HashSet<>();
        this.rateLimitEnabled = true;
        this.maxRequestsPerMinute = 60;
        this.maxRequestsPerIpPerMinute = 30;
        this.rtpWorld = "students";
        this.rtpCenterX = 0;
        this.rtpCenterZ = 0;
        this.rtpRadius = 500;
        this.rtpMinY = 64;
        this.rtpMaxY = 100;
        this.chestTimeoutSeconds = 60;
        
        // Default allowed functions
        allowedFunctions.add("courage_quest_completed");
        allowedFunctions.add("give_coins");
        allowedFunctions.add("send_message");
        allowedFunctions.add("send_title");
        allowedFunctions.add("set_player_data");
        allowedFunctions.add("ping");
    }
    
    /**
     * Load configuration from a ConfigurationSection.
     */
    public void load(ConfigurationSection section) {
        if (section == null) {
            return;
        }
        
        this.enabled = section.getBoolean("enabled", false);
        this.port = section.getInt("port", 25811);
        this.secretKey = section.getString("secret_key", "CHANGE_ME_TO_A_SECURE_RANDOM_KEY");
        
        // Allowed functions
        List<String> functions = section.getStringList("allowed_functions");
        if (!functions.isEmpty()) {
            this.allowedFunctions = new HashSet<>(functions);
        }
        
        // Allowed IPs (empty = allow all)
        List<String> ips = section.getStringList("allowed_ips");
        this.allowedIps = new HashSet<>(ips);
        
        // Rate limiting
        ConfigurationSection rateLimit = section.getConfigurationSection("rate_limit");
        if (rateLimit != null) {
            this.rateLimitEnabled = rateLimit.getBoolean("enabled", true);
            this.maxRequestsPerMinute = rateLimit.getInt("max_requests_per_minute", 60);
            this.maxRequestsPerIpPerMinute = rateLimit.getInt("max_requests_per_ip_per_minute", 30);
        }
        
        // RTP settings
        ConfigurationSection rtp = section.getConfigurationSection("rtp");
        if (rtp != null) {
            this.rtpWorld = rtp.getString("world", "students");
            this.rtpCenterX = rtp.getInt("center_x", 0);
            this.rtpCenterZ = rtp.getInt("center_z", 0);
            this.rtpRadius = rtp.getInt("radius", 500);
            this.rtpMinY = rtp.getInt("min_y", 64);
            this.rtpMaxY = rtp.getInt("max_y", 100);
        }
        
        // Chest settings
        ConfigurationSection chest = section.getConfigurationSection("chest");
        if (chest != null) {
            this.chestTimeoutSeconds = chest.getInt("timeout_seconds", 60);
        }
    }
    
    /**
     * Generate default configuration values for saving.
     */
    public void saveDefaults(ConfigurationSection section) {
        if (section == null) {
            return;
        }
        
        section.set("enabled", enabled);
        section.set("port", port);
        section.set("secret_key", secretKey);
        section.set("allowed_functions", new ArrayList<>(allowedFunctions));
        section.set("allowed_ips", new ArrayList<>(allowedIps));
        
        section.set("rate_limit.enabled", rateLimitEnabled);
        section.set("rate_limit.max_requests_per_minute", maxRequestsPerMinute);
        section.set("rate_limit.max_requests_per_ip_per_minute", maxRequestsPerIpPerMinute);
        
        section.set("rtp.world", rtpWorld);
        section.set("rtp.center_x", rtpCenterX);
        section.set("rtp.center_z", rtpCenterZ);
        section.set("rtp.radius", rtpRadius);
        section.set("rtp.min_y", rtpMinY);
        section.set("rtp.max_y", rtpMaxY);
        
        section.set("chest.timeout_seconds", chestTimeoutSeconds);
    }
    
    // Getters
    
    public boolean isEnabled() {
        return enabled;
    }
    
    public int getPort() {
        return port;
    }
    
    public String getSecretKey() {
        return secretKey;
    }
    
    public Set<String> getAllowedFunctions() {
        return allowedFunctions;
    }
    
    public boolean isFunctionAllowed(String function) {
        return allowedFunctions.contains(function);
    }
    
    public Set<String> getAllowedIps() {
        return allowedIps;
    }
    
    public boolean isIpAllowed(String ip) {
        if (allowedIps.isEmpty()) {
            return true; // Empty list = allow all
        }
        return allowedIps.contains(ip);
    }
    
    public boolean isRateLimitEnabled() {
        return rateLimitEnabled;
    }
    
    public int getMaxRequestsPerMinute() {
        return maxRequestsPerMinute;
    }
    
    public int getMaxRequestsPerIpPerMinute() {
        return maxRequestsPerIpPerMinute;
    }
    
    public String getRtpWorld() {
        return rtpWorld;
    }
    
    public int getRtpCenterX() {
        return rtpCenterX;
    }
    
    public int getRtpCenterZ() {
        return rtpCenterZ;
    }
    
    public int getRtpRadius() {
        return rtpRadius;
    }
    
    public int getRtpMinY() {
        return rtpMinY;
    }
    
    public int getRtpMaxY() {
        return rtpMaxY;
    }
    
    public int getChestTimeoutSeconds() {
        return chestTimeoutSeconds;
    }
}

