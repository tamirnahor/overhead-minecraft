package com.englishroom.overhead.verification;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.bookinput.BookInputManager;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.englishroom.overhead.email.EmailTemplateManager;

/**
 * Manages player verification flow with 4-step data collection.
 * 
 * Steps:
 * 1. Phone - "הכנס טלפון"
 * 2. Email - "הכנס אימייל"
 * 3. Name (overhead_name) - "הכנס שם פרטי ואות אחת למשפחה"
 * 4. Birthdate - "תאריך לידה בפורמט 30/01/2018"
 * 
 * Unverified players are:
 * - Teleported to the Verification World
 * - Blocked from chat
 * - Hidden from other players
 * - Given a writable book in slot 8 to collect data
 * 
 * After verification (via wand GUI or /overhead player verify), they are teleported to t_hub.
 */
public class VerificationManager implements Listener {
    
    // Webhook URL for sending email data to GHL
    private static final String WEBHOOK_URL = "https://services.leadconnectorhq.com/hooks/fas7MZ5zACCzwgYya1lm/webhook-trigger/040fde29-e335-473b-9a9a-8e4538f29392";
    
    private final OverheadCursorPlugin plugin;
    private final Logger logger;
    private final EmailTemplateManager emailTemplateManager;
    private final HttpClient httpClient;
    private BookInputManager bookInputManager;
    
    // Verification book key
    private final NamespacedKey verificationBookKey;
    
    // Verification steps enum with improved UX
    public enum VerificationStep {
        PHONE(
            "📱 הכנס טלפון",           // Book display name
            "📱 טלפון",                  // Short title (main)
            "הכנס מספר טלפון בספר",     // Subtitle detail
            "לדוגמה: 0501234567"         // Lore hint
        ),
        EMAIL(
            "📧 הכנס אימייל",
            "📧 אימייל",
            "הכנס כתובת אימייל בספר",
            "לדוגמה: parent@email.com"
        ),
        NAME(
            "👤 הכנס שם",
            "👤 שם פרטי",
            "הכנס שם פרטי ואות משפחה",
            "לדוגמה: יוסי כ"
        ),
        BIRTHDATE(
            "🎂 הכנס תאריך לידה",
            "🎂 תאריך לידה",
            "הכנס תאריך בפורמט DD/MM/YYYY",
            "לדוגמה: 15/03/2012"
        ),
        COMPLETED(
            "✅ הושלם",
            "✅ סיימת!",
            "הפרטים נשמרו, המתן לאישור",
            ""
        );
        
        private final String bookDisplayName;
        private final String shortTitle;
        private final String subtitleText;
        private final String loreHint;
        
        VerificationStep(String bookDisplayName, String shortTitle, String subtitleText, String loreHint) {
            this.bookDisplayName = bookDisplayName;
            this.shortTitle = shortTitle;
            this.subtitleText = subtitleText;
            this.loreHint = loreHint;
        }
        
        public String getBookDisplayName() { return bookDisplayName; }
        public String getShortTitle() { return shortTitle; }
        public String getSubtitleText() { return subtitleText; }
        public String getLoreHint() { return loreHint; }
        
        // Legacy methods for compatibility
        public String getBookTitle() { return bookDisplayName; }
        public String getTitleText() { return subtitleText; }
    }
    
    // Config settings
    private boolean enabled = true;
    private String verificationWorldName = "verification";
    private String mainWorldName = "t_hub";
    
    // Track players in verification and their current step
    private final Map<UUID, VerificationStep> playerVerificationStep = new HashMap<>();
    
    // Track players who have completed data entry and are waiting for approval
    private final Set<UUID> playersWaitingApproval = new HashSet<>();
    
    // Phone pattern - accepts various formats, normalizes to 10 digits
    private static final Pattern PHONE_PATTERN = Pattern.compile(
        "^(?:\\+972|972)?[- ]?0?([0-9]{1,2})[- ]?([0-9]{3})[- ]?([0-9]{4})$"
    );
    
    // Alternative phone pattern for direct 10 digits
    private static final Pattern PHONE_DIRECT_PATTERN = Pattern.compile(
        "^0([0-9]{1,2})([0-9]{3})([0-9]{4})$"
    );
    
