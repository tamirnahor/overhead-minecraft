package com.englishroom.overhead.chatbot;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.chatbot.gui.ChatbotGuiManager;
import com.englishroom.overhead.chatbot.listener.ChatbotListener;
import com.englishroom.overhead.chatbot.model.ChatbotConfig;
import com.englishroom.overhead.chatbot.repository.ChatbotPlayerStateRepository;
import com.englishroom.overhead.chatbot.repository.ChatbotRepository;
import com.englishroom.overhead.chatbot.service.ChatbotService;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.bookinput.BookInputManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Main manager for the chatbot system.
 * Coordinates repositories, service, GUI manager, and listeners.
 */
public class ChatbotManager {
    private static final ZoneId IST_ZONE = ZoneId.of("Asia/Jerusalem");
    private static final int RESET_HOUR = 6; // 6am IST

    private final Plugin plugin;
    private final OverheadCursorPlugin overheadPlugin;
    private final Logger logger;

    private ChatbotRepository chatbotRepository;
    private ChatbotPlayerStateRepository playerStateRepository;
    private ChatbotService chatbotService;
    private ChatbotGuiManager guiManager;
    private ChatbotListener listener;
    private BookInputManager bookInputManager;
    private BukkitTask dailyResetTask;

    public ChatbotManager(Plugin plugin, OverheadCursorPlugin overheadPlugin) {
        this.plugin = plugin;
        this.overheadPlugin = overheadPlugin;
        this.logger = plugin.getLogger();
    }

    /**
     * Initialize the chatbot system.
     */
    public void initialize() {
        // Initialize repositories
        chatbotRepository = new ChatbotRepository(plugin);
        chatbotRepository.load();

        playerStateRepository = new ChatbotPlayerStateRepository(plugin);
        playerStateRepository.load();

        // Initialize Book Input Manager for Writable Book GUI text input
        bookInputManager = new BookInputManager(plugin);

        // Initialize service with Book Input Manager
        chatbotService = new ChatbotService(plugin, overheadPlugin, chatbotRepository, playerStateRepository, bookInputManager);

        // Initialize GUI manager
        guiManager = new ChatbotGuiManager();

        // Initialize and register listener
        listener = new ChatbotListener(plugin, chatbotService);
        Bukkit.getPluginManager().registerEvents(listener, plugin);

        // Schedule daily reset task
        scheduleDailyReset();

        logger.info("Chatbot system initialized with " + chatbotRepository.getAllChatIds().size() + " chatbot(s) - Book GUI enabled");
    }

    /**
     * Set the lesson service for teacher notifications.
     */
    public void setLessonService(LessonService lessonService) {
        if (chatbotService != null) {
            chatbotService.setLessonService(lessonService);
        }
    }

