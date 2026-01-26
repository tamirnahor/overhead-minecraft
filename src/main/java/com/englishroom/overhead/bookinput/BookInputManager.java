package com.englishroom.overhead.bookinput;

import com.englishroom.overhead.book.BookOfCourage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Manages Writable Book GUI text input.
 * Opens a book and quill interface for players to input text.
 * 
 * This is a native Paper/Bukkit approach that uses:
 * - WRITABLE_BOOK ItemStack placed in slot 8 (Book of Courage slot)
 * - PlayerEditBookEvent to capture text when book is closed/signed
 * 
 * Advantages over Sign GUI and Chat Input:
 * - No character limits per line
 * - Natural text wrapping and multiline support
 * - Familiar Minecraft interface
 * - More reliable event handling
 * - Doesn't pollute chat
 * 
 * Coordinates with Book of Courage system:
 * - Temporarily suspends Book of Courage during input
 * - Uses slot 8 for predictable behavior
 * - Restores Book of Courage after input completes
 */
public class BookInputManager {
    
    private final Plugin plugin;
    private final Logger logger;
    private final BookInputListener listener;
    
    // Book of Courage reference for coordination
    private BookOfCourage bookOfCourage;
    
    // The slot we use for book input (same as Book of Courage slot)
    private static final int BOOK_INPUT_SLOT = 8;
    
    // Active book input sessions: playerId -> session data
    private final Map<UUID, BookInputSession> activeSessions = new ConcurrentHashMap<>();
    
    public BookInputManager(Plugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        
        // Create and register the listener
        this.listener = new BookInputListener(this, logger);
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        
        logger.info("Book Input Manager initialized");
    }
    
    /**
     * Set the Book of Courage reference for coordination.
     * This should be called after both managers are initialized.
     */
    public void setBookOfCourage(BookOfCourage bookOfCourage) {
        this.bookOfCourage = bookOfCourage;
    }
    
    /**
     * Set the VerificationManager reference for handling verification book submissions.
     * This is forwarded to the BookInputListener.
     */
    public void setVerificationManager(com.englishroom.overhead.verification.VerificationManager verificationManager) {
        this.listener.setVerificationManager(verificationManager);
    }
    
    /**
     * Open a writable book GUI for the player.
     * Uses slot 8 (Book of Courage slot) and temporarily suspends the Book of Courage.
     * Shows default title "כתבו בספר!" with sound.
     * 
     * @param player The player to open the book for
     * @param callback Callback when player submits the book (receives player and full text)
     * @return true if book was opened successfully
     */
    public boolean openBookInput(Player player, BiConsumer<Player, String> callback) {
        return openBookInput(player, null, callback);
    }
    
    /**
     * Open a writable book GUI for the player with a custom book item title.
     * Uses slot 8 (Book of Courage slot) and temporarily suspends the Book of Courage.
     * Shows default screen title "כתבו בספר!" with sound.
     * 
     * @param player The player to open the book for
     * @param bookTitle Custom title to display on the book item (null for default)
     * @param callback Callback when player submits the book (receives player and full text)
     * @return true if book was opened successfully
     */
    public boolean openBookInput(Player player, String bookTitle, BiConsumer<Player, String> callback) {
        return openBookInputWithTitle(player, bookTitle, "כתבו בספר!", null, callback);
    }
    
