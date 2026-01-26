package com.englishroom.overhead.book;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.bookinput.BookInputManager;
import com.englishroom.overhead.lesson.service.LessonService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.UUID;

/**
 * Listener for Book of Courage events.
 * Prevents players from moving, dropping, or losing the book.
 * 
 * Coordinates with BookInputManager to allow temporary book replacement
 * during text input sessions.
 */
public class BookListener implements Listener {
    
    private final OverheadCursorPlugin plugin;
    private final BookOfCourage bookManager;
    private final BookGUIManager guiManager;
    private LessonService lessonService;
    private BookInputManager bookInputManager;
    private BukkitTask ensureBookTask;
    
    public BookListener(OverheadCursorPlugin plugin, BookOfCourage bookManager, BookGUIManager guiManager) {
        this.plugin = plugin;
        this.bookManager = bookManager;
        this.guiManager = guiManager;
    }
    
    /**
     * Set the LessonService for checking if players are in lessons.
     */
    public void setLessonService(LessonService lessonService) {
        this.lessonService = lessonService;
    }
    
    /**
     * Set the BookInputManager for checking if players have active book input sessions.
     * This prevents the ensure task from interfering with book input.
     */
    public void setBookInputManager(BookInputManager bookInputManager) {
        this.bookInputManager = bookInputManager;
    }
    
