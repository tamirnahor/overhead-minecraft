package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.LessonCommandsGui;
import com.englishroom.overhead.lesson.ui.gui.LessonManagementGui;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class LessonManagementGuiListener
implements Listener {
    private final Plugin plugin;
    private final LessonService lessonService;
    private final LessonManagementGui gui;

    private final LessonCommandsGui lessonCommandsGui;

    public LessonManagementGuiListener(Plugin plugin, LessonService lessonService, LessonManagementGui gui, LessonCommandsGui lessonCommandsGui) {
        this.plugin = plugin;
        this.lessonService = lessonService;
        this.gui = gui;
        this.lessonCommandsGui = lessonCommandsGui;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player teacher = (Player)event.getWhoClicked();
        if (!teacher.isOnline()) {
            return;
        }
        if (!teacher.hasPermission("lesson.teacher")) {
            return;
        }
        if (event.getView() == null || event.getView().getTitle() == null) {
            return;
        }
        if (!"ניהול שיעור".equals(event.getView().getTitle())) {
            return;
        }
        event.setCancelled(true);
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (!sessionOpt.isPresent()) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל." + ChatColor.GRAY + " הפעלת מאקרו מחייבת שיעור פעיל.");
            return;
        }
        LessonSession session = sessionOpt.get();
        if (!session.getTeacherId().equals(teacher.getUniqueId())) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אין לך הרשאה לבצע פעולה זו.");
            return;
        }
        if (event.getCurrentItem() == null || event.getCurrentItem().getType().isAir() || event.getCurrentItem().getItemMeta() == null) {
            return;
        }
        if (event.getClick() != ClickType.RIGHT) {
            return;
        }
        String action = (String)event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(this.gui.getActionKey(), PersistentDataType.STRING);
        if (action == null || action.trim().isEmpty()) {
            return;
        }
        switch (action) {
            case "toggle_collision": {
                this.lessonService.toggleCollision(teacher);
                teacher.closeInventory();
                teacher.openInventory(this.gui.build(session));
                break;
            }
            case "note": {
                this.lessonService.requestNote(teacher.getUniqueId(), "lesson");
                teacher.closeInventory();
                break;
            }
            case "gamemode_group": {
                this.lessonService.runMacro(teacher, "toggle students gamemode");
                teacher.closeInventory();
                teacher.openInventory(this.gui.build(session));
                break;
            }
            case "create_spawner": {
                this.lessonService.setLessonSpawner(teacher);
                teacher.closeInventory();
                teacher.openInventory(this.gui.build(session));
                break;
            }
            case "reset_timer": {
                this.lessonService.resetCurrentStepTimer(teacher.getUniqueId());
                teacher.sendMessage(ChatColor.GREEN + "טיימר אופס");
                teacher.closeInventory();
                break;
            }
            case "previous_step": {
                this.lessonService.previousStep(teacher.getUniqueId());
                teacher.sendMessage(ChatColor.YELLOW + "חזרת לשלב הקודם");
                teacher.closeInventory();
                break;
            }
            case "lesson_array": {
                this.lessonService.openCurrentStepBook(teacher);
                break;
            }
            case "next_step": {
                this.lessonService.nextStep(teacher.getUniqueId(), "");
                teacher.sendMessage(ChatColor.GREEN + "התקדמת לשלב הבא");
                teacher.closeInventory();
                this.lessonService.openCurrentStepBook(teacher);
                break;
            }
            case "emergency_lock": {
                this.lessonService.toggleEmergencyLock(teacher);
                teacher.closeInventory();
                break;
            }
            case "lesson_commands": {
                teacher.openInventory(this.lessonCommandsGui.build(session));
                break;
            }
            case "toggle_pvp": {
                this.lessonService.togglePvp(teacher);
                teacher.closeInventory();
                teacher.openInventory(this.gui.build(session));
                break;
            }
            case "heal_all": {
                this.lessonService.healAllParticipants(teacher);
                teacher.closeInventory();
                break;
            }
            case "give_cc_all": {
                // Give 1 CC to all students in the lesson
                int count = 0;
                if (plugin instanceof OverheadCursorPlugin) {
                    OverheadCursorPlugin overheadPlugin = (OverheadCursorPlugin) plugin;
                    for (UUID studentId : session.getStudents()) {
                        Player student = Bukkit.getPlayer(studentId);
                        if (student != null && student.isOnline()) {
                            overheadPlugin.addCCToPlayer(studentId, student.getName(), 1, true);
                            count++;
                        }
                    }
                }
                teacher.sendMessage(ChatColor.GREEN + "ניתן מטבע אומץ ל-" + count + " תלמידים!");
                teacher.closeInventory();
                break;
            }
            default: {
                teacher.sendMessage(ChatColor.YELLOW + "פעולה לא מוכרת: " + action);
            }
        }
    }
}

