package com.englishroom.overhead.webhook.functions;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.webhook.*;
import com.google.gson.JsonObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Webhook function for completing courage quests from external sources.
 * This marks a quest as complete and queues the reward for the player to claim.
 */
public class CourageQuestCompletedFunction implements WebhookFunction {
    
    private final OverheadCursorPlugin plugin;
    private final ExternalQuestManager externalQuestManager;
    
    public CourageQuestCompletedFunction(OverheadCursorPlugin plugin, ExternalQuestManager externalQuestManager) {
        this.plugin = plugin;
        this.externalQuestManager = externalQuestManager;
    }
    
    @Override
    public String getName() {
        return "courage_quest_completed";
    }
    
    @Override
    public WebhookResponse execute(WebhookPayload payload) {
        UUID playerUuid = payload.getPlayerUuid();
        String questId = payload.getQuestId();
        
        // Validate quest_id
        if (questId == null || questId.isEmpty()) {
            return WebhookResponse.badRequest("Missing required field: quest_id");
        }
        
        // Check if player exists in system
        String overheadName = plugin.getStoredText(playerUuid);
        if (overheadName == null) {
            return WebhookResponse.notFound("Player not found in system: " + playerUuid);
        }
        
        // Check if quest already completed (one-time only)
        if (externalQuestManager.hasCompletedQuest(playerUuid, questId)) {
            return WebhookResponse.badRequest("Quest '" + questId + "' has already been completed by this player");
        }
        
        // Get reward details
        String questLabel = payload.getQuestLabel();
        String questDescription = payload.getQuestDescription();
        String questItem = payload.getQuestItem();
        String rewardStyle = payload.getRewardStyle();
        List<WebhookPayload.RewardItem> rewardItems = payload.getRewardItems();
        String message = payload.getMessage();
        List<String> rewardLocations = payload.getRewardLocations();
        
        // Create pending reward
        ExternalQuestManager.PendingReward pendingReward = ExternalQuestManager.PendingReward.create(
                questId,
                questLabel,
                questDescription,
                questItem,
                rewardItems,
                message,
                rewardStyle != null ? rewardStyle : "instant",
                rewardLocations
        );
        
        // Add to pending rewards (will be claimed via Book of Courage)
        externalQuestManager.addPendingReward(playerUuid, pendingReward);
        
        // Check if player is online and notify them
        Player player = Bukkit.getPlayer(playerUuid);
        boolean playerOnline = player != null && player.isOnline();
        
        if (playerOnline) {
            // Schedule notification on main thread
            Bukkit.getScheduler().runTask(plugin, () -> {
                notifyPlayer(player, questId, message);
            });
        }
        
        // Build response
        JsonObject data = new JsonObject();
        data.addProperty("uuid", playerUuid.toString());
        data.addProperty("function", getName());
        data.addProperty("quest_id", questId);
        data.addProperty("reward_id", pendingReward.getRewardId());
        data.addProperty("player_online", playerOnline);
        data.addProperty("reward_queued", true);
        data.addProperty("claim_method", "book_of_courage");
        
        if (rewardItems != null) {
            data.addProperty("items_count", rewardItems.size());
            data.addProperty("total_cc", pendingReward.getTotalCC());
        }
        
        return WebhookResponse.success("Quest completed, reward queued for player to claim", data);
    }
    
    /**
     * Notify the player that they have a new reward to claim.
     */
    private void notifyPlayer(Player player, String questId, String customMessage) {
        // Show title
        Title title = Title.title(
                Component.text("אתגר הושלם!")
                        .color(NamedTextColor.GOLD)
                        .decoration(TextDecoration.BOLD, true),
                Component.text("יש לך פרס ממתין בספר האומץ")
                        .color(NamedTextColor.YELLOW),
                Title.Times.times(
                        Duration.ofMillis(500),
                        Duration.ofSeconds(3),
                        Duration.ofMillis(500)
                )
        );
        player.showTitle(title);
        
        // Send chat message
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text("═══════════════════════════════════════")
                .color(NamedTextColor.GOLD));
        player.sendMessage(Component.text("  ✨ אתגר הושלם! ✨")
                .color(NamedTextColor.GREEN)
                .decoration(TextDecoration.BOLD, true));
        player.sendMessage(Component.empty());
        
        if (customMessage != null && !customMessage.isEmpty()) {
            player.sendMessage(Component.text("  " + customMessage)
                    .color(NamedTextColor.WHITE));
            player.sendMessage(Component.empty());
        }
        
        player.sendMessage(Component.text("  פתח את ספר האומץ כדי לקבל את הפרס שלך!")
                .color(NamedTextColor.AQUA));
        player.sendMessage(Component.text("═══════════════════════════════════════")
                .color(NamedTextColor.GOLD));
        player.sendMessage(Component.empty());
        
        // Play sounds
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
    }
}