    // Email pattern
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );
    
    // Birthdate patterns - accept various formats
    private static final Pattern DATE_PATTERN_SLASH = Pattern.compile(
        "^(\\d{1,2})/(\\d{1,2})/(\\d{2,4})$"
    );
    private static final Pattern DATE_PATTERN_DOT = Pattern.compile(
        "^(\\d{1,2})\\.(\\d{1,2})\\.(\\d{2,4})$"
    );
    private static final Pattern DATE_PATTERN_DASH = Pattern.compile(
        "^(\\d{1,2})-(\\d{1,2})-(\\d{2,4})$"
    );
    
    public VerificationManager(OverheadCursorPlugin plugin, EmailTemplateManager emailTemplateManager) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.emailTemplateManager = emailTemplateManager;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.verificationBookKey = new NamespacedKey(plugin, "verification_book");
    }
    
    /**
     * Configure verification settings from config.yml
     */
    public void configure(String verificationWorldName, String verificationSpawn,
                         String mainWorldName, String mainSpawn) {
        if (verificationWorldName != null && !verificationWorldName.isEmpty()) {
        this.verificationWorldName = verificationWorldName;
        }
        if (mainWorldName != null && !mainWorldName.isEmpty()) {
            this.mainWorldName = mainWorldName;
        }
        
        logger.info("VerificationManager configured: verification_world=" + this.verificationWorldName + 
                    ", main_world=" + this.mainWorldName);
    }
    
    /**
     * Set enabled state.
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
    
    /**
     * Check if verification is enabled.
     */
    public boolean isEnabled() {
        return enabled;
    }
    
    /**
     * Set the BookInputManager reference for collecting data.
     */
    public void setBookInputManager(BookInputManager bookInputManager) {
        this.bookInputManager = bookInputManager;
    }
    
    /**
     * Initialize the manager - register events.
     */
    public void initialize() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        logger.info("VerificationManager initialized");
    }
    
    /**
     * Check if player is in verification mode.
     */
    public boolean isInVerificationMode(UUID uuid) {
        return playerVerificationStep.containsKey(uuid);
    }
    
    /**
     * Check if player is in the verification world.
     */
    public boolean isInVerificationWorld(Player player) {
        World world = player.getWorld();
        return world.getName().equals(verificationWorldName);
    }
    
    /**
     * Get the verification world.
     */
    public World getVerificationWorld() {
        return Bukkit.getWorld(verificationWorldName);
    }
    
    /**
     * Get the main world (t_hub).
     */
    public World getMainWorld() {
        return Bukkit.getWorld(mainWorldName);
    }
    
    /**
     * Handle a newly joined player.
     * If not verified, teleport to verification world and start the flow.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!enabled) return;
        
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        
        // Check if player is verified
        if (plugin.isVerified(uuid)) {
            // Verified player - ensure they're not stuck in verification mode
            playerVerificationStep.remove(uuid);
            playersWaitingApproval.remove(uuid);
            return;
        }
        
        // Unverified player - start verification flow
        logger.info("Unverified player joined: " + player.getName() + " - starting verification flow");
        startVerificationFlow(player);
    }
    
    /**
     * Start the verification flow for an unverified player.
     */
    public void startVerificationFlow(Player player) {
        UUID uuid = player.getUniqueId();
        
        // Set initial step to PHONE
        playerVerificationStep.put(uuid, VerificationStep.PHONE);
        
        // Teleport to verification world after a short delay (allow join to complete)
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            
            teleportToVerificationWorld(player);
            
            // Hide from all other players
            hideFromOthers(player);
            
            // Clear inventory and give verification book
            player.getInventory().clear();
            
            // Show welcome title
            Title welcomeTitle = Title.title(
                Component.text("👋 ברוכים הבאים!", NamedTextColor.GOLD),
                Component.text("יש למלא כמה פרטים לפני שמתחילים", NamedTextColor.YELLOW),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(500))
            );
            player.showTitle(welcomeTitle);
            
            // Welcome sound
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.5f);
            
            // Start the first step after showing welcome
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && playerVerificationStep.containsKey(uuid)) {
                    startStep(player, VerificationStep.PHONE);
                }
            }, 60L); // 3 seconds delay to let welcome message sink in
            
        }, 5L); // Small delay to ensure join completes
    }
    
    /**
     * Start a verification step for a player.
     * Shows improved titles with short main title and detailed subtitle.
     */
    private void startStep(Player player, VerificationStep step) {
        UUID uuid = player.getUniqueId();
        playerVerificationStep.put(uuid, step);
        
        // Show improved title with short main title and detailed subtitle
        if (!step.getSubtitleText().isEmpty()) {
            Title title = Title.title(
                Component.text(step.getShortTitle(), NamedTextColor.GOLD),
                Component.text(step.getSubtitleText(), NamedTextColor.YELLOW),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(4), Duration.ofMillis(500))
            );
            player.showTitle(title);
        }
        
        // Send chat instruction with how to use the book
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
        player.sendMessage(Component.text(step.getShortTitle(), NamedTextColor.GOLD)
            .append(Component.text(" - ", NamedTextColor.GRAY))
            .append(Component.text(step.getSubtitleText(), NamedTextColor.WHITE)));
        player.sendMessage(Component.text("➤ ", NamedTextColor.YELLOW)
            .append(Component.text("לחץ קליק ימני על הספר", NamedTextColor.GREEN)));
        player.sendMessage(Component.text("➤ ", NamedTextColor.YELLOW)
            .append(Component.text("כתוב את המידע ולחץ 'Done'", NamedTextColor.GRAY)));
        if (!step.getLoreHint().isEmpty()) {
            player.sendMessage(Component.text("💡 ", NamedTextColor.AQUA)
                .append(Component.text(step.getLoreHint(), NamedTextColor.AQUA)));
        }
        player.sendMessage(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
        
        // Give verification book with appropriate title
        giveVerificationBook(player, step);
        
        // Play attention-grabbing sound sequence
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.0f);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.5f);
            }
        }, 3L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.2f);
            }
        }, 6L);
    }
    
    /**
     * Create and give the verification book to a player.
     * Book has clear label and lore explaining what to do.
     */
    private void giveVerificationBook(Player player, VerificationStep step) {
        ItemStack book = new ItemStack(Material.WRITABLE_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        
        if (meta != null) {
            // Set custom display name with emoji indicator
            meta.displayName(Component.text(step.getBookDisplayName(), NamedTextColor.GOLD)
                .decoration(net.kyori.adventure.text.format.TextDecoration.BOLD, true)
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            
            // Add lore with clear instructions on how to use the book
            java.util.List<Component> lore = new java.util.ArrayList<>();
            lore.add(Component.empty());
            lore.add(Component.text("▶ לחץ קליק ימני לפתיחה", NamedTextColor.GREEN)
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            lore.add(Component.text("✎ כתוב בעמוד הראשון", NamedTextColor.YELLOW)
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            lore.add(Component.text("✓ לחץ 'Done' לשליחה", NamedTextColor.AQUA)
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            lore.add(Component.empty());
            if (!step.getLoreHint().isEmpty()) {
                lore.add(Component.text("💡 " + step.getLoreHint(), NamedTextColor.GRAY)
                    .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, true));
            }
            meta.lore(lore);
            
            // Add verification book marker
            meta.getPersistentDataContainer().set(verificationBookKey, PersistentDataType.STRING, step.name());
            
            book.setItemMeta(meta);
        }
        
        // Place in slot 8 (hotbar slot 9)
        player.getInventory().setItem(8, book);
        player.getInventory().setHeldItemSlot(8);
    }
    
    /**
     * Check if an item is a verification book.
     */
    public boolean isVerificationBook(ItemStack item) {
        if (item == null || item.getType() != Material.WRITABLE_BOOK) {
            return false;
        }
        
        if (!(item.getItemMeta() instanceof BookMeta meta)) {
            return false;
        }
        
        return meta.getPersistentDataContainer().has(verificationBookKey, PersistentDataType.STRING);
    }
    
    /**
     * Handle book edit event - called from BookInputListener or similar.
     */
    public void handleBookSubmit(Player player, String text) {
        UUID uuid = player.getUniqueId();
        VerificationStep currentStep = playerVerificationStep.get(uuid);
        
        if (currentStep == null || currentStep == VerificationStep.COMPLETED) {
            return;
        }
        
        logger.info("Verification book submitted by " + player.getName() + " at step " + currentStep + ": " + text);
        
        boolean valid = false;
        String processedValue = null;
        
        switch (currentStep) {
            case PHONE -> {
                processedValue = parseAndNormalizePhone(text);
                valid = processedValue != null;
                if (valid) {
                    plugin.setStoredPhone(uuid, processedValue);
                    logger.info("Stored phone for " + player.getName() + ": " + processedValue);
                } else {
                    showInvalidInputError(player, "יש להכניס מספר נכון");
                }
            }
            case EMAIL -> {
                processedValue = parseEmail(text);
                valid = processedValue != null;
                if (valid) {
                    plugin.setStoredEmail(uuid, processedValue);
                    logger.info("Stored email for " + player.getName() + ": " + processedValue);
                } else {
                    showInvalidInputError(player, "יש להכניס אימייל נכון");
                }
            }
            case NAME -> {
                processedValue = text.trim();
                valid = !processedValue.isEmpty();
                if (valid) {
                    plugin.setStoredText(uuid, processedValue);
                    logger.info("Stored overhead_name for " + player.getName() + ": " + processedValue);
                } else {
                    showInvalidInputError(player, "יש להכניס שם");
                }
            }
            case BIRTHDATE -> {
                processedValue = parseAndNormalizeBirthdate(text);
                valid = processedValue != null;
                if (valid) {
                    plugin.setStoredBirthdate(uuid, processedValue);
                    logger.info("Stored birthdate for " + player.getName() + ": " + processedValue);
                } else {
                    showInvalidInputError(player, "יש להכניס תאריך נכון");
                }
            }
            default -> { /* Already completed */ }
        }
        
        if (valid) {
            // Move to next step
            VerificationStep nextStep = getNextStep(currentStep);
            if (nextStep == VerificationStep.COMPLETED) {
                // All steps completed
                completeDataCollection(player);
            } else {
                // Start next step after a short delay
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline()) {
                        startStep(player, nextStep);
                    }
                }, 20L); // 1 second delay
            }
        } else {
            // Invalid input - retry current step after delay
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && playerVerificationStep.containsKey(uuid)) {
                    giveVerificationBook(player, currentStep);
                }
            }, 60L); // 3 seconds
        }
    }
    
    /**
     * Get the next verification step.
     */
    private VerificationStep getNextStep(VerificationStep current) {
        return switch (current) {
            case PHONE -> VerificationStep.EMAIL;
            case EMAIL -> VerificationStep.NAME;
            case NAME -> VerificationStep.BIRTHDATE;
            case BIRTHDATE -> VerificationStep.COMPLETED;
            case COMPLETED -> VerificationStep.COMPLETED;
        };
    }
    
    /**
     * Show invalid input error to player with better UX.
     */
    private void showInvalidInputError(Player player, String message) {
        // Show title with short error and detailed subtitle
        Title title = Title.title(
            Component.text("❌ לא תקין", NamedTextColor.RED),
            Component.text(message + " - נסה שוב", NamedTextColor.YELLOW),
            Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(500))
        );
        player.showTitle(title);
        
        // Chat message with retry instructions
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text("❌ ", NamedTextColor.RED)
            .append(Component.text(message, NamedTextColor.RED)));
        player.sendMessage(Component.text("➤ ", NamedTextColor.YELLOW)
            .append(Component.text("לחץ קליק ימני על הספר ונסה שוב", NamedTextColor.GRAY)));
        
        // Error sound sequence
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 0.5f);
            }
        }, 5L);
    }
    
    /**
     * Complete data collection - player has entered all data.
     */
    private void completeDataCollection(Player player) {
        UUID uuid = player.getUniqueId();
        
        // Mark as completed and waiting for approval
        playerVerificationStep.put(uuid, VerificationStep.COMPLETED);
        playersWaitingApproval.add(uuid);
        
        // Clear inventory
        player.getInventory().setItem(8, null);
        
        // Show completion title with short main and detailed subtitle
        Title title = Title.title(
            Component.text("✅ סיימת!", NamedTextColor.GREEN),
            Component.text("הפרטים נשמרו - המתן לאישור מהצוות", NamedTextColor.YELLOW),
            Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(5), Duration.ofMillis(500))
        );
        player.showTitle(title);
        
        // Send confirmation message
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GREEN));
        player.sendMessage(Component.text("✅ כל הפרטים נשמרו בהצלחה!", NamedTextColor.GREEN));
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text("⏳ ", NamedTextColor.YELLOW)
            .append(Component.text("המתן לאישור מהצוות", NamedTextColor.WHITE)));
        player.sendMessage(Component.text("🔔 ", NamedTextColor.YELLOW)
            .append(Component.text("תקבל הודעה כשתאושר", NamedTextColor.GRAY)));
        player.sendMessage(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GREEN));
        player.sendMessage(Component.empty());
        
        // Play celebratory sound sequence
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.0f);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.5f);
            }
        }, 5L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 2.0f);
            }
        }, 10L);
        
        // Notify online ops
        notifyOpsOfNewVerificationRequest(player);
    }
    
    /**
     * Parse and normalize phone number to 10 digits (0XXXXXXXXX format).
     */
    private String parseAndNormalizePhone(String text) {
        if (text == null || text.isEmpty()) return null;
        
        // Clean the text - remove all non-digits except + sign at start
        String cleaned = text.trim().replaceAll("[^0-9+]", "");
        
        // Try direct 10 digit pattern first (0501234567)
        if (cleaned.matches("^0\\d{9}$")) {
            return cleaned;
        }
        
        // Try +972 format
        if (cleaned.startsWith("+972")) {
            String local = cleaned.substring(4);
            if (local.length() == 9) {
                return "0" + local;
            }
        }
        
        // Try 972 format
        if (cleaned.startsWith("972")) {
            String local = cleaned.substring(3);
            if (local.length() == 9) {
                return "0" + local;
            }
        }
        
        // Extract digits only and check length
        String digits = text.replaceAll("[^0-9]", "");
        if (digits.length() == 10 && digits.startsWith("0")) {
            return digits;
        }
        if (digits.length() == 9 && !digits.startsWith("0")) {
            return "0" + digits;
        }
        
        return null;
    }
    
    /**
     * Parse email from text.
     */
    private String parseEmail(String text) {
        if (text == null || text.isEmpty()) return null;
        
        String trimmed = text.trim().toLowerCase();
        
        // Direct match
        if (EMAIL_PATTERN.matcher(trimmed).matches()) {
            return trimmed;
        }
        
        // Try to extract email from text
        String[] words = text.split("\\s+");
        for (String word : words) {
            word = word.trim().toLowerCase();
            if (EMAIL_PATTERN.matcher(word).matches()) {
                return word;
            }
        }
        
        return null;
    }
    
    /**
     * Parse and normalize birthdate to DD/MM/YYYY format.
     */
    private String parseAndNormalizeBirthdate(String text) {
        if (text == null || text.isEmpty()) return null;
        
        String trimmed = text.trim();
        
        // Try different patterns
        Matcher matcher;
        
        // Try slash format: DD/MM/YYYY or D/M/YY
        matcher = DATE_PATTERN_SLASH.matcher(trimmed);
        if (matcher.matches()) {
            return normalizeDate(matcher.group(1), matcher.group(2), matcher.group(3));
        }
        
        // Try dot format: DD.MM.YYYY
        matcher = DATE_PATTERN_DOT.matcher(trimmed);
        if (matcher.matches()) {
            return normalizeDate(matcher.group(1), matcher.group(2), matcher.group(3));
        }
        
        // Try dash format: DD-MM-YYYY
        matcher = DATE_PATTERN_DASH.matcher(trimmed);
        if (matcher.matches()) {
            return normalizeDate(matcher.group(1), matcher.group(2), matcher.group(3));
        }
        
        return null;
    }
    
    /**
     * Normalize date components to DD/MM/YYYY format.
     */
    private String normalizeDate(String day, String month, String year) {
        try {
            int d = Integer.parseInt(day);
            int m = Integer.parseInt(month);
            int y = Integer.parseInt(year);
            
            // Validate day and month
            if (d < 1 || d > 31 || m < 1 || m > 12) {
                return null;
            }
            
            // Normalize year (handle 2-digit years)
            if (y < 100) {
                y = y < 50 ? 2000 + y : 1900 + y;
            }
            
            // Basic year validation (1900-2030)
            if (y < 1900 || y > 2030) {
                return null;
            }
            
            return String.format("%02d/%02d/%04d", d, m, y);
        } catch (NumberFormatException e) {
            return null;
        }
    }
    
    /**
     * Teleport player to the verification world spawn.
     */
    public void teleportToVerificationWorld(Player player) {
        World world = getVerificationWorld();
        if (world == null) {
            logger.warning("Verification world '" + verificationWorldName + "' not found!");
            return;
        }
        
        Location spawn = world.getSpawnLocation();
        player.teleport(spawn);
        logger.info("Teleported " + player.getName() + " to verification world");
    }
    
    /**
     * Teleport player to the main world (t_hub) after verification.
     */
    public void teleportToMainWorld(Player player) {
        World world = getMainWorld();
        if (world == null) {
            logger.warning("Main world '" + mainWorldName + "' not found! Trying default world.");
            world = Bukkit.getWorlds().get(0);
        }
        
        Location spawn = world.getSpawnLocation();
        player.teleport(spawn);
        logger.info("Teleported " + player.getName() + " to main world (" + world.getName() + ")");
    }
    
    /**
     * Hide this player from all other players, and hide others from this player.
     */
    private void hideFromOthers(Player player) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals(player)) continue;
            
            // If other is also in verification, hide mutually
            if (playerVerificationStep.containsKey(other.getUniqueId())) {
                player.hidePlayer(plugin, other);
                other.hidePlayer(plugin, player);
            } else {
                // Hide unverified player from verified players
                other.hidePlayer(plugin, player);
                player.hidePlayer(plugin, other);
            }
        }
    }
    
    /**
     * Show this player to all others (after verification).
     */
    private void showToOthers(Player player) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals(player)) continue;
            
            // Show mutual visibility (unless other is still in verification)
            if (!playerVerificationStep.containsKey(other.getUniqueId())) {
                player.showPlayer(plugin, other);
                other.showPlayer(plugin, player);
            }
        }
    }
    
    /**
     * Notify online ops about a new verification request.
     */
    private void notifyOpsOfNewVerificationRequest(Player player) {
        UUID uuid = player.getUniqueId();
        String phone = plugin.getStoredPhone(uuid);
        String email = plugin.getStoredEmail(uuid);
        String name = plugin.getStoredText(uuid);
        
        Component message = Component.text("")
            .append(Component.text("🔔 ", NamedTextColor.YELLOW))
            .append(Component.text("בקשת אימות חדשה: ", NamedTextColor.GOLD))
            .append(Component.text(player.getName(), NamedTextColor.WHITE))
            .append(Component.text(" | ", NamedTextColor.GRAY))
            .append(Component.text("שם: ", NamedTextColor.GRAY))
            .append(Component.text(name != null ? name : "לא סופק", NamedTextColor.WHITE))
            .append(Component.text(" | ", NamedTextColor.GRAY))
            .append(Component.text("טלפון: ", NamedTextColor.GRAY))
            .append(Component.text(phone != null ? phone : "לא סופק", NamedTextColor.WHITE));
        
        Component command = Component.text("§7לחץ על השחקן עם השרביט או הרץ: §e/overhead player verify " + player.getName());
        
        for (Player op : Bukkit.getOnlinePlayers()) {
            if (op.isOp() || op.hasPermission("overhead.admin")) {
                op.sendMessage(message);
                op.sendMessage(command);
                op.playSound(op.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1.0f, 1.0f);
            }
        }
    }
    
    /**
     * Complete verification for a player.
     * Called from wand GUI or /overhead player verify command.
     * 
     * @return true if player was teleported, false if not online
     */
    public boolean completeVerification(Player player) {
        UUID uuid = player.getUniqueId();
        
        // Remove from verification sets
        playerVerificationStep.remove(uuid);
        playersWaitingApproval.remove(uuid);
        
        // Show to others
        showToOthers(player);
        
        // Clear verification book and give Book of Courage
        player.getInventory().clear();
        
        // Send success message
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GREEN));
        player.sendMessage(Component.text("✓ אושרת בהצלחה!", NamedTextColor.GREEN));
        player.sendMessage(Component.text("ברוך הבא ל-Future Academy, ", NamedTextColor.WHITE)
            .append(Component.text(player.getName(), NamedTextColor.GOLD))
            .append(Component.text("!", NamedTextColor.WHITE)));
        player.sendMessage(Component.text("מעביר אותך לעולם המשחק...", NamedTextColor.GRAY));
        player.sendMessage(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GREEN));
        
        // Show title
        Title title = Title.title(
            Component.text("אושרת בהצלחה!", NamedTextColor.GREEN),
            Component.text("ברוך הבא!", NamedTextColor.YELLOW),
            Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(500))
        );
        player.showTitle(title);
        
        // Play success sound
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        
        // Teleport to main world after short delay
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                teleportToMainWorld(player);
            }
        }, 60L); // 3 seconds
        
        // Send welcome email to parent (async)
        sendWelcomeEmail(player);
        
        return true;
    }
    
    /**
     * Send welcome email to parent after successful verification.
     * If no email is set, notifies OPs instead of sending.
     */
    private void sendWelcomeEmail(Player player) {
        UUID uuid = player.getUniqueId();
        String email = plugin.getStoredEmail(uuid);
        
        // Check if email is set
        if (email == null || email.isEmpty()) {
            // Notify OPs about missing email
            Component message = Component.text("⚠️ ", NamedTextColor.YELLOW)
                .append(Component.text("שחקן ", NamedTextColor.GRAY))
                .append(Component.text(player.getName(), NamedTextColor.GOLD))
                .append(Component.text(" אושר אבל אין לו אימייל מוגדר - מייל ברוכים הבאים לא נשלח", NamedTextColor.GRAY));
            
            for (Player op : Bukkit.getOnlinePlayers()) {
                if (op.isOp() || op.hasPermission("overhead.admin")) {
                    op.sendMessage(message);
                }
            }
            logger.warning("Player " + player.getName() + " verified but has no email - welcome email not sent");
            return;
        }
        
        // Get player data
        String overheadName = plugin.getStoredText(uuid);
        if (overheadName == null || overheadName.isEmpty()) {
            overheadName = player.getName();
        }
        String username = player.getName();
        String dashboardUrl = "https://www.futureacademy.co.il/dashboard/?UUID=" + uuid.toString();
        
        // Build template variables
        Map<String, String> variables = new HashMap<>();
        variables.put("overhead_name", overheadName);
        variables.put("username", username);
        variables.put("dashboard_url", dashboardUrl);
        
        // Render email template
        String htmlBody = emailTemplateManager.render("welcome", variables);
        if (htmlBody == null) {
            logger.warning("Failed to render welcome email template for " + player.getName());
            return;
        }
        
        String subject = emailTemplateManager.getSubject("welcome", variables);
        
        // Build JSON payload with email data
        String jsonPayload = buildEmailWebhookPayload(uuid, username, overheadName, email, 
                                                       "welcome_email", subject, htmlBody);
        
        // Send async
        final String playerName = player.getName();
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(WEBHOOK_URL))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                        .timeout(Duration.ofSeconds(30))
                        .build();
                
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    logger.info("Welcome email webhook sent successfully for " + playerName);
                } else {
                    logger.warning("Welcome email webhook failed with status " + response.statusCode() + " for " + playerName);
                }
            } catch (Exception e) {
                logger.warning("Failed to send welcome email webhook for " + playerName + ": " + e.getMessage());
            }
        });
    }
    
    /**
     * Build JSON payload for email webhook.
     */
    private String buildEmailWebhookPayload(UUID uuid, String username, String overheadName, 
                                            String email, String functionName, 
                                            String emailSubject, String htmlBody) {
        StringBuilder json = new StringBuilder();
        json.append("{");
        json.append("\"uuid\":\"").append(uuid.toString()).append("\",");
        json.append("\"username\":\"").append(escapeJson(username)).append("\",");
        json.append("\"overhead_name\":\"").append(escapeJson(overheadName)).append("\",");
        json.append("\"email\":\"").append(escapeJson(email)).append("\",");
        json.append("\"phone\":\"").append(escapeJson(plugin.getStoredPhone(uuid))).append("\",");
        json.append("\"function_name\":\"").append(escapeJson(functionName)).append("\",");
        json.append("\"email_data\":{");
        json.append("\"subject\":\"").append(escapeJson(emailSubject)).append("\",");
        json.append("\"html_body\":\"").append(escapeJson(htmlBody)).append("\",");
        json.append("\"to_email\":\"").append(escapeJson(email)).append("\"");
        json.append("}");
        json.append("}");
        return json.toString();
    }
    
    /**
     * Escape special characters for JSON string.
     */
    private String escapeJson(String str) {
        if (str == null) return "";
        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }
    
    /**
     * Handle player quit - keep state for when they return.
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        // Don't clear state - player should continue from where they left off
    }
    
    // ==================== RESTRICTION EVENTS ====================
    
    /**
     * Block chat for unverified players.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onAsyncChat(AsyncChatEvent event) {
        if (!enabled) return;
        
        Player player = event.getPlayer();
        
        if (!plugin.isVerified(player.getUniqueId())) {
            event.setCancelled(true);
            
            // Send blocked message on main thread
            Bukkit.getScheduler().runTask(plugin, () -> {
                player.sendMessage(Component.empty());
                player.sendMessage(Component.text("✗ אינך יכול לשלוח הודעות עד שתאושר.", NamedTextColor.RED));
                player.sendMessage(Component.text("מלא את הספר עם הפרטים שלך והמתן לאישור.", NamedTextColor.GRAY));
            });
        }
    }
    
    /**
     * Block block breaking for unverified players.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!enabled) return;
        if (!plugin.isVerified(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }
    
    /**
     * Block block placing for unverified players.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!enabled) return;
        if (!plugin.isVerified(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }
    
    /**
     * Block item dropping for unverified players.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onItemDrop(PlayerDropItemEvent event) {
        if (!enabled) return;
        if (!plugin.isVerified(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }
    
    /**
     * Block item pickup for unverified players.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onItemPickup(EntityPickupItemEvent event) {
        if (!enabled) return;
        if (event.getEntity() instanceof Player player) {
            if (!plugin.isVerified(player.getUniqueId())) {
                event.setCancelled(true);
            }
        }
    }
    
    /**
     * Block inventory clicks for unverified players (except slot 8 for book).
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!enabled) return;
        if (event.getWhoClicked() instanceof Player player) {
            if (!plugin.isVerified(player.getUniqueId())) {
                // Allow slot 8 (book slot) interactions
                if (event.getSlot() != 8) {
                    event.setCancelled(true);
                }
            }
        }
    }
    
    /**
     * Block interactions for unverified players (except right-click with book).
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (!enabled) return;
        Player player = event.getPlayer();
        
        if (!plugin.isVerified(player.getUniqueId())) {
            // Allow right-click actions (for book use)
            if (event.getAction().name().contains("RIGHT_CLICK")) {
                if (event.hasItem() && event.getItem() != null && 
                    event.getItem().getType().name().contains("BOOK")) {
                    return;
                }
            }
            event.setCancelled(true);
        }
    }
    
    /**
     * Block damage to/from unverified players.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (!enabled) return;
        if (event.getDamager() instanceof Player player) {
            if (!plugin.isVerified(player.getUniqueId())) {
                event.setCancelled(true);
            }
        }
        if (event.getEntity() instanceof Player player) {
            if (!plugin.isVerified(player.getUniqueId())) {
                event.setCancelled(true);
            }
        }
    }
    
    /**
     * Prevent unverified players from leaving verification world.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!enabled) return;
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        
        if (!plugin.isVerified(uuid) && playerVerificationStep.containsKey(uuid)) {
            // Check if changing worlds (shouldn't happen but just in case)
            if (event.getFrom().getWorld() != event.getTo().getWorld()) {
                if (!event.getTo().getWorld().getName().equals(verificationWorldName)) {
                    event.setCancelled(true);
                }
            }
        }
    }
    
    /**
     * Shutdown the manager.
     */
    public void shutdown() {
        playerVerificationStep.clear();
        playersWaitingApproval.clear();
    }
    
    /**
     * Get the verification world name.
     */
    public String getVerificationWorldName() {
        return verificationWorldName;
    }
    
    /**
     * Get the main world name.
     */
    public String getMainWorldName() {
        return mainWorldName;
    }
    
    /**
     * Get the current verification step for a player.
     */
    public VerificationStep getPlayerStep(UUID uuid) {
        return playerVerificationStep.get(uuid);
    }
    
    /**
     * Check if player is waiting for approval.
     */
    public boolean isWaitingApproval(UUID uuid) {
        return playersWaitingApproval.contains(uuid);
    }
}
