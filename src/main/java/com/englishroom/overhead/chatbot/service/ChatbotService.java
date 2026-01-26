package com.englishroom.overhead.chatbot.service;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.chatbot.model.ChatbotAnswer;
import com.englishroom.overhead.chatbot.model.ChatbotConfig;
import com.englishroom.overhead.chatbot.model.ChatbotSession;
import com.englishroom.overhead.chatbot.repository.ChatbotPlayerStateRepository;
import com.englishroom.overhead.chatbot.repository.ChatbotRepository;
import com.englishroom.overhead.group.GroupManager;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.bookinput.BookInputManager;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Service for managing chatbot interactions, sessions, and webhook communication.
 */
public class ChatbotService {
    private static final String WEBHOOK_URL = "https://hook.eu1.make.com/08qcmuflylzg2nhu912os8p8795whfqu";
    private static final int WEBHOOK_TIMEOUT_SECONDS = 60;

    private final Plugin plugin;
    private final OverheadCursorPlugin overheadPlugin;
    private final Logger logger;
    private final ChatbotRepository chatbotRepository;
    private final ChatbotPlayerStateRepository playerStateRepository;
    private final BookInputManager bookInputManager;
    private final HttpClient httpClient;
    private final Gson gson;

    // Active sessions: playerId -> session
    private final Map<UUID, ChatbotSession> activeSessions = new ConcurrentHashMap<>();
    
    // Loading progress tasks: playerId -> task (for cancellation when response arrives)
    private final Map<UUID, BukkitTask> loadingProgressTasks = new ConcurrentHashMap<>();

    // Reference to lesson service for teacher notifications (may be null)
    private LessonService lessonService;

    public ChatbotService(Plugin plugin, OverheadCursorPlugin overheadPlugin,
                          ChatbotRepository chatbotRepository,
                          ChatbotPlayerStateRepository playerStateRepository,
                          BookInputManager bookInputManager) {
        this.plugin = plugin;
        this.overheadPlugin = overheadPlugin;
        this.logger = plugin.getLogger();
        this.chatbotRepository = chatbotRepository;
        this.playerStateRepository = playerStateRepository;
        this.bookInputManager = bookInputManager;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.gson = new GsonBuilder().create();
    }

    public void setLessonService(LessonService lessonService) {
        this.lessonService = lessonService;
    }

    /**
     * Start a chatbot session for a player.
     * Returns error message if cannot start, null if successful.
     */
    public String startChatbot(Player player, String chatId) {
        UUID playerId = player.getUniqueId();

        // Check if player already has an active session
        if (activeSessions.containsKey(playerId)) {
            ChatbotSession existing = activeSessions.get(playerId);
            return "יש לך כבר שיחת בוט פעילה (" + existing.getChatId() + "). סיימו אותה קודם או בטלו.";
        }

        // Check if chatbot exists
        Optional<ChatbotConfig> configOpt = chatbotRepository.getChatbot(chatId);
        if (configOpt.isEmpty()) {
            return "שיחת בוט '" + chatId + "' לא נמצאה.";
        }

        ChatbotConfig config = configOpt.get();

        // Check if player can attempt this chatbot today
        if (playerStateRepository.hasCompletedToday(playerId, chatId)) {
            return "כבר השלמת את השיחה הזו היום! נסו שוב מחר אחרי 6 בבוקר.";
        }

        if (playerStateRepository.isFrozenToday(playerId, chatId)) {
            return "השיחה הזו מוקפאת עבורך היום. נסו שוב מחר אחרי 6 בבוקר.";
        }

        // Create new session
        ChatbotSession session = new ChatbotSession(playerId, chatId, config.getRetryCount());
        activeSessions.put(playerId, session);

        return null; // Success
    }

