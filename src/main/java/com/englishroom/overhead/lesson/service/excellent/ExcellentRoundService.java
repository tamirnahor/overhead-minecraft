package com.englishroom.overhead.lesson.service.excellent;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.lesson.repository.ExcellenceRepository;
import com.englishroom.overhead.lesson.repository.ExcellenceRepository.ExcellenceValue;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import com.englishroom.overhead.bookinput.BookInputManager;
import com.englishroom.overhead.email.EmailTemplateManager;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for managing the Excellent Round feature.
 * Supports book input (preferred) and chat input (fallback) for note collection.
 */
public class ExcellentRoundService {

    private static final String WEBHOOK_URL = "https://services.leadconnectorhq.com/hooks/fas7MZ5zACCzwgYya1lm/webhook-trigger/c7bd34a8-633a-49b8-927c-be961a96054a";
    private static final String GUI_TITLE_PREFIX = "מצטיין: ";

    private final Plugin plugin;
    private final LessonService lessonService;
    private final ExcellenceRepository excellenceRepository;
    private final OverheadCursorPlugin overheadPlugin;
    
    // Book input manager for writable book GUI text input
    private BookInputManager bookInputManager;

    // Track active excellent rounds: teacher UUID -> ExcellentRoundState
    private final Map<UUID, ExcellentRoundState> activeRounds = new ConcurrentHashMap<>();

    // Track teachers waiting for note input after selecting an excellence value
    private final Map<UUID, PendingExcellentNote> pendingNotes = new ConcurrentHashMap<>();

    public ExcellentRoundService(Plugin plugin, LessonService lessonService, ExcellenceRepository excellenceRepository) {
        this.plugin = plugin;
        this.lessonService = lessonService;
        this.excellenceRepository = excellenceRepository;
        this.overheadPlugin = (plugin instanceof OverheadCursorPlugin) ? (OverheadCursorPlugin) plugin : null;
    }
    
    /**
     * Set the BookInputManager for writable book GUI text input.
     * When set, excellence notes will use book input instead of chat.
     */
    public void setBookInputManager(BookInputManager bookInputManager) {
        this.bookInputManager = bookInputManager;
    }

    /**
     * Start an excellent round for a teacher.
     */
    public boolean startExcellentRound(Player teacher) {
        UUID teacherId = teacher.getUniqueId();

        // Check if there's an active lesson
        Optional<LessonSession> sessionOpt = lessonService.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(Component.text("§cאין שיעור פעיל. התחל שיעור קודם."));
            return false;
        }

        LessonSession session = sessionOpt.get();
        List<UUID> students = session.getStudents();

        if (students.isEmpty()) {
            teacher.sendMessage(Component.text("§cאין תלמידים בשיעור."));
            return false;
        }

        // Clear all pending chat inputs before starting excellent round
        // This aborts any waiting commands (name change, phone change, automations, etc.)
        clearAllPendingChatInputs(teacherId);

        // Get lesson ID
        int lessonId = session.getLesson() != null ? session.getLesson().getId() : 0;

        // Create student cycle
        ExcellentRoundState state = new ExcellentRoundState(students, lessonId);
        activeRounds.put(teacherId, state);

        teacher.sendMessage(Component.text("§aהתחיל סבב מצטיינים עבור " + students.size() + " תלמידים."));