    /**
     * Schedule the daily reset task at 6am IST.
     */
    private void scheduleDailyReset() {
        // Calculate ticks until next 6am IST
        long ticksUntilReset = calculateTicksUntilNextReset();

        // Schedule the first reset
        dailyResetTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            performDailyReset();
            // Schedule subsequent resets every 24 hours
            dailyResetTask = Bukkit.getScheduler().runTaskTimer(plugin, this::performDailyReset, 
                    20L * 60 * 60 * 24, // 24 hours in ticks
                    20L * 60 * 60 * 24);
        }, ticksUntilReset);

        logger.info("Scheduled chatbot daily reset task (next reset in " + (ticksUntilReset / 20 / 60) + " minutes)");
    }

    /**
     * Calculate ticks until the next 6am IST.
     */
    private long calculateTicksUntilNextReset() {
        ZonedDateTime now = ZonedDateTime.now(IST_ZONE);
        ZonedDateTime nextReset = now.toLocalDate().atTime(RESET_HOUR, 0).atZone(IST_ZONE);

        // If we're past 6am today, schedule for tomorrow
        if (now.isAfter(nextReset)) {
            nextReset = nextReset.plusDays(1);
        }

        long secondsUntilReset = Duration.between(now, nextReset).getSeconds();
        return secondsUntilReset * 20L; // Convert to ticks
    }

    /**
     * Perform the daily reset.
     */
    private void performDailyReset() {
        logger.info("Performing chatbot daily reset (6am IST)");
        chatbotService.performDailyCleanup();
    }

    /**
     * Shutdown the chatbot system.
     */
    public void shutdown() {
        if (dailyResetTask != null) {
            dailyResetTask.cancel();
            dailyResetTask = null;
        }
        if (bookInputManager != null) {
            bookInputManager.shutdown();
        }
    }

    /**
     * Reload chatbot configurations.
     */
    public void reload() {
        chatbotRepository.reload();
        logger.info("Reloaded " + chatbotRepository.getAllChatIds().size() + " chatbot(s)");
    }

    // ==================== Command Handler Methods ====================

    /**
     * Handle the /overhead chatbot <chat_id> <player> command.
     */
    public void handleChatbotCommand(Player sender, String chatId, String playerName) {
        Player target = Bukkit.getPlayerExact(playerName);
        if (target == null) {
            sender.sendMessage("§c" + "שחקן '" + playerName + "' לא נמצא או לא מחובר.");
            return;
        }

        // Check if chatbot exists
        Optional<ChatbotConfig> configOpt = chatbotService.getChatbotConfig(chatId);
        if (configOpt.isEmpty()) {
            sender.sendMessage("§c" + "שיחת בוט '" + chatId + "' לא נמצאה.");
            sender.sendMessage("§7" + "שיחות בוט זמינות: " + String.join(", ", getAllChatIds()));
            return;
        }

        // Start the chatbot for the target player
        String error = chatbotService.startChatbot(target, chatId);
        if (error != null) {
            sender.sendMessage("§c" + error);
            return;
        }

        // Open the GUI for the target player
        ChatbotConfig config = configOpt.get();
        guiManager.openChatbotGui(target, config);

        if (!sender.equals(target)) {
            sender.sendMessage("§a" + "נפתחה שיחת בוט '" + config.getChatLabel() + "' עבור " + target.getName());
        }
    }

    /**
     * Handle the /overhead chatbotcancel command (from chat button).
     */
    public void handleChatbotCancelCommand(Player player) {
        chatbotService.cancelFromChat(player);
    }

    /**
     * Handle the /overhead releaseChatToPlayer <player> <chat_id> command.
     */
    public void handleReleaseChatCommand(Player sender, String playerName, String chatId) {
        // Find the target player (can be offline)
        Player onlineTarget = Bukkit.getPlayerExact(playerName);
        UUID targetId = null;

        if (onlineTarget != null) {
            targetId = onlineTarget.getUniqueId();
        } else {
            // Try to find by offline player
            @SuppressWarnings("deprecation")
            org.bukkit.OfflinePlayer offlineTarget = Bukkit.getOfflinePlayer(playerName);
            if (offlineTarget.hasPlayedBefore()) {
                targetId = offlineTarget.getUniqueId();
            }
        }

        if (targetId == null) {
            sender.sendMessage("§c" + "שחקן '" + playerName + "' לא נמצא.");
            return;
        }

        // Check if chatbot exists
        if (!chatbotRepository.chatbotExists(chatId)) {
            sender.sendMessage("§c" + "שיחת בוט '" + chatId + "' לא נמצאה.");
            return;
        }

        // Release the restriction
        chatbotService.releaseRestriction(targetId, chatId);
        sender.sendMessage("§a" + "שוחררה ההגבלה על שיחת '" + chatId + "' עבור " + playerName);

        // Notify the player if online
        if (onlineTarget != null) {
            onlineTarget.sendMessage("§a" + "ההגבלה על שיחת '" + chatId + "' שוחררה! תוכלו לנסות שוב.");
        }
    }

    /**
     * Get all available chatbot IDs (for tab completion).
     */
    public List<String> getAllChatIds() {
        return chatbotRepository.getAllChatIds();
    }

    /**
     * Check if a chatbot exists.
     */
    public boolean chatbotExists(String chatId) {
        return chatbotRepository.chatbotExists(chatId);
    }

    /**
     * Get the chatbot service (for external access if needed).
     */
    public ChatbotService getChatbotService() {
        return chatbotService;
    }
    
    /**
     * Get the BookInputManager for coordination with other systems.
     * This is used to prevent Book of Courage recreation during book input sessions.
     */
    public BookInputManager getBookInputManager() {
        return bookInputManager;
    }
}