    /**
     * Handle player selecting an answer from the GUI.
     */
    public void handleAnswerSelected(Player player, ChatbotAnswer answer) {
        UUID playerId = player.getUniqueId();
        ChatbotSession session = activeSessions.get(playerId);

        if (session == null) {
            player.sendMessage(ChatColor.RED + "אין לך שיחת בוט פעילה.");
            return;
        }

        Optional<ChatbotConfig> configOpt = chatbotRepository.getChatbot(session.getChatId());
        if (configOpt.isEmpty()) {
            player.sendMessage(ChatColor.RED + "שגיאה: לא נמצאה תצורת השיחה.");
            cancelSession(playerId, false);
            return;
        }

        ChatbotConfig config = configOpt.get();

        // Store the selected answer
        session.setPickedAnswerId(answer.getAnswerId());
        session.setPickedAnswerLabel(answer.getLabel());
        
        // Mark as awaiting response BEFORE closing inventory
        // This prevents onInventoryClose from canceling the session
        session.setAwaitingChatResponse(true);

        // Close the inventory
        player.closeInventory();

        // Use Book GUI for text input
        if (bookInputManager != null && bookInputManager.isAvailable()) {
            openBookGuiForResponse(player, session, config, answer);
        } else {
            // Fallback to chat input
            openChatForResponse(player, session, config, answer);
        }
    }

