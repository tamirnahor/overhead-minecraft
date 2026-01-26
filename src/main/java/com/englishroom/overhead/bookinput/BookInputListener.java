package com.englishroom.overhead.bookinput;

import com.englishroom.overhead.verification.VerificationManager;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Listener for book edit events.
 * Captures when a player finishes editing a writable book.
 * Also handles verification book submissions.
 */
public class BookInputListener implements Listener {
    
    private final BookInputManager manager;
    private final Logger logger;
    
    // VerificationManager reference for handling verification books
    private VerificationManager verificationManager;
    
    public BookInputListener(BookInputManager manager, Logger logger) {
        this.manager = manager;
        this.logger = logger;
    }
    
    /**
     * Set the VerificationManager reference for handling verification books.
     */
    public void setVerificationManager(VerificationManager verificationManager) {
        this.verificationManager = verificationManager;
    }
    
    /**
     * Handle when a player edits or signs a book.
     * This fires when:
     * - Player clicks "Done" button (isSigning = false)
     * - Player clicks "Sign and Close" button (isSigning = true)
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerEditBook(PlayerEditBookEvent event) {
        Player player = event.getPlayer();
        
        logger.info("[BookInput] PlayerEditBookEvent fired for " + player.getName() + 
                    ", isSigning=" + event.isSigning() + 
                    ", hasPending=" + manager.hasPendingInput(player.getUniqueId()));
        
        // Check if this is a verification book
        if (verificationManager != null && verificationManager.isInVerificationMode(player.getUniqueId())) {
            BookMeta newMeta = event.getNewBookMeta();
            String text = extractTextFromBook(newMeta);
            
            logger.info("[BookInput] Verification book submitted by " + player.getName() + ": " + text);
            
            // Cancel the event
            event.setCancelled(true);
            
            // Forward to verification manager
            verificationManager.handleBookSubmit(player, text);
            return;
        }
        
        // Check if this player has a pending book input session (normal book input)
        if (!manager.hasPendingInput(player.getUniqueId())) {
            logger.info("[BookInput] No pending session for " + player.getName() + ", ignoring");
            return;
        }
        
        // Get the new book content
        BookMeta newMeta = event.getNewBookMeta();
        boolean isSigning = event.isSigning();
        
        logger.info("[BookInput] Processing book edit for " + player.getName() + 
                    ", pages=" + (newMeta != null ? newMeta.getPageCount() : 0));
        
        // Cancel the event to prevent the book from actually being modified
        // We just want to capture the text
        event.setCancelled(true);
        
        // Handle the book edit
        manager.handleBookEdit(player, newMeta, isSigning);
    }
    
    /**
     * Extract plain text from all book pages.
     */
    private String extractTextFromBook(BookMeta meta) {
        if (meta == null) {
            return "";
        }
        
        if (meta.pages().isEmpty()) {
            return "";
        }
        
        return meta.pages().stream()
                .map(page -> PlainTextComponentSerializer.plainText().serialize(page))
                .collect(Collectors.joining("\n"))
                .trim();
    }
    
    /**
     * Prevent dropping the writable book during active input sessions.
     * This prevents players from throwing the book away before completing input.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        ItemStack droppedItem = event.getItemDrop().getItemStack();
        
        // Check if this is a writable book being dropped during an active session
        if (droppedItem.getType() == Material.WRITABLE_BOOK) {
            // Check if player is in verification mode
            if (verificationManager != null && verificationManager.isInVerificationMode(player.getUniqueId())) {
                event.setCancelled(true);
                logger.info("[BookInput] Blocked drop of verification book for " + player.getName());
                return;
            }
            
            // Check if player has a pending book input session
            if (manager.hasPendingInput(player.getUniqueId())) {
                event.setCancelled(true);
                logger.info("[BookInput] Blocked drop of input book for " + player.getName());
                return;
            }
        }
    }
    
    /**
     * Clean up when player disconnects.
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        manager.handlePlayerQuit(event.getPlayer().getUniqueId());
    }
}