    /**
     * Open a writable book GUI for the player with full title/subtitle/sound customization.
     * Uses slot 8 (Book of Courage slot) and temporarily suspends the Book of Courage.
     * 
     * @param player The player to open the book for
     * @param bookTitle Custom title to display on the book item (null for default)
     * @param screenTitle Main title to display on screen (shown with sound)
     * @param screenSubtitle Subtitle to display on screen (e.g., the question/prompt)
     * @param callback Callback when player submits the book (receives player and full text)
     * @return true if book was opened successfully
     */
    public boolean openBookInputWithTitle(Player player, String bookTitle, String screenTitle, 
                                          String screenSubtitle, BiConsumer<Player, String> callback) {
        UUID playerId = player.getUniqueId();
        
        // Cancel any existing session (will restore previous state)
        cancelInput(playerId);
        
        // Store the item currently in slot 8 (could be Book of Courage or something else)
        ItemStack previousItem = player.getInventory().getItem(BOOK_INPUT_SLOT);
        if (previousItem != null) {
            previousItem = previousItem.clone();
        }
        
        // Check if the item is Book of Courage
        ItemStack suspendedBookOfCourage = null;
        if (bookOfCourage != null && bookOfCourage.isEnabled() && 
            bookOfCourage.isBookOfCourage(previousItem)) {
            // It's the Book of Courage - we'll store it separately
            suspendedBookOfCourage = previousItem;
            previousItem = null; // Don't restore this as a regular item
        }
        
        // Create an empty writable book (book and quill)
        ItemStack book = new ItemStack(Material.WRITABLE_BOOK);
        
        // Set custom display name if provided
        if (bookTitle != null && !bookTitle.isEmpty()) {
            BookMeta meta = (BookMeta) book.getItemMeta();
            if (meta != null) {
                meta.displayName(Component.text(bookTitle, NamedTextColor.GOLD));
                book.setItemMeta(meta);
            }
        }
        
        // Create session with suspended Book of Courage info
        BookInputSession session = new BookInputSession(
            playerId, 
            callback, 
            previousItem, 
            BOOK_INPUT_SLOT,
            suspendedBookOfCourage
        );
        activeSessions.put(playerId, session);
        
        // Switch player's held slot to slot 8 and place the book there
        player.getInventory().setHeldItemSlot(BOOK_INPUT_SLOT);
        player.getInventory().setItem(BOOK_INPUT_SLOT, book);
        
        // Show title with sound (mandatory for all book inputs)
        showBookInputTitle(player, screenTitle, screenSubtitle);
        
        // Tell them to right-click it via chat as well (secondary)
        player.sendMessage("§7לחץ §fDone §7כשתסיים.");
        
        logger.info("[BookInput] Opened book input for " + player.getName() + 
                    (bookTitle != null ? " with title: " + bookTitle : ""));
        
        return true;
    }
    
    /**
     * Show title and play sound when opening book input.
     * This is called automatically for all book inputs.
     * 
     * @param player The player to show the title to
     * @param titleText The main title text (e.g., "כתבו בספר!")
     * @param subtitleText The subtitle text (e.g., the question or prompt), can be null
     */
    private void showBookInputTitle(Player player, String titleText, String subtitleText) {
        Component mainTitle = Component.text(titleText != null ? titleText : "כתבו בספר!", NamedTextColor.GOLD);
        Component subtitle = subtitleText != null && !subtitleText.isEmpty() 
            ? Component.text(subtitleText, NamedTextColor.AQUA)
            : Component.text("קליק ימני על הספר", NamedTextColor.GRAY);
        
        Title title = Title.title(
            mainTitle,
            subtitle,
            Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(500))
        );
        player.showTitle(title);
        
