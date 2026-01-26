package com.englishroom.overhead.webhook.functions;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.webhook.WebhookFunction;
import com.englishroom.overhead.webhook.WebhookPayload;
import com.englishroom.overhead.webhook.WebhookResponse;
import com.google.gson.JsonObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.UUID;

/**
 * Webhook function for sending messages to players.
 * Supports chat, actionbar, and title messages.
 */
public class SendMessageFunction implements WebhookFunction {
    
    private final OverheadCursorPlugin plugin;
    
    public SendMessageFunction(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public String getName() {
        return "send_message";
    }
    
    @Override
    public WebhookResponse execute(WebhookPayload payload) {
        UUID playerUuid = payload.getPlayerUuid();
        String message = payload.getMessage();
        String type = payload.getType();
        
        // Validate message
        if (message == null || message.isEmpty()) {
            return WebhookResponse.badRequest("Missing required field: message");
        }
        
        // Default type is chat
        if (type == null || type.isEmpty()) {
            type = "chat";
        }
        
        // Check if player is online
        Player player = Bukkit.getPlayer(playerUuid);
        if (player == null || !player.isOnline()) {
            return WebhookResponse.notFound("Player is not online: " + playerUuid);
        }
        
        // Parse legacy color codes (& -> §)
        Component messageComponent = LegacyComponentSerializer.legacyAmpersand().deserialize(message);
        
        // Send message on main thread
        final String messageType = type.toLowerCase();
        Bukkit.getScheduler().runTask(plugin, () -> {
            switch (messageType) {
                case "actionbar":
                    player.sendActionBar(messageComponent);
                    break;
                    
                case "title":
                    // Use the message as subtitle, with a generic title
                    Title title = Title.title(
                            Component.text("📨")
                                    .color(NamedTextColor.GOLD),
                            messageComponent,
                            Title.Times.times(
                                    Duration.ofMillis(500),
                                    Duration.ofSeconds(3),
                                    Duration.ofMillis(500)
                            )
                    );
                    player.showTitle(title);
                    break;
                    
                case "chat":
                default:
                    player.sendMessage(messageComponent);
                    break;
            }
        });
        
        // Build response
        JsonObject data = new JsonObject();
        data.addProperty("uuid", playerUuid.toString());
        data.addProperty("function", getName());
        data.addProperty("type", messageType);
        data.addProperty("message_sent", true);
        
        return WebhookResponse.success("Message sent via " + messageType, data);
    }
}

