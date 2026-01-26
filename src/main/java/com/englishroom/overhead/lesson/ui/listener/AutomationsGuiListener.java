package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.bookinput.BookInputManager;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.ui.gui.AutomationsGui;
import com.englishroom.overhead.lesson.ui.gui.StudentDetailGui;
import com.englishroom.overhead.lesson.session.LessonSession;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;

/**
 * GUI listener for the Automations feature.
 * Supports book input (preferred) and chat input (fallback) for note collection.
 * Uses a GUI with red/green wool for confirmation instead of chat.
 */
public final class AutomationsGuiListener implements Listener {
    
    private static final String CONFIRMATION_GUI_TITLE = "אישור אוטומציה";
    
    private final LessonService lessonService;
    private final AutomationsGui gui;
    private final StudentDetailGui studentDetailGui;
    private final Plugin plugin;
    
    // Book input manager for writable book GUI text input
    private BookInputManager bookInputManager;
    
    // Track pending automation selections
    private final Map<UUID, PendingAutomation> pendingAutomations = new HashMap<>();
    
    public static class PendingAutomation {
        public final String automationId;
        public final UUID studentId;
        public final String automationLabel;
        public boolean awaitingNote;
        public boolean awaitingConfirmation;
        public String note;
        
        public PendingAutomation(String automationId, UUID studentId, String automationLabel) {
            this.automationId = automationId;
            this.studentId = studentId;
            this.automationLabel = automationLabel;
            this.awaitingNote = true;
            this.awaitingConfirmation = false;
            this.note = null;
        }
    }

    public AutomationsGuiListener(LessonService lessonService, AutomationsGui gui, 
                                   StudentDetailGui studentDetailGui, Plugin plugin) {
        this.lessonService = lessonService;
        this.gui = gui;
        this.studentDetailGui = studentDetailGui;
        this.plugin = plugin;
    }
    