        // Play sound (mandatory with every title)
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.2f);
    }
    
    /**
     * Handle when a player edits/closes the book.
     * Called by BookInputListener.
     */
    public void handleBookEdit(Player player, BookMeta newMeta, boolean isSigning) {
        UUID playerId = player.getUniqueId();
        BookInputSession session = activeSessions.remove(playerId);
        
        logger.info("[BookInput] handleBookEdit called for " + player.getName() + 
                    ", session=" + (session != null ? "found" : "null"));
        
        if (session == null) {
            logger.warning("[BookInput] No session found for " + player.getName() + "!");
            return; // Not our book
        }
        
        // Extract text from all pages (preserving line breaks)
        String fullText = extractTextFromBook(newMeta);
        logger.info("[BookInput] Extracted text for " + player.getName() + ": '" + fullText + "'");
        
        // Restore items and trigger callback
        Bukkit.getScheduler().runTask(plugin, () -> {
            logger.info("[BookInput] Restoring items and triggering callback for " + player.getName());
            restorePlayerState(player, session);
            
            // Trigger the callback
            if (session.getCallback() != null) {
                logger.info("[BookInput] Executing callback for " + player.getName());
                session.getCallback().accept(player, fullText);
            } else {
                logger.warning("[BookInput] Callback is null for " + player.getName() + "!");
            }
        });
    }
    
    /**
     * Restore the player's inventory state after book input completes.
     */
    private void restorePlayerState(Player player, BookInputSession session) {
        // First, restore any suspended Book of Courage
        if (session.getSuspendedBookOfCourage() != null) {
            player.getInventory().setItem(BOOK_INPUT_SLOT, session.getSuspendedBookOfCourage());
            logger.info("[BookInput] Restored Book of Courage for " + player.getName());
        } else if (session.getPreviousItem() != null) {
            // Restore whatever item was there before (if not Book of Courage)
            player.getInventory().setItem(BOOK_INPUT_SLOT, session.getPreviousItem());
            logger.info("[BookInput] Restored previous item for " + player.getName());
        } else {
            // Nothing to restore - clear the slot
            player.getInventory().setItem(BOOK_INPUT_SLOT, null);
            
            // Let Book of Courage system recreate the book if needed
            // (the ensureBook task will handle this on next tick)
        }
    }
    
    /**
     * Extract plain text from all book pages.
     * Preserves line breaks by joining pages with newline characters.
     */
    private String extractTextFromBook(BookMeta meta) {
        if (meta == null) {
            return "";
        }
        
        List<Component> pages = meta.pages();
        if (pages.isEmpty()) {
            return "";
        }
        
        // Combine all pages with newlines to preserve multiline structure
        return pages.stream()
                .map(page -> PlainTextComponentSerializer.plainText().serialize(page))
                .collect(Collectors.joining("\n"))
                .trim();
    }
    
    /**
     * Check if a player has an active book input session.
     */
    public boolean hasPendingInput(UUID playerId) {
        return activeSessions.containsKey(playerId);
    }
    
    /**
     * Cancel any pending book input for a player.
     * Restores Book of Courage if it was suspended.
     */
    public void cancelInput(UUID playerId) {
        BookInputSession session = activeSessions.remove(playerId);
        if (session != null) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                restorePlayerState(player, session);
            }
        }
    }
    
    /**
     * Clean up when player disconnects.
     * Note: We don't need to restore items since player is disconnecting.
     */
    public void handlePlayerQuit(UUID playerId) {
        activeSessions.remove(playerId);
    }
    
    /**
     * Shutdown the manager.
     * Restores Book of Courage for all active sessions.
     */
    public void shutdown() {
        // Restore items for all active sessions
        for (Map.Entry<UUID, BookInputSession> entry : activeSessions.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null && player.isOnline()) {
                restorePlayerState(player, entry.getValue());
            }
        }
        activeSessions.clear();
    }
    
    /**
     * Check if this manager is available (always true for book input).
     */
    public boolean isAvailable() {
        return true;
    }
    
    /**
     * Inner class to hold book input session data.
     */
    public static class BookInputSession {
        private final UUID playerId;
        private final BiConsumer<Player, String> callback;
        private final ItemStack previousItem;
        private final int previousSlot;
        private final ItemStack suspendedBookOfCourage;
        private final long createdAt;
        
        public BookInputSession(UUID playerId, BiConsumer<Player, String> callback, 
                               ItemStack previousItem, int previousSlot,
                               ItemStack suspendedBookOfCourage) {
            this.playerId = playerId;
            this.callback = callback;
            this.previousItem = previousItem;
            this.previousSlot = previousSlot;
            this.suspendedBookOfCourage = suspendedBookOfCourage;
            this.createdAt = System.currentTimeMillis();
        }
        
        public UUID getPlayerId() {
            return playerId;
        }
        
        public BiConsumer<Player, String> getCallback() {
            return callback;
        }
        
        public ItemStack getPreviousItem() {
            return previousItem;
        }
        
        public int getPreviousSlot() {
            return previousSlot;
        }
        
        public ItemStack getSuspendedBookOfCourage() {
            return suspendedBookOfCourage;
        }
        
        public long getCreatedAt() {
            return createdAt;
        }
    }
}
