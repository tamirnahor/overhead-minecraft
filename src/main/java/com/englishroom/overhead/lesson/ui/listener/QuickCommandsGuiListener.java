package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.bookinput.BookInputManager;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.session.StepStatus;
import com.englishroom.overhead.lesson.ui.gui.ParticipantsGui;
import com.englishroom.overhead.lesson.ui.gui.QuickCommandsGui;
import com.englishroom.overhead.lesson.ui.gui.StepGui;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.persistence.PersistentDataType;

/**
 * Listener for Quick Commands GUI interactions.
 * Handles teacher commands like step completion with notes.
 * 
 * Supports both book input (preferred) and chat input (fallback) for note collection.
 */
public final class QuickCommandsGuiListener implements Listener {
    private final LessonService lessonService;
    private final QuickCommandsGui gui;
    private final ParticipantsGui participantsGui;
    private final StepGui stepGui;
    
    // Book input manager for writable book GUI text input
    private BookInputManager bookInputManager;
    
    // Fallback: Chat-based input tracking (used if BookInputManager not available)
    private final Set<UUID> pendingPartialNote = new HashSet<UUID>();
    private final Set<UUID> pendingCompleteNote = new HashSet<UUID>();

    public QuickCommandsGuiListener(LessonService lessonService, QuickCommandsGui gui, ParticipantsGui participantsGui, StepGui stepGui) {
        this.lessonService = lessonService;
        this.gui = gui;
        this.participantsGui = participantsGui;
        this.stepGui = stepGui;
    }
    
