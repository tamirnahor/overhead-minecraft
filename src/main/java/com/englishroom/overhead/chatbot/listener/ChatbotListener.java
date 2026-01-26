package com.englishroom.overhead.chatbot.listener;

import com.englishroom.overhead.chatbot.gui.ChatbotGuiManager;
import com.englishroom.overhead.chatbot.model.ChatbotAnswer;
import com.englishroom.overhead.chatbot.model.ChatbotConfig;
import com.englishroom.overhead.chatbot.service.ChatbotService;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.Optional;
import java.util.UUID;

/**
 * Listener for chatbot GUI interactions and chat input.
 */
public class ChatbotListener implements Listener {

    private final Plugin plugin;
    private final ChatbotService chatbotService;

    public ChatbotListener(Plugin plugin, ChatbotService chatbotService) {
        this.plugin = plugin;
        this.chatbotService = chatbotService;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory inventory = event.getInventory();

        // Check if this is a chatbot GUI
        if (!ChatbotGuiManager.isChatbotGui(inventory)) {
            return;
        }

        // Cancel the event to prevent item movement
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        int slot = event.getRawSlot();

        // Ignore clicks outside the GUI
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }

        ItemStack clickedItem = event.getCurrentItem();
        if (clickedItem == null || clickedItem.getType() == Material.AIR) {
            return;
        }

        // Ignore filler items (glass panes)
        if (clickedItem.getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }

        String chatId = ChatbotGuiManager.getChatIdFromGui(inventory);
        if (chatId == null) {
            return;
        }

        // Handle book click (just info, no action)
        if (ChatbotGuiManager.isBookSlot(slot)) {
            // Book is just for information, no action needed
            return;
        }

        // Handle cancel click
        if (ChatbotGuiManager.isCancelSlot(slot)) {
            player.closeInventory();
            chatbotService.cancelFromGui(player);
            return;
        }

        // Handle answer click
        if (ChatbotGuiManager.isAnswerSlot(slot)) {
            handleAnswerClick(player, chatId, clickedItem);
        }
    }

    /**
     * Handle clicking on an answer item.
     */
    private void handleAnswerClick(Player player, String chatId, ItemStack clickedItem) {
        Optional<ChatbotConfig> configOpt = chatbotService.getChatbotConfig(chatId);
        if (configOpt.isEmpty()) {
            return;
        }

        ChatbotConfig config = configOpt.get();

        // Get the answer label from the item display name
        String answerLabel = getItemDisplayName(clickedItem);
        if (answerLabel == null || answerLabel.isEmpty()) {
            return;
        }

        // Find the matching answer
        ChatbotAnswer answer = config.findAnswerByLabel(answerLabel);
        if (answer == null) {
            // Try to find by checking all answers
            for (ChatbotAnswer a : config.getAnswers()) {
                if (answerLabel.contains(a.getLabel()) || a.getLabel().contains(answerLabel)) {
                    answer = a;
                    break;
                }
            }
        }

        if (answer == null) {
            plugin.getLogger().warning("Could not find answer for label: " + answerLabel);
            return;
        }

        // Handle the answer selection
        chatbotService.handleAnswerSelected(player, answer);
    }

    /**
     * Get the display name from an item.
     */
    private String getItemDisplayName(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) {
            return null;
        }

        return PlainTextComponentSerializer.plainText().serialize(meta.displayName());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClose(InventoryCloseEvent event) {
        Inventory inventory = event.getInventory();

        // Check if this is a chatbot GUI
        if (!ChatbotGuiManager.isChatbotGui(inventory)) {
            return;
        }

        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }

        UUID playerId = player.getUniqueId();

        // If player hasn't selected an answer yet, cancel the session without freezing
        if (chatbotService.hasActiveSession(playerId) && !chatbotService.isAwaitingChatResponse(playerId)) {
            // Player closed GUI before selecting an answer - cancel without freeze
            chatbotService.cancelFromGui(player);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();

        // Check if player is awaiting a chatbot response
        if (!chatbotService.isAwaitingChatResponse(playerId)) {
            return;
        }

        // Cancel the chat message (don't broadcast it)
        event.setCancelled(true);

        String message = event.getMessage().trim();

        // Handle on main thread
        org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
            chatbotService.handleChatResponse(player, message);
        });
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        chatbotService.handlePlayerQuit(player.getUniqueId());
    }
}