    /**
     * Start the periodic book check task.
     */
    public void startEnsureTask() {
        if (!bookManager.isEnabled()) return;
        
        // Run every 5 seconds (100 ticks) to ensure all players have the book
        ensureBookTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                UUID playerId = player.getUniqueId();
                
                // Skip players with active book input sessions
                // This prevents recreating Book of Courage while player is writing
                if (this.bookInputManager != null && this.bookInputManager.hasPendingInput(playerId)) {
                    continue;
                }
                
                // Skip players in lessons or arenas
                if (this.lessonService != null) {
                    // Skip if player is currently in an active arena (question or options)
                    // This prevents the book from being recreated during arena sessions
                    if (this.lessonService.isPlayerInActiveArena(playerId)) {
                        continue;
                    }
                    
                    // Skip if player is a student in a lesson
                    if (this.lessonService.findTeacherForStudent(playerId).isPresent()) {
                        continue;
                    }
                    // Skip if player is a teacher with an active lesson
                    if (this.lessonService.getSession(playerId).isPresent()) {
                        continue;
                    }
                }
                bookManager.ensureBook(player);
            }
        }, 100L, 100L);
    }
    
    /**
     * Stop the periodic book check task.
     */
    public void stopEnsureTask() {
        if (ensureBookTask != null) {
            ensureBookTask.cancel();
            ensureBookTask = null;
        }
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!bookManager.isEnabled()) return;
        
        // Give book after a short delay to ensure inventory is ready
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (event.getPlayer().isOnline()) {
                bookManager.giveBook(event.getPlayer());
            }
        }, 10L);
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        if (!bookManager.isEnabled()) return;
        
        // Give book after respawn
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (event.getPlayer().isOnline()) {
                bookManager.giveBook(event.getPlayer());
            }
        }, 5L);
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!bookManager.isEnabled()) return;
        
        // Remove the book from death drops
        event.getDrops().removeIf(bookManager::isBookOfCourage);
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        if (!bookManager.isEnabled()) return;
        
        // Prevent dropping the book
        if (bookManager.isBookOfCourage(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!bookManager.isEnabled()) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        
        UUID playerId = player.getUniqueId();
        
        // Allow all inventory operations if player has active book input session
        if (this.bookInputManager != null && this.bookInputManager.hasPendingInput(playerId)) {
            return;
        }
        
        // Check if clicking on the book slot in player inventory
        ItemStack currentItem = event.getCurrentItem();
        ItemStack cursorItem = event.getCursor();
        
        // Prevent clicking on the book
        if (bookManager.isBookOfCourage(currentItem)) {
            // Allow clicking on it in the book's GUI menus
            String title = getInventoryTitle(event);
            if (isBookGUI(title)) {
                return; // Let the GUI handler deal with it
            }
            event.setCancelled(true);
            return;
        }
        
        // Prevent placing anything in the book slot
        int bookSlot = bookManager.getBookSlot();
        if (event.getSlotType() == InventoryType.SlotType.QUICKBAR) {
            // Check if trying to place item in book slot
            if (event.getSlot() == bookSlot) {
                // Allow if it's the book itself
                if (!bookManager.isBookOfCourage(cursorItem)) {
                    event.setCancelled(true);
                }
            }
        }
        
        // Prevent shift-clicking the book
        if (event.isShiftClick() && bookManager.isBookOfCourage(currentItem)) {
            event.setCancelled(true);
        }
        
        // Prevent number key swaps with the book slot
        if (event.getClick().name().contains("NUMBER_KEY")) {
            int hotbarSlot = event.getHotbarButton();
            if (hotbarSlot == bookSlot) {
                event.setCancelled(true);
            }
            // Also check if the clicked slot contains the book
            ItemStack hotbarItem = player.getInventory().getItem(hotbarSlot);
            if (bookManager.isBookOfCourage(hotbarItem)) {
                event.setCancelled(true);
            }
        }
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!bookManager.isEnabled()) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        
        // Allow all inventory operations if player has active book input session
        if (this.bookInputManager != null && this.bookInputManager.hasPendingInput(player.getUniqueId())) {
            return;
        }
        
        // Prevent dragging the book
        if (bookManager.isBookOfCourage(event.getOldCursor())) {
            event.setCancelled(true);
            return;
        }
        
        // Prevent dragging into the book slot
        int bookSlot = bookManager.getBookSlot();
        if (event.getInventorySlots().contains(bookSlot)) {
            event.setCancelled(true);
        }
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerSwapHandItems(PlayerSwapHandItemsEvent event) {
        if (!bookManager.isEnabled()) return;
        
        // Allow swap if player has active book input session
        if (this.bookInputManager != null && this.bookInputManager.hasPendingInput(event.getPlayer().getUniqueId())) {
            return;
        }
        
        // Prevent swapping the book to offhand
        if (bookManager.isBookOfCourage(event.getMainHandItem()) ||
            bookManager.isBookOfCourage(event.getOffHandItem())) {
            event.setCancelled(true);
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (!bookManager.isEnabled()) return;
        
        // Check for right-click with the book
        if (event.getAction() != Action.RIGHT_CLICK_AIR && 
            event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        
        ItemStack item = event.getItem();
        if (item == null || !bookManager.isBookOfCourage(item)) {
            return;
        }
        
        // Cancel the event (prevent placing, etc.)
        event.setCancelled(true);
        
        // Check if the player is in a lesson - if so, don't open the book
        if (this.lessonService != null) {
            Player player = event.getPlayer();
            UUID playerId = player.getUniqueId();
            
            // Check if player is a student in a lesson
            if (this.lessonService.findTeacherForStudent(playerId).isPresent()) {
                player.sendMessage(org.bukkit.ChatColor.RED + "לא ניתן להשתמש בספר האומץ בזמן שיעור.");
                return;
            }
            
            // Check if player is a teacher with an active lesson
            if (this.lessonService.getSession(playerId).isPresent()) {
                player.sendMessage(org.bukkit.ChatColor.RED + "לא ניתן להשתמש בספר האומץ בזמן שיעור.");
                return;
            }
        }
        
        // Open the Book of Courage GUI
        guiManager.openMainGUI(event.getPlayer());
    }
    
    /**
     * Get inventory title as string.
     */
    private String getInventoryTitle(InventoryClickEvent event) {
        try {
            return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                    .plainText().serialize(event.getView().title());
        } catch (Exception e) {
            return "";
        }
    }
    
    /**
     * Check if this is one of our book GUIs.
     */
    private boolean isBookGUI(String title) {
        return title.contains("Book of Courage") ||
               title.contains("Courage Quests") ||
               title.contains("טלפורט") ||
               title.contains("פרסים ממתינים") ||
               title.contains("הקוסמטיקה שלי");
    }
}
