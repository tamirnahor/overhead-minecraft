package com.englishroom.overhead.webhook.functions;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.webhook.WebhookFunction;
import com.englishroom.overhead.webhook.WebhookPayload;
import com.englishroom.overhead.webhook.WebhookResponse;
import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Webhook function for giving/removing Courage Coins.
 */
public class GiveCoinsFunction implements WebhookFunction {
    
    private final OverheadCursorPlugin plugin;
    
    public GiveCoinsFunction(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public String getName() {
        return "give_coins";
    }
    
    @Override
    public WebhookResponse execute(WebhookPayload payload) {
        UUID playerUuid = payload.getPlayerUuid();
        int amount = payload.getAmount();
        boolean notify = payload.isNotify();
        String reason = payload.getReason();
        
        // Validate amount
        if (amount == 0) {
            return WebhookResponse.badRequest("Amount must be non-zero");
        }
        
        // Check if player exists in system
        String overheadName = plugin.getStoredText(playerUuid);
        if (overheadName == null) {
            return WebhookResponse.notFound("Player not found in system: " + playerUuid);
        }
        
        // Get player name for the addCCToPlayer method
        String playerName = overheadName;
        Player onlinePlayer = Bukkit.getPlayer(playerUuid);
        if (onlinePlayer != null) {
            playerName = onlinePlayer.getName();
        }
        
        // Add coins on main thread
        final String finalPlayerName = playerName;
        Bukkit.getScheduler().runTask(plugin, () -> {
            plugin.addCCToPlayer(playerUuid, finalPlayerName, amount, notify);
        });
        
        // Get current CC (approximate - may be slightly off due to async)
        long currentCC = plugin.getStoredCC(playerUuid);
        long newCC = Math.max(0, currentCC + amount);
        
        // Build response
        JsonObject data = new JsonObject();
        data.addProperty("uuid", playerUuid.toString());
        data.addProperty("function", getName());
        data.addProperty("amount", amount);
        data.addProperty("previous_cc", currentCC);
        data.addProperty("new_cc", newCC);
        data.addProperty("player_online", onlinePlayer != null);
        if (reason != null) {
            data.addProperty("reason", reason);
        }
        
        String action = amount > 0 ? "Added" : "Removed";
        return WebhookResponse.success(action + " " + Math.abs(amount) + " CC", data);
    }
}