        // Open GUI for first student
        advanceToNextStudent(teacher);
        return true;
    }
    
    /**
     * Clear all pending chat inputs for a teacher.
     * This aborts any waiting commands when starting an excellent round.
     */
    private void clearAllPendingChatInputs(UUID teacherId) {
        if (overheadPlugin != null) {
            var lessonGuiManager = overheadPlugin.getLessonGuiManager();
            if (lessonGuiManager != null) {
                lessonGuiManager.clearAllPendingChatInputs(teacherId);
            }
        }
    }

    /**
     * Advance to the next student in the cycle.
     */
    public void advanceToNextStudent(Player teacher) {
        UUID teacherId = teacher.getUniqueId();
        ExcellentRoundState state = activeRounds.get(teacherId);

        if (state == null) {
            teacher.sendMessage(Component.text("§cאין סבב מצטיינים פעיל."));
            return;
        }

        UUID nextStudentId = state.getNextStudent();

        if (nextStudentId == null) {
            // Round complete
            teacher.sendMessage(Component.text("§aסבב המצטיינים הושלם!"));
            activeRounds.remove(teacherId);
            return;
        }

        state.setCurrentStudent(nextStudentId);

        // Teleport teacher to student if online (uses LessonService for proper knightslock handling)
        Player student = Bukkit.getPlayer(nextStudentId);
        if (student != null && student.isOnline()) {
            // Use lessonService to teleport - this handles knightslock (3 blocks away)
            lessonService.teleportTeacherToStudent(teacher, nextStudentId);
        }

        // Open the excellence GUI for this student
        openExcellenceGUI(teacher, nextStudentId);
    }

    /**
     * Open the excellence selection GUI for a student.
     */
    public void openExcellenceGUI(Player teacher, UUID studentId) {
        // Get student info
        String overheadName = "Unknown";
        String username = "Unknown";

        if (overheadPlugin != null) {
            overheadName = overheadPlugin.getStoredText(studentId);
            if (overheadName == null) overheadName = "NEW";
        }

        Player student = Bukkit.getPlayer(studentId);
        if (student != null) {
            username = student.getName();
        } else {
            // Try to get offline player name
            org.bukkit.OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(studentId);
            if (offlinePlayer.getName() != null) {
                username = offlinePlayer.getName();
            }
        }

        // Check if usernames are hidden
        boolean hideNames = lessonService.isNametagsHidden(teacher.getUniqueId());

        String guiTitle;
        if (hideNames) {
            guiTitle = GUI_TITLE_PREFIX + overheadName;
        } else {
            guiTitle = GUI_TITLE_PREFIX + overheadName + " (" + username + ")";
        }

        // Create 54-slot inventory (6 rows)
        Inventory gui = Bukkit.createInventory(null, 54, Component.text(guiTitle)
                .color(NamedTextColor.GOLD)
                .decoration(TextDecoration.BOLD, true));

        // Fill with gray glass panes as background
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        if (fillerMeta != null) {
            fillerMeta.displayName(Component.text(" "));
            filler.setItemMeta(fillerMeta);
        }
        for (int i = 0; i < gui.getSize(); i++) {
            gui.setItem(i, filler);
        }

        // Add excellence value items
        List<ExcellenceValue> values = excellenceRepository.getAllValues();
        int slot = 0;
        for (ExcellenceValue value : values) {
            if (slot >= 45) break; // Leave bottom row for navigation

            ItemStack item = new ItemStack(value.getMaterial());
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                // Display name is the Hebrew label (yellow bold)
                meta.displayName(Component.text(value.getHebrew())
                        .color(NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false)
                        .decoration(TextDecoration.BOLD, true));

                // Lore contains English label as description
                meta.lore(List.of(
                        Component.text(value.getLabel())
                                .color(NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false)
                ));

                item.setItemMeta(meta);
            }
            gui.setItem(slot, item);
            slot++;
        }

        // Add skip item at bottom right (slot 53)
        ItemStack skipItem = new ItemStack(Material.BARRIER);
        ItemMeta skipMeta = skipItem.getItemMeta();
        if (skipMeta != null) {
            skipMeta.displayName(Component.text("דלג")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            skipMeta.lore(List.of(
                    Component.text("Skipped")
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            skipItem.setItemMeta(skipMeta);
        }
        gui.setItem(53, skipItem);

        teacher.openInventory(gui);
    }

    /**
     * Handle click on an excellence value.
     * @param clickedLabel The label from the GUI item (now Hebrew after the swap)
     */
    public void handleExcellenceClick(Player teacher, String clickedLabel) {
        UUID teacherId = teacher.getUniqueId();
        ExcellentRoundState state = activeRounds.get(teacherId);

        if (state == null || state.getCurrentStudent() == null) {
            return;
        }

        UUID studentId = state.getCurrentStudent();

        // Get student info
        String overheadName = "Unknown";
        String username = "Unknown";

        if (overheadPlugin != null) {
            overheadName = overheadPlugin.getStoredText(studentId);
            if (overheadName == null) overheadName = "NEW";
        }

        Player student = Bukkit.getPlayer(studentId);
        if (student != null) {
            username = student.getName();
        } else {
            org.bukkit.OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(studentId);
            if (offlinePlayer.getName() != null) {
                username = offlinePlayer.getName();
            }
        }

        // Look up the ExcellenceValue to get both Hebrew and English labels
        // The clickedLabel is now Hebrew (after the GUI label swap)
        String hebrewLabel = clickedLabel;
        String englishLabel = clickedLabel; // fallback
        
        if (!"Skipped".equals(clickedLabel)) {
            for (ExcellenceValue value : excellenceRepository.getAllValues()) {
                if (value.getHebrew().equals(clickedLabel)) {
                    hebrewLabel = value.getHebrew();
                    englishLabel = value.getLabel();
                    break;
                }
            }
        }

        // Close the GUI
        teacher.closeInventory();

        // Store pending note state with both labels
        pendingNotes.put(teacherId, new PendingExcellentNote(studentId, hebrewLabel, englishLabel, overheadName, username, state.getLessonId()));

        // Show context message
        teacher.sendMessage(Component.text(""));
        teacher.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.GOLD));
        teacher.sendMessage(Component.text("  מצטיין " + hebrewLabel + " עבור " + overheadName)
                .color(NamedTextColor.YELLOW));
        teacher.sendMessage(Component.text("═══════════════════════════════")
                .color(NamedTextColor.GOLD));

        // Use book input if available, otherwise fallback to chat
        if (bookInputManager != null && bookInputManager.isAvailable()) {
            openBookNoteInput(teacher, hebrewLabel, overheadName);
        } else {
            openChatNoteInput(teacher);
        }
    }
    
    /**
     * Open book GUI for excellence note input.
     */
    private void openBookNoteInput(Player teacher, String hebrewLabel, String overheadName) {
        teacher.sendMessage(Component.text("  כתוב הערה עבור המצטיין:")
                .color(NamedTextColor.AQUA));
        teacher.sendMessage(Component.text(""));
        
        // Schedule book input with a small delay to let inventory close
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            boolean opened = bookInputManager.openBookInput(teacher, "הכנס הערת מצוינות", (player, text) -> {
                if (text == null || text.trim().isEmpty()) {
                    // Empty note - use empty string (not cancelled, just no note)
                    handleChatNote(player, "");
                } else {
                    handleChatNote(player, text.trim());
                }
            });
            
            if (!opened) {
                // Book input failed, fallback to chat
                openChatNoteInput(teacher);
            }
        }, 3L);
    }
    
    /**
     * Open chat input for excellence note (fallback).
     */
    private void openChatNoteInput(Player teacher) {
        // Send clickable cancel message
        TextComponent message = new TextComponent("  הקלד הערה בצ'אט או לחץ על ");
        message.setColor(net.md_5.bungee.api.ChatColor.GRAY);

        TextComponent cancel = new TextComponent("בטל");
        cancel.setColor(net.md_5.bungee.api.ChatColor.RED);
        cancel.setBold(true);
        cancel.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lesson cancelexcellent"));

        teacher.spigot().sendMessage(message, cancel);
        teacher.sendMessage(Component.text(""));
    }

    /**
     * Handle chat note for excellent award.
     */
    public boolean handleChatNote(Player teacher, String note) {
        UUID teacherId = teacher.getUniqueId();
        PendingExcellentNote pending = pendingNotes.remove(teacherId);

        if (pending == null) {
            return false;
        }

        // Show title to the student: Hebrew label in green, English label as subtitle
        Player student = Bukkit.getPlayer(pending.studentId);
        if (student != null && student.isOnline() && !"Skipped".equals(pending.hebrewLabel)) {
            // Hebrew label in green as title, English label as subtitle
            student.sendTitle(
                "§a§l" + pending.hebrewLabel,      // Green bold Hebrew
                "§7" + pending.englishLabel,       // Gray English subtitle
                10, 70, 20                         // fadeIn, stay, fadeOut ticks
            );
        }

        // Send webhook (use English label for the webhook as before)
        sendExcellentWebhook(
                pending.studentId,
                pending.overheadName,
                pending.username,
                pending.englishLabel,
                note,
                pending.lessonId
        );

        teacher.sendMessage(Component.text("§aמצטיין " + pending.hebrewLabel + " נשלח עבור " + pending.overheadName));

        // Advance to next student
        Bukkit.getScheduler().runTaskLater(plugin, () -> advanceToNextStudent(teacher), 20L);

        return true;
    }

    /**
     * Cancel excellent selection and reopen GUI.
     */
    public void cancelExcellentSelection(Player teacher) {
        UUID teacherId = teacher.getUniqueId();
        PendingExcellentNote pending = pendingNotes.remove(teacherId);

        if (pending != null) {
            teacher.sendMessage(Component.text("§eבוטל. חוזר לבחירת מצטיין."));
            openExcellenceGUI(teacher, pending.studentId);
        }
    }

    /**
     * Check if teacher has a pending note.
     */
    public boolean hasPendingNote(UUID teacherId) {
        return pendingNotes.containsKey(teacherId);
    }

    /**
     * Check if teacher has an active excellent round.
     */
    public boolean hasActiveRound(UUID teacherId) {
        return activeRounds.containsKey(teacherId);
    }

    /**
     * Get the current student for a teacher's excellent round.
     */
    public UUID getCurrentStudent(UUID teacherId) {
        ExcellentRoundState state = activeRounds.get(teacherId);
        return state != null ? state.getCurrentStudent() : null;
    }

    /**
     * Send the excellent webhook with HTML email content.
     */
    private void sendExcellentWebhook(UUID studentId, String overheadName, String username, 
                                      String excellenceLabel, String note, int lessonId) {
        String phone = "";
        String email = "";
        if (overheadPlugin != null) {
            phone = overheadPlugin.getStoredPhone(studentId);
            if (phone == null) phone = "";
            email = overheadPlugin.getStoredEmail(studentId);
            if (email == null) email = "";
        }
        
        // Build email HTML if we have an email address and template manager
        String emailSubject = "";
        String htmlBody = "";
        
        if (!email.isEmpty() && overheadPlugin != null) {
            EmailTemplateManager emailManager = overheadPlugin.getEmailTemplateManager();
            if (emailManager != null && emailManager.hasTemplate("excellence")) {
                String dashboardUrl = "https://www.futureacademy.co.il/dashboard/?UUID=" + studentId.toString();
                
                // Build template variables
                java.util.Map<String, String> variables = new java.util.HashMap<>();
                variables.put("overhead_name", overheadName);
                variables.put("username", username);
                variables.put("excellence_label", excellenceLabel);
                variables.put("excellence_reason", note);
                variables.put("dashboard_url", dashboardUrl);
                
                htmlBody = emailManager.render("excellence", variables);
                emailSubject = emailManager.getSubject("excellence", variables);
                
                if (htmlBody == null) {
                    htmlBody = "";
                    plugin.getLogger().warning("Failed to render excellence email template for " + username);
                }
            }
        } else if (email.isEmpty()) {
            // Notify OPs about missing email
            Bukkit.getScheduler().runTask(plugin, () -> {
                Component message = Component.text("⚠️ ", NamedTextColor.YELLOW)
                    .append(Component.text("שחקן ", NamedTextColor.GRAY))
                    .append(Component.text(username, NamedTextColor.GOLD))
                    .append(Component.text(" קיבל הצטיינות אבל אין לו אימייל מוגדר - מייל הצטיינות לא נשלח", NamedTextColor.GRAY));
                
                for (Player op : Bukkit.getOnlinePlayers()) {
                    if (op.isOp() || op.hasPermission("overhead.admin")) {
                        op.sendMessage(message);
                    }
                }
            });
            plugin.getLogger().warning("Player " + username + " got excellence but has no email - excellence email not sent");
        }

        // Build JSON payload with email data
        StringBuilder json = new StringBuilder();
        json.append("{");
        json.append("\"uuid\":\"").append(studentId.toString()).append("\",");
        json.append("\"phone\":\"").append(escapeJson(phone)).append("\",");
        json.append("\"email\":\"").append(escapeJson(email)).append("\",");
        json.append("\"overhead_name\":\"").append(escapeJson(overheadName)).append("\",");
        json.append("\"username\":\"").append(escapeJson(username)).append("\",");
        json.append("\"excellent_label\":\"").append(escapeJson(excellenceLabel)).append("\",");
        json.append("\"excellent_reason\":\"").append(escapeJson(note)).append("\",");
        json.append("\"lesson_id\":").append(lessonId).append(",");
        json.append("\"function_name\":\"excellence\",");
        json.append("\"email_data\":{");
        json.append("\"subject\":\"").append(escapeJson(emailSubject)).append("\",");
        json.append("\"html_body\":\"").append(escapeJson(htmlBody)).append("\",");
        json.append("\"to_email\":\"").append(escapeJson(email)).append("\"");
        json.append("}");
        json.append("}");

        // Send async
        CompletableFuture.runAsync(() -> {
            try {
                HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10))
                        .build();

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(WEBHOOK_URL))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json.toString()))
                        .timeout(Duration.ofSeconds(30))
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    plugin.getLogger().info("Excellent webhook sent successfully for " + username);
                } else {
                    plugin.getLogger().warning("Excellent webhook failed with status " + response.statusCode());
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to send excellent webhook: " + e.getMessage());
            }
        });
    }

    private String escapeJson(String input) {
        if (input == null) return "";
        return input.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    /**
     * State for an active excellent round.
     */
    private static class ExcellentRoundState {
        private final List<UUID> students;
        private final int lessonId;
        private int currentIndex = -1;
        private UUID currentStudent;

        public ExcellentRoundState(List<UUID> students, int lessonId) {
            this.students = new ArrayList<>(students);
            this.lessonId = lessonId;
        }

        public UUID getNextStudent() {
            currentIndex++;
            if (currentIndex >= students.size()) {
                return null;
            }
            return students.get(currentIndex);
        }

        public UUID getCurrentStudent() {
            return currentStudent;
        }

        public void setCurrentStudent(UUID studentId) {
            this.currentStudent = studentId;
        }

        public int getLessonId() {
            return lessonId;
        }
    }

    /**
     * Pending note state.
     */
    private static class PendingExcellentNote {
        final UUID studentId;
        final String hebrewLabel;
        final String englishLabel;
        final String overheadName;
        final String username;
        final int lessonId;

        PendingExcellentNote(UUID studentId, String hebrewLabel, String englishLabel, String overheadName, String username, int lessonId) {
            this.studentId = studentId;
            this.hebrewLabel = hebrewLabel;
            this.englishLabel = englishLabel;
            this.overheadName = overheadName;
            this.username = username;
            this.lessonId = lessonId;
        }
    }
}