    /**
     * Open Book GUI for player response.
     * Note: session.setAwaitingChatResponse(true) is already set in handleAnswerSelected
     * Shows "כתבו בספר!" title with the follow-up question as subtitle, with sound.
     */
    private void openBookGuiForResponse(Player player, ChatbotSession session, ChatbotConfig config, ChatbotAnswer answer) {
        UUID playerId = player.getUniqueId();

        // Show brief context in chat (the main prompt is shown as title/subtitle)
        player.sendMessage("");
        player.sendMessage(ChatColor.YELLOW + "בחרת: " + ChatColor.WHITE + answer.getLabel());
        player.sendMessage("");

        // Open the book GUI with a small delay to let the inventory close
        // Uses the follow-up question as subtitle in the title display
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            boolean opened = bookInputManager.openBookInputWithTitle(
                player, 
                "כתוב תשובה",           // Book item title
                "כתבו בספר!",            // Screen title
                config.getFollowUpQuestion(), // Screen subtitle (the question)
                (p, text) -> {
                    if (text == null || text.trim().isEmpty()) {
                        // Player submitted empty book - cancel without freeze
                        player.sendMessage(ChatColor.GRAY + "לא כתבת כלום. התשובה בוטלה.");
                        cancelFromGui(player);
                        return;
                    }

                    // Process the response
                    handleChatResponse(player, text.trim());
                }
            );

            if (!opened) {
                // Book GUI failed to open, fallback to chat
                logger.warning("Book GUI failed to open for " + player.getName() + ", falling back to chat");
                openChatForResponse(player, session, config, answer);
            }
        }, 5L); // 5 ticks delay (~250ms)
    }

    /**
     * Open chat input for player response (fallback).
     */
    private void openChatForResponse(Player player, ChatbotSession session, ChatbotConfig config, ChatbotAnswer answer) {
        session.setAwaitingChatResponse(true);

        player.sendMessage("");
        player.sendMessage(ChatColor.GOLD + "═══════════════════════════════");
        player.sendMessage(ChatColor.YELLOW + "התשובה שבחרת היא: " + ChatColor.WHITE + answer.getLabel());
        player.sendMessage("");
        player.sendMessage(ChatColor.AQUA + config.getFollowUpQuestion());
        player.sendMessage(ChatColor.GOLD + "═══════════════════════════════");
        player.sendMessage(ChatColor.GRAY + "כתבו את התשובה שלכם בצ'אט:");
        player.sendMessage("");

        // Show cancel button
        showCancelButton(player);
    }

    /**
     * Handle player typing a chat response.
     */
    public void handleChatResponse(Player player, String message) {
        UUID playerId = player.getUniqueId();
        ChatbotSession session = activeSessions.get(playerId);

        logger.info("[Chatbot] handleChatResponse called for " + player.getName() + 
                    ", message='" + message + "'" +
                    ", session=" + (session != null ? "found" : "null") +
                    ", awaitingResponse=" + (session != null ? session.isAwaitingChatResponse() : "N/A"));

        if (session == null) {
            logger.warning("[Chatbot] No session found for " + player.getName() + "!");
            return;
        }
        
        if (!session.isAwaitingChatResponse()) {
            logger.warning("[Chatbot] Session not awaiting response for " + player.getName() + "!");
            return;
        }

        Optional<ChatbotConfig> configOpt = chatbotRepository.getChatbot(session.getChatId());
        if (configOpt.isEmpty()) {
            player.sendMessage(ChatColor.RED + "שגיאה: לא נמצאה תצורת השיחה.");
            cancelSession(playerId, false);
            return;
        }

        ChatbotConfig config = configOpt.get();
        session.setAwaitingChatResponse(false);

        // Show initial loading title with sound
        showLoadingTitle(player, "שולח...", null);
        logger.info("[Chatbot] Sending webhook for " + player.getName());

        // Start progressive loading messages (will show additional messages if response takes long)
        startLoadingProgress(player);

        // Send to webhook
        sendWebhook(player, session, config, message);
    }
    
    /**
     * Show a loading title with sound.
     */
    private void showLoadingTitle(Player player, String title, String subtitle) {
        Title loadingTitle = Title.title(
            Component.text(title, NamedTextColor.YELLOW),
            subtitle != null ? Component.text(subtitle, NamedTextColor.GRAY) : Component.empty(),
            Title.Times.times(Duration.ofMillis(100), Duration.ofSeconds(2), Duration.ofMillis(200))
        );
        player.showTitle(loadingTitle);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 1.0f);
    }
    
    /**
     * Start progressive loading messages for longer wait times.
     * Shows different messages after certain intervals.
     */
    private void startLoadingProgress(Player player) {
        UUID playerId = player.getUniqueId();
        
        // Cancel any existing loading task
        cancelLoadingProgress(playerId);
        
        // Schedule progressive messages
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            private int tick = 0;
            
            @Override
            public void run() {
                if (!player.isOnline() || !activeSessions.containsKey(playerId)) {
                    cancelLoadingProgress(playerId);
                    return;
                }
                
                tick++;
                
                // After 3 seconds (60 ticks) - "מגיב..."
                if (tick == 60) {
                    Title title = Title.title(
                        Component.text("מגיב...", NamedTextColor.YELLOW),
                        Component.empty(),
                        Title.Times.times(Duration.ofMillis(100), Duration.ofSeconds(3), Duration.ofMillis(200))
                    );
                    player.showTitle(title);
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.4f, 1.2f);
                }
                // After 7 seconds (140 ticks) - "כבר מגיע..."
                else if (tick == 140) {
                    Title title = Title.title(
                        Component.text("כבר מגיע...", NamedTextColor.GOLD),
                        Component.empty(),
                        Title.Times.times(Duration.ofMillis(100), Duration.ofSeconds(3), Duration.ofMillis(200))
                    );
                    player.showTitle(title);
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.4f, 1.4f);
                }
                // After 12 seconds (240 ticks) - "עוד רגע..."
                else if (tick == 240) {
                    Title title = Title.title(
                        Component.text("עוד רגע...", NamedTextColor.GOLD),
                        Component.empty(),
                        Title.Times.times(Duration.ofMillis(100), Duration.ofSeconds(3), Duration.ofMillis(200))
                    );
                    player.showTitle(title);
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.4f, 1.5f);
                }
                // After 20 seconds (400 ticks) - "רק עוד קצת..."
                else if (tick == 400) {
                    Title title = Title.title(
                        Component.text("רק עוד קצת...", NamedTextColor.AQUA),
                        Component.empty(),
                        Title.Times.times(Duration.ofMillis(100), Duration.ofSeconds(4), Duration.ofMillis(200))
                    );
                    player.showTitle(title);
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.4f, 1.6f);
                }
            }
        }, 20L, 1L); // Start after 1 second, run every tick
        
        loadingProgressTasks.put(playerId, task);
    }
    
    /**
     * Cancel loading progress for a player.
     */
    private void cancelLoadingProgress(UUID playerId) {
        BukkitTask task = loadingProgressTasks.remove(playerId);
        if (task != null) {
            task.cancel();
        }
    }

    /**
     * Send data to the webhook and handle response.
     */
    private void sendWebhook(Player player, ChatbotSession session, ChatbotConfig config, String chatResponse) {
        UUID playerId = player.getUniqueId();

        // Build payload
        JsonObject payload = new JsonObject();

        // From file
        payload.addProperty("chat_id", config.getChatId());
        payload.addProperty("chat_label", config.getChatLabel());
        payload.addProperty("chat_description", config.getChatDescription());
        payload.addProperty("chat_prompt", config.getChatPrompt());

        // From player clicked in GUI
        payload.addProperty("player_picked_answer", session.getPickedAnswerLabel());

        // From player wrote in chat
        payload.addProperty("player_chat_response", chatResponse);

        // Player data
        payload.addProperty("player_UUID", playerId.toString());
        payload.addProperty("player_username", player.getName());

        String overheadName = overheadPlugin.getStoredText(playerId);
        payload.addProperty("player_overhead_name", overheadName != null ? ChatColor.stripColor(overheadName) : player.getName());

        String phone = overheadPlugin.getStoredPhone(playerId);
        payload.addProperty("player_phone", phone != null ? phone : "");

        // Player groups
        GroupManager groupManager = overheadPlugin.getGroupManager();
        List<String> groupNames = new ArrayList<>();
        if (groupManager != null) {
            groupNames = groupManager.getPlayerGroups(playerId).stream()
                    .map(GroupManager.GroupData::getGroupId)
                    .collect(Collectors.toList());
        }
        payload.addProperty("player_groups", String.join(",", groupNames));

        // Parent-configurable fields
        List<String> crucialCategories = overheadPlugin.getCrucialCategories(playerId);
        payload.addProperty("player_crucial_categories", String.join(",", crucialCategories));
        
        List<String> criticalAnxieties = overheadPlugin.getCriticalAnxieties(playerId);
        payload.addProperty("player_anxiety_to_avoid", String.join(",", criticalAnxieties));
        
        List<String> favoriteStuff = overheadPlugin.getFavoriteStuff(playerId);
        payload.addProperty("player_favorite_stuff", String.join(",", favoriteStuff));
        
        String mainDifficulties = overheadPlugin.getMainDifficulties(playerId);
        payload.addProperty("player_main_difficulties", mainDifficulties != null ? mainDifficulties : "");
        
        List<String> mainValues = overheadPlugin.getMainValues(playerId);
        payload.addProperty("player_main_values", String.join(",", mainValues));
        
        String selfTalkSentence = overheadPlugin.getSelfTalkSentence(playerId);
        payload.addProperty("player_self_talk_sentence", selfTalkSentence != null ? selfTalkSentence : "");

        // Conversation ID (for retries)
        if (session.getConversationId() != null && !session.getConversationId().isEmpty()) {
            payload.addProperty("conversation_id", session.getConversationId());
        }

        String jsonPayload = gson.toJson(payload);
        logger.info("Sending chatbot webhook for " + player.getName() + ": " + config.getChatId());

        // Notify teacher if in active lesson
        notifyTeacherIfInLesson(player, config, session.getPickedAnswerLabel(), chatResponse);

        // Send async HTTP request
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(WEBHOOK_URL))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                .timeout(Duration.ofSeconds(WEBHOOK_TIMEOUT_SECONDS))
                .build();

        CompletableFuture<HttpResponse<String>> future = httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString());

        future.thenAccept(response -> {
            // Handle response on main thread
            Bukkit.getScheduler().runTask(plugin, () -> {
                handleWebhookResponse(player, session, config, response);
            });
        }).exceptionally(ex -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                logger.warning("Chatbot webhook failed for " + player.getName() + ": " + ex.getMessage());
                player.sendMessage(ChatColor.RED + "שגיאה בשליחת התשובה. נסו שוב.");
                session.setAwaitingChatResponse(true);
                showCancelButton(player);
            });
            return null;
        });
    }

    /**
     * Handle the webhook response.
     */
    private void handleWebhookResponse(Player player, ChatbotSession session, ChatbotConfig config, HttpResponse<String> response) {
        UUID playerId = player.getUniqueId();
        
        // Cancel loading progress
        cancelLoadingProgress(playerId);

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            logger.warning("Chatbot webhook returned status " + response.statusCode() + " for " + player.getName());
            player.sendMessage(ChatColor.RED + "שגיאה בתקשורת עם השרת. נסו שוב.");
            session.setAwaitingChatResponse(true);
            showCancelButton(player);
            return;
        }

        try {
            JsonObject responseJson = JsonParser.parseString(response.body()).getAsJsonObject();

            boolean success = responseJson.has("success") && responseJson.get("success").getAsBoolean();
            String reply = responseJson.has("reply") ? responseJson.get("reply").getAsString() : "";
            String conversationId = responseJson.has("conversation_id") ? responseJson.get("conversation_id").getAsString() : null;

            // Store conversation ID for future retries
            if (conversationId != null && !conversationId.isEmpty()) {
                session.setConversationId(conversationId);
            }

            if (success) {
                // Success! Grant rewards and complete
                handleSuccess(player, session, config, reply);
            } else {
                // Failed - need to retry
                handleRetry(player, session, config, reply);
            }

        } catch (Exception e) {
            logger.warning("Failed to parse chatbot webhook response for " + player.getName() + ": " + e.getMessage());
            player.sendMessage(ChatColor.RED + "שגיאה בקריאת התשובה מהשרת. נסו שוב.");
            session.setAwaitingChatResponse(true);
            showCancelButton(player);
        }
    }

    /**
     * Handle successful completion.
     */
    private void handleSuccess(Player player, ChatbotSession session, ChatbotConfig config, String reply) {
        UUID playerId = player.getUniqueId();

        // Grant CC
        overheadPlugin.addCCToPlayer(playerId, player.getName(), config.getCc(), true);

        // Mark as completed
        playerStateRepository.markCompleted(playerId, session.getChatId());

        // Remove session
        activeSessions.remove(playerId);

        // Show success title with sound
        Title successTitle = Title.title(
            Component.text("✓ הצלחת!", NamedTextColor.GREEN),
            Component.text("+" + config.getCc() + " מטבעות אומץ!", NamedTextColor.GOLD),
            Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(500))
        );
        player.showTitle(successTitle);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);

        // Show success message in a read-only book
        String bookContent = "§a§l✓ הצלחת!\n\n" +
                "§r" + reply + "\n\n" +
                "§6קיבלת §e" + config.getCc() + " §6מטבעות אומץ! 🪙";
        
        openReadOnlyBook(player, "§a§lהצלחה!", bookContent);
        
        // Also send a brief chat message
        player.sendMessage("");
        player.sendMessage(ChatColor.GREEN + "✓ " + ChatColor.WHITE + "הצלחת! פתח את הספר לקריאה.");
        player.sendMessage(ChatColor.GOLD + "קיבלת " + ChatColor.YELLOW + config.getCc() + " מטבעות אומץ! 🪙");
        player.sendMessage("");
    }

    /**
     * Handle retry scenario.
     */
    private void handleRetry(Player player, ChatbotSession session, ChatbotConfig config, String reply) {
        UUID playerId = player.getUniqueId();

        session.decrementRetries();

        if (!session.hasRetriesRemaining()) {
            // No more retries - freeze
            playerStateRepository.markFrozen(playerId, session.getChatId());
            activeSessions.remove(playerId);
            
            // Show failure title with sound
            Title failTitle = Title.title(
                Component.text("✗ נגמרו הניסיונות", NamedTextColor.RED),
                Component.text("נסו שוב מחר", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(500))
            );
            player.showTitle(failTitle);
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.8f);
            
            // Show failure message in a read-only book
            String bookContent = "§c§l✗ נגמרו הניסיונות\n\n" +
                    "§r" + reply + "\n\n" +
                    "§7תוכלו לנסות שוב מחר אחרי 6 בבוקר.";
            
            openReadOnlyBook(player, "§c§lנגמרו הניסיונות", bookContent);
            
            player.sendMessage("");
            player.sendMessage(ChatColor.RED + "✗ " + ChatColor.WHITE + "נגמרו הניסיונות. פתח את הספר לקריאה.");
            player.sendMessage(ChatColor.GRAY + "תוכלו לנסות שוב מחר אחרי 6 בבוקר.");
            player.sendMessage("");
            return;
        }

        // Mark session as awaiting response (needed for handleChatResponse check)
        session.setAwaitingChatResponse(true);

        // Show retry title with sound (orange/gold color for better contrast)
        Title retryTitle = Title.title(
            Component.text("נסה שוב!", NamedTextColor.GOLD),
            Component.text("נותרו " + session.getRetriesRemaining() + " ניסיונות", NamedTextColor.WHITE),
            Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(500))
        );
        player.showTitle(retryTitle);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.8f);

        // Show retry message in a read-only book first
        String bookContent = "§e§lנסה שוב\n\n" +
                "§r" + reply + "\n\n" +
                "§eנותרו לך עוד §f" + session.getRetriesRemaining() + " §eניסיונות\n\n" +
                "§7סגור את הספר וכתוב תשובה חדשה בספר הכתיבה.";
        
        openReadOnlyBook(player, "§e§lנסה שוב", bookContent);
        
        player.sendMessage("");
        player.sendMessage(ChatColor.YELLOW + "נסה שוב! פתח את הספר לקריאה.");
        player.sendMessage(ChatColor.YELLOW + "נותרו לך עוד " + ChatColor.WHITE + session.getRetriesRemaining() + ChatColor.YELLOW + " ניסיונות");
        player.sendMessage("");

        // After player closes the read-only book, give them a writable book
        // We schedule this with a delay to let them read first
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!activeSessions.containsKey(playerId)) {
                return; // Session was cancelled
            }
            
            // Use Book GUI for retry if available
            if (bookInputManager != null && bookInputManager.isAvailable()) {
                boolean opened = bookInputManager.openBookInputWithTitle(
                    player, 
                    "כתוב תשובה",             // Book item title
                    "כתבו בספר!",              // Screen title
                    config.getFollowUpQuestion(), // Screen subtitle (the question again)
                    (p, text) -> {
                        if (text == null || text.trim().isEmpty()) {
                            player.sendMessage(ChatColor.GRAY + "לא כתבת כלום. התשובה בוטלה.");
                            cancelFromGui(player);
                            return;
                        }

                        handleChatResponse(player, text.trim());
                    }
                );

                if (!opened) {
                    // Fallback to chat
                    player.sendMessage(ChatColor.GRAY + "כתבו תשובה חדשה בצ'אט:");
                    showCancelButton(player);
                }
            } else {
                // Fallback to chat input
                player.sendMessage(ChatColor.GRAY + "כתבו תשובה חדשה בצ'אט:");
                showCancelButton(player);
            }
        }, 60L); // 3 seconds delay to let them read the response book
    }

    /**
     * Open a read-only book for the player to view a message.
     * Uses WRITTEN_BOOK which opens in read-only mode.
     */
    private void openReadOnlyBook(Player player, String title, String content) {
        org.bukkit.inventory.ItemStack book = new org.bukkit.inventory.ItemStack(org.bukkit.Material.WRITTEN_BOOK);
        org.bukkit.inventory.meta.BookMeta meta = (org.bukkit.inventory.meta.BookMeta) book.getItemMeta();
        
        if (meta != null) {
            meta.setTitle(ChatColor.stripColor(title));
            meta.setAuthor("Coach");
            
            // Split content into pages if needed (books have ~256 chars per page)
            // For now, use single page with the content
            meta.addPages(net.kyori.adventure.text.Component.text(content));
            
            book.setItemMeta(meta);
        }
        
        // Open the book for reading (Paper native API)
        player.openBook(book);
    }

    /**
     * Show the cancel button in chat.
     */
    private void showCancelButton(Player player) {
        Component cancelButton = Component.text("[בטל]")
                .color(NamedTextColor.RED)
                .decorate(TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/overhead chatbotcancel"))
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(
                        Component.text("לחצו לביטול השיחה (יקפיא את השיחה ליום)")
                                .color(NamedTextColor.GRAY)));

        player.sendMessage(cancelButton);
    }

    /**
     * Cancel an active session from chat button (freezes for the day).
     */
    public void cancelFromChat(Player player) {
        UUID playerId = player.getUniqueId();
        ChatbotSession session = activeSessions.get(playerId);

        if (session == null) {
            player.sendMessage(ChatColor.GRAY + "אין לך שיחת בוט פעילה.");
            return;
        }

        // Mark frozen for today
        playerStateRepository.markFrozen(playerId, session.getChatId());
        activeSessions.remove(playerId);

        player.sendMessage(ChatColor.RED + "השיחה בוטלה ומוקפאת להיום. תוכלו לנסות שוב מחר אחרי 6 בבוקר.");
    }

    /**
     * Cancel an active session from GUI (does NOT freeze).
     */
    public void cancelFromGui(Player player) {
        UUID playerId = player.getUniqueId();
        cancelSession(playerId, false);
        player.sendMessage(ChatColor.GRAY + "סגרתם את השיחה. תוכלו לנסות שוב מתי שתרצו.");
    }

    /**
     * Cancel session (internal).
     * @param freeze whether to freeze the chatbot for today
     */
    private void cancelSession(UUID playerId, boolean freeze) {
        ChatbotSession session = activeSessions.remove(playerId);
        if (session != null && freeze) {
            playerStateRepository.markFrozen(playerId, session.getChatId());
        }
    }

    /**
     * Release a chatbot restriction for a player.
     */
    public void releaseRestriction(UUID playerId, String chatId) {
        playerStateRepository.releaseRestriction(playerId, chatId);
        // Also cancel any active session for this chat
        ChatbotSession session = activeSessions.get(playerId);
        if (session != null && session.getChatId().equals(chatId)) {
            activeSessions.remove(playerId);
        }
    }

    /**
     * Check if player has an active session.
     */
    public boolean hasActiveSession(UUID playerId) {
        return activeSessions.containsKey(playerId);
    }

    /**
     * Check if player is awaiting chat response.
     */
    public boolean isAwaitingChatResponse(UUID playerId) {
        ChatbotSession session = activeSessions.get(playerId);
        return session != null && session.isAwaitingChatResponse();
    }

    /**
     * Get the active session for a player.
     */
    public ChatbotSession getActiveSession(UUID playerId) {
        return activeSessions.get(playerId);
    }

    /**
     * Clean up when player disconnects.
     */
    public void handlePlayerQuit(UUID playerId) {
        // Don't freeze on disconnect - just remove the session
        // Player can continue when they reconnect
        ChatbotSession session = activeSessions.remove(playerId);
        if (session != null) {
            logger.info("Player " + playerId + " disconnected during chatbot session " + session.getChatId());
        }
        
        // Cancel any loading progress
        cancelLoadingProgress(playerId);
        
        // Clean up any pending book input
        if (bookInputManager != null) {
            bookInputManager.handlePlayerQuit(playerId);
        }
        
        playerStateRepository.unloadPlayer(playerId);
    }

    /**
     * Notify teacher if player is in an active lesson.
     */
    private void notifyTeacherIfInLesson(Player student, ChatbotConfig config, String answer, String chatResponse) {
        if (lessonService == null) {
            return;
        }

        // Check if student is in an active lesson
        Optional<UUID> teacherOpt = lessonService.findTeacherForStudent(student.getUniqueId());
        if (teacherOpt.isEmpty()) {
            return;
        }

        Player teacher = Bukkit.getPlayer(teacherOpt.get());
        if (teacher == null || !teacher.isOnline()) {
            return;
        }

        // Send notification to teacher
        String overheadName = overheadPlugin.getStoredText(student.getUniqueId());
        String displayName = overheadName != null ? ChatColor.stripColor(overheadName) : student.getName();

        teacher.sendMessage("");
        teacher.sendMessage(ChatColor.LIGHT_PURPLE + "═══ שיחת בוט ═══");
        teacher.sendMessage(ChatColor.WHITE + "תלמיד: " + ChatColor.YELLOW + displayName);
        teacher.sendMessage(ChatColor.WHITE + "נושא: " + ChatColor.AQUA + config.getChatLabel());
        teacher.sendMessage(ChatColor.WHITE + "בחירה: " + ChatColor.GREEN + answer);
        teacher.sendMessage(ChatColor.WHITE + "תשובה: " + ChatColor.GRAY + chatResponse);
        teacher.sendMessage(ChatColor.LIGHT_PURPLE + "═══════════════");
        teacher.sendMessage("");
    }

    /**
     * Get all available chatbot IDs.
     */
    public List<String> getAllChatIds() {
        return chatbotRepository.getAllChatIds();
    }

    /**
     * Get chatbot configuration.
     */
    public Optional<ChatbotConfig> getChatbotConfig(String chatId) {
        return chatbotRepository.getChatbot(chatId);
    }

    /**
     * Check if a player can attempt a chatbot.
     */
    public boolean canPlayerAttempt(UUID playerId, String chatId) {
        return playerStateRepository.canAttempt(playerId, chatId);
    }

    /**
     * Perform daily cleanup.
     */
    public void performDailyCleanup() {
        playerStateRepository.performDailyCleanup();
    }

    /**
     * Reload chatbot configurations.
     */
    public void reload() {
        chatbotRepository.reload();
    }
}