    /**
     * Set the BookInputManager for writable book GUI text input.
     * When set, automation notes will use book input instead of chat.
     */
    public void setBookInputManager(BookInputManager bookInputManager) {
        this.bookInputManager = bookInputManager;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player teacher)) {
            return;
        }
        if (!teacher.isOnline() || !teacher.hasPermission("lesson.teacher")) {
            return;
        }
        if (event.getView() == null || event.getView().getTitle() == null) {
            return;
        }
        
        String title = event.getView().getTitle();
        
        // Handle Automations GUI
        if (AutomationsGui.TITLE.equals(title)) {
            handleAutomationsGuiClick(event, teacher);
            return;
        }
        
        // Handle Confirmation GUI
        if (CONFIRMATION_GUI_TITLE.equals(title)) {
            handleConfirmationGuiClick(event, teacher);
            return;
        }
    }
    
    /**
     * Handle clicks in the Automations GUI.
     */
    private void handleAutomationsGuiClick(InventoryClickEvent event, Player teacher) {
        event.setCancelled(true);
        
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir() || clicked.getItemMeta() == null) {
            return;
        }
        
        if (event.getClick() != ClickType.RIGHT) {
            return;
        }
        
        // Check for back button
        if (clicked.getType() == Material.BARRIER) {
            String studentIdStr = clicked.getItemMeta().getPersistentDataContainer()
                .get(this.gui.getStudentKey(), PersistentDataType.STRING);
            if (studentIdStr != null) {
                UUID studentId = UUID.fromString(studentIdStr);
                Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
                if (sessionOpt.isPresent()) {
                    teacher.openInventory(this.studentDetailGui.build(sessionOpt.get(), studentId));
                } else {
                    teacher.closeInventory();
                }
            }
            return;
        }
        
        // Get automation and student IDs
        String automationId = clicked.getItemMeta().getPersistentDataContainer()
            .get(this.gui.getAutomationKey(), PersistentDataType.STRING);
        String studentIdStr = clicked.getItemMeta().getPersistentDataContainer()
            .get(this.gui.getStudentKey(), PersistentDataType.STRING);
        
        if (automationId == null || studentIdStr == null) {
            return;
        }
        
        UUID studentId = UUID.fromString(studentIdStr);
        AutomationsGui.AutomationEntry automation = this.gui.getAutomation(automationId);
        
        if (automation == null) {
            teacher.sendMessage(ChatColor.RED + "אוטומציה לא נמצאה.");
            return;
        }
        
        teacher.closeInventory();
        
        // Store pending automation
        PendingAutomation pending = new PendingAutomation(automationId, studentId, automation.label);
        this.pendingAutomations.put(teacher.getUniqueId(), pending);
        
        // Show context message
        Player student = Bukkit.getPlayer(studentId);
        String studentName = student != null ? student.getName() : "לא ידוע";
        
        teacher.sendMessage("");
        teacher.sendMessage(ChatColor.GOLD + "═══════════════════════════════");
        teacher.sendMessage(ChatColor.YELLOW + "  אוטומציה: " + ChatColor.WHITE + automation.label);
        teacher.sendMessage(ChatColor.YELLOW + "  תלמיד: " + ChatColor.WHITE + studentName);
        teacher.sendMessage(ChatColor.GRAY + "  " + automation.description);
        teacher.sendMessage(ChatColor.GOLD + "═══════════════════════════════");
        
        // Use book input if available, otherwise fallback to chat
        if (bookInputManager != null && bookInputManager.isAvailable()) {
            openBookNoteInput(teacher, automation.label);
        } else {
            openChatNoteInput(teacher);
        }
    }
    
    /**
     * Open book GUI for automation note input.
     */
    private void openBookNoteInput(Player teacher, String automationLabel) {
        teacher.sendMessage(ChatColor.AQUA + "  כתוב הערה לאוטומציה:");
        teacher.sendMessage("");
        
        // Schedule book input with a small delay to let inventory close
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            PendingAutomation pending = pendingAutomations.get(teacher.getUniqueId());
            if (pending == null) {
                return; // Cancelled
            }
            
            boolean opened = bookInputManager.openBookInput(teacher, "הכנס הערה", (player, text) -> {
                PendingAutomation p = pendingAutomations.get(player.getUniqueId());
                if (p == null) {
                    return; // Cancelled
                }
                
                if (text == null || text.trim().isEmpty()) {
                    player.sendMessage(ChatColor.GRAY + "לא נכתבה הערה. האוטומציה בוטלה.");
                    pendingAutomations.remove(player.getUniqueId());
                    return;
                }
                
                // Store note and open confirmation GUI
                p.note = text.trim();
                p.awaitingNote = false;
                p.awaitingConfirmation = true;
                
                // Open confirmation GUI on main thread
                Bukkit.getScheduler().runTask(plugin, () -> {
                    openConfirmationGui(player, p);
                });
            });
            
            if (!opened) {
                // Book input failed, fallback to chat
                openChatNoteInput(teacher);
            }
        }, 3L);
    }
    
    /**
     * Open chat input for automation note (fallback).
     */
    private void openChatNoteInput(Player teacher) {
        teacher.sendMessage(ChatColor.AQUA + "  הקלד את ההערה בצ'אט:");
        
        // Send clickable cancel button using Adventure API
        Component cancelButton = Component.text("  [")
            .color(NamedTextColor.DARK_GRAY)
            .append(Component.text("בטל")
                .color(NamedTextColor.RED)
                .decorate(TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/lesson cancelautomation")))
            .append(Component.text("]").color(NamedTextColor.DARK_GRAY));
        
        teacher.sendMessage(cancelButton);
        teacher.sendMessage("");
    }
    
    /**
     * Open the confirmation GUI with red/green wool.
     */
    private void openConfirmationGui(Player teacher, PendingAutomation pending) {
        Inventory confirmGui = Bukkit.createInventory(null, 9, Component.text(CONFIRMATION_GUI_TITLE)
                .color(NamedTextColor.GOLD)
                .decoration(TextDecoration.BOLD, true));
        
        // Fill with gray glass panes
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        if (fillerMeta != null) {
            fillerMeta.displayName(Component.empty());
            filler.setItemMeta(fillerMeta);
        }
        for (int i = 0; i < 9; i++) {
            confirmGui.setItem(i, filler);
        }
        
        // Green wool - Confirm (slot 2)
        ItemStack confirmItem = new ItemStack(Material.GREEN_WOOL);
        ItemMeta confirmMeta = confirmItem.getItemMeta();
        if (confirmMeta != null) {
            confirmMeta.displayName(Component.text("אישור")
                    .color(NamedTextColor.GREEN)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            confirmMeta.lore(List.of(
                    Component.text("לחץ לאישור ושליחה")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            confirmItem.setItemMeta(confirmMeta);
        }
        confirmGui.setItem(2, confirmItem);
        
        // Info item - Show note preview (slot 4)
        ItemStack infoItem = new ItemStack(Material.PAPER);
        ItemMeta infoMeta = infoItem.getItemMeta();
        if (infoMeta != null) {
            infoMeta.displayName(Component.text("ההערה שנכתבה:")
                    .color(NamedTextColor.YELLOW)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            
            // Truncate note if too long for lore
            String notePreview = pending.note;
            if (notePreview.length() > 50) {
                notePreview = notePreview.substring(0, 47) + "...";
            }
            
            infoMeta.lore(List.of(
                    Component.text(notePreview)
                            .color(NamedTextColor.WHITE)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            infoItem.setItemMeta(infoMeta);
        }
        confirmGui.setItem(4, infoItem);
        
        // Red wool - Cancel (slot 6)
        ItemStack cancelItem = new ItemStack(Material.RED_WOOL);
        ItemMeta cancelMeta = cancelItem.getItemMeta();
        if (cancelMeta != null) {
            cancelMeta.displayName(Component.text("ביטול")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            cancelMeta.lore(List.of(
                    Component.text("לחץ לביטול")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            cancelItem.setItemMeta(cancelMeta);
        }
        confirmGui.setItem(6, cancelItem);
        
        teacher.openInventory(confirmGui);
    }
    
    /**
     * Handle clicks in the Confirmation GUI.
     */
    private void handleConfirmationGuiClick(InventoryClickEvent event, Player teacher) {
        event.setCancelled(true);
        
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) {
            return;
        }
        
        PendingAutomation pending = pendingAutomations.get(teacher.getUniqueId());
        if (pending == null || !pending.awaitingConfirmation) {
            teacher.closeInventory();
            return;
        }
        
        if (clicked.getType() == Material.GREEN_WOOL) {
            // Confirm - execute automation
            teacher.closeInventory();
            pendingAutomations.remove(teacher.getUniqueId());
            
            String command = "overhead send " + pending.automationId + " " + pending.note;
            teacher.performCommand(command);
            teacher.sendMessage(ChatColor.GREEN + "האוטומציה נשלחה בהצלחה!");
            
        } else if (clicked.getType() == Material.RED_WOOL) {
            // Cancel
            teacher.closeInventory();
            pendingAutomations.remove(teacher.getUniqueId());
            teacher.sendMessage(ChatColor.RED + "האוטומציה בוטלה.");
        }
    }
    
    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        
        PendingAutomation pending = this.pendingAutomations.get(playerId);
        if (pending == null) {
            return;
        }
        
        String message = event.getMessage().trim();
        
        // Handle cancel
        if (message.equalsIgnoreCase("cancel") || message.equalsIgnoreCase("בטל")) {
            event.setCancelled(true);
            this.pendingAutomations.remove(playerId);
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                player.sendMessage(ChatColor.RED + "האוטומציה בוטלה.");
            });
            return;
        }
        
        // Only handle chat input if awaiting note (fallback mode)
        if (pending.awaitingNote) {
            event.setCancelled(true);
            pending.note = message;
            pending.awaitingNote = false;
            pending.awaitingConfirmation = true;
            
            // Open confirmation GUI on main thread
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                openConfirmationGui(player, pending);
            });
        }
        // Note: awaitingConfirmation is now handled by GUI, not chat
    }
    
    public void cancelPendingAutomation(UUID teacherId) {
        PendingAutomation pending = this.pendingAutomations.remove(teacherId);
        if (pending != null) {
            Player teacher = Bukkit.getPlayer(teacherId);
            if (teacher != null) {
                teacher.closeInventory();
                teacher.sendMessage(ChatColor.RED + "האוטומציה בוטלה.");
                
                // Cancel any pending book input
                if (bookInputManager != null) {
                    bookInputManager.cancelInput(teacherId);
                }
            }
        }
    }
    
    public boolean hasPendingAutomation(UUID teacherId) {
        return this.pendingAutomations.containsKey(teacherId);
    }
}