    /**
     * Set the BookInputManager for writable book GUI text input.
     * This is the preferred method for collecting notes.
     */
    public void setBookInputManager(BookInputManager bookInputManager) {
        this.bookInputManager = bookInputManager;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        if (event.getView() == null || event.getView().getTitle() == null) {
            return;
        }
        if (!"פקודות מהירות".equals(event.getView().getTitle())) {
            return;
        }
        event.setCancelled(true);
        Player teacher = (Player)event.getWhoClicked();
        if (!teacher.isOnline()) {
            return;
        }
        if (!teacher.hasPermission("lesson.teacher")) {
            return;
        }
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (!sessionOpt.isPresent()) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל." + ChatColor.GRAY + " פקודות אלו זמינות רק בזמן שיעור.");
            return;
        }
        LessonSession session = sessionOpt.get();
        if (!session.getTeacherId().equals(teacher.getUniqueId())) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אתה לא המורה של השיעור הזה.");
            return;
        }
        if (event.getCurrentItem() == null || event.getCurrentItem().getType().isAir() || event.getCurrentItem().getItemMeta() == null) {
            return;
        }
        if (event.getClick() != ClickType.RIGHT) {
            return;
        }
        String cmd = (String)event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(this.gui.getCommandKey(), PersistentDataType.STRING);
        if (cmd == null || cmd.trim().isEmpty()) {
            return;
        }
        switch (cmd) {
            case "complete-step": {
                teacher.closeInventory();
                openNoteInput(teacher, "complete");
                break;
            }
            case "partial-step": {
                teacher.closeInventory();
                openNoteInput(teacher, "partial");
                break;
            }
            case "prev-step": {
                this.lessonService.previousStep(teacher.getUniqueId());
                break;
            }
            case "next-step": {
                this.lessonService.nextStep(teacher.getUniqueId(), "");
                break;
            }
            case "open-book": {
                this.lessonService.openLessonBook(teacher);
                break;
            }
            case "open-step-gui": {
                teacher.openInventory(this.stepGui.build(session));
                break;
            }
            case "open-participants": {
                teacher.openInventory(this.participantsGui.build(session));
                break;
            }
            case "next-student": {
                this.lessonService.nextStudent(teacher.getUniqueId());
                break;
            }
            case "reset-cycle": {
                this.lessonService.resetCurrentStepTimer(teacher.getUniqueId());
                break;
            }
            default: {
                teacher.sendMessage(ChatColor.YELLOW + "פקודה לא מוכרת: " + cmd);
                teacher.closeInventory();
            }
        }
    }
    
    /**
     * Open note input for the teacher.
     * Uses book input if available, falls back to chat input.
     * 
     * @param teacher The teacher player
     * @param type "complete" or "partial"
     */
    private void openNoteInput(Player teacher, String type) {
        if (bookInputManager != null && bookInputManager.isAvailable()) {
            // Use book input (preferred)
            openBookNoteInput(teacher, type);
        } else {
            // Fallback to chat input
            openChatNoteInput(teacher, type);
        }
    }
    
    /**
     * Open book GUI for note input.
     */
    private void openBookNoteInput(Player teacher, String type) {
        String prompt = type.equals("complete") ? "שלב מלא" : "שלב חלקי";
        teacher.sendMessage(ChatColor.YELLOW + "כתוב הערה ל" + prompt + ":");
        
        // Schedule book input with a small delay to let inventory close
        Bukkit.getScheduler().runTaskLater(
            Bukkit.getPluginManager().getPlugin("OverheadCursor"),
            () -> {
                boolean opened = bookInputManager.openBookInput(teacher, "הכנס הערה", (player, text) -> {
                    // Handle the note submission
                    handleNoteSubmission(player, type, text);
                });
                
                if (!opened) {
                    // Book input failed, fallback to chat
                    openChatNoteInput(teacher, type);
                }
            },
            3L
        );
    }
    
    /**
     * Open chat input for note (fallback).
     */
    private void openChatNoteInput(Player teacher, String type) {
        if (type.equals("complete")) {
            this.pendingCompleteNote.add(teacher.getUniqueId());
            teacher.sendMessage(ChatColor.YELLOW + "הקלד את ההערה לשלב מלא:");
        } else {
            this.pendingPartialNote.add(teacher.getUniqueId());
            teacher.sendMessage(ChatColor.YELLOW + "הקלד את ההערה לשלב חלקי:");
        }
    }
    
    /**
     * Handle note submission from either book or chat input.
     */
    private void handleNoteSubmission(Player player, String type, String note) {
        if (note == null || note.trim().isEmpty()) {
            player.sendMessage(ChatColor.GRAY + "לא נכתבה הערה. הפעולה בוטלה.");
            return;
        }
        
        String trimmedNote = note.trim();
        
        if (type.equals("complete")) {
            this.lessonService.nextStep(player.getUniqueId(), trimmedNote);
        } else {
            this.lessonService.nextStepWithStatus(player.getUniqueId(), StepStatus.PARTIAL, trimmedNote);
        }
        
        // Reopen the lesson book after note submission
        this.lessonService.getSession(player.getUniqueId())
            .ifPresent(session -> this.lessonService.openLessonBook(player));
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        
        // Handle chat-based fallback input
        if (this.pendingPartialNote.contains(player.getUniqueId())) {
            event.setCancelled(true);
            String note = event.getMessage();
            this.pendingPartialNote.remove(player.getUniqueId());
            
            // Handle on main thread
            Bukkit.getScheduler().runTask(
                Bukkit.getPluginManager().getPlugin("OverheadCursor"),
                () -> handleNoteSubmission(player, "partial", note)
            );
        } else if (this.pendingCompleteNote.contains(player.getUniqueId())) {
            event.setCancelled(true);
            String note = event.getMessage();
            this.pendingCompleteNote.remove(player.getUniqueId());
            
            // Handle on main thread
            Bukkit.getScheduler().runTask(
                Bukkit.getPluginManager().getPlugin("OverheadCursor"),
                () -> handleNoteSubmission(player, "complete", note)
            );
        }
    }
    
    /**
     * Clear all pending chat inputs for a player (used when starting excellent round).
     */
    public void clearPendingInputs(UUID playerId) {
        this.pendingPartialNote.remove(playerId);
        this.pendingCompleteNote.remove(playerId);
        
        // Also cancel any pending book input
        if (bookInputManager != null) {
            bookInputManager.cancelInput(playerId);
        }
    }
    
    /**
     * Check if player has any pending inputs.
     */
    public boolean hasPendingInputs(UUID playerId) {
        if (this.pendingPartialNote.contains(playerId) || this.pendingCompleteNote.contains(playerId)) {
            return true;
        }
        // Also check for pending book input
        if (bookInputManager != null && bookInputManager.hasPendingInput(playerId)) {
            return true;
        }
        return false;
    }
}
