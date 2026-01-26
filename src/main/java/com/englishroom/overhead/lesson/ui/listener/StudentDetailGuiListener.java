package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.gui.GUIManager;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.AutomationsGui;
import com.englishroom.overhead.lesson.ui.gui.StudentDetailGui;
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
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class StudentDetailGuiListener
implements Listener {
    private final LessonService lessonService;
    private final StudentDetailGui gui;
    private GUIManager guiManager;
    private AutomationsGui automationsGui;

    public StudentDetailGuiListener(LessonService lessonService, StudentDetailGui gui, GUIManager guiManager) {
        this.lessonService = lessonService;
        this.gui = gui;
        this.guiManager = guiManager;
    }
    
    public void setAutomationsGui(AutomationsGui automationsGui) {
        this.automationsGui = automationsGui;
    }
    
    public void setGuiManager(GUIManager guiManager) {
        this.guiManager = guiManager;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        String studentIdStr;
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
        if (!"כרטיס תלמיד".equals(event.getView().getTitle())) {
            return;
        }
        event.setCancelled(true);
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (!sessionOpt.isPresent()) {
            teacher.closeInventory();
            return;
        }
        LessonSession session = sessionOpt.get();
        if (!session.getTeacherId().equals(teacher.getUniqueId())) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אתה לא המורה של השיעור הזה.");
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir() || clicked.getItemMeta() == null) {
            return;
        }
        // Head item is now at slot 0 (top-left)
        String string = studentIdStr = event.getInventory().getItem(0) != null && event.getInventory().getItem(0).getItemMeta() != null ? (String)event.getInventory().getItem(0).getItemMeta().getPersistentDataContainer().get(this.gui.getStudentKey(), PersistentDataType.STRING) : null;
        if (studentIdStr == null) {
            teacher.closeInventory();
            return;
        }
        UUID studentId = UUID.fromString(studentIdStr);
        Material type = clicked.getType();
        switch (type) {
            case FIREWORK_ROCKET: {
                if (event.getClick() != ClickType.RIGHT) break;
                Player student = Bukkit.getPlayer(studentId);
                if (student != null && student.isOnline()) {
                    this.lessonService.spawnWinnerFireworkShow(student);
                    teacher.sendMessage(ChatColor.GOLD + "🏆 " + ChatColor.GREEN + "זיקוקי ניצחון נשלחו לתלמיד!" + ChatColor.GOLD + " 🏆");
                } else {
                    teacher.sendMessage(ChatColor.RED + "התלמיד לא מחובר כרגע.");
                }
                break;
            }
            case ENDER_EYE: {
                if (event.getClick() != ClickType.RIGHT) break;
                this.lessonService.teleportTeacherToStudent(teacher, studentId);
                break;
            }
            case IRON_BARS: {
                if (event.getClick() != ClickType.RIGHT) break;
                this.lessonService.toggleIsolation(teacher, studentId);
                teacher.closeInventory();
                teacher.openInventory(this.gui.build(session, studentId));
                break;
            }
            case WRITABLE_BOOK: {
                if (event.getClick() != ClickType.RIGHT) break;
                // Open automations GUI
                if (this.automationsGui != null) {
                    teacher.closeInventory();
                    teacher.openInventory(this.automationsGui.build(studentId));
                } else {
                    teacher.sendMessage(ChatColor.RED + "מערכת האוטומציות לא זמינה.");
                }
                break;
            }
            case DIAMOND: {
                if (event.getClick() != ClickType.RIGHT) break;
                // Open the Courage Coins GUI (same as wand click)
                if (this.guiManager != null) {
                    teacher.closeInventory();
                    this.guiManager.openCCModifyGUI(teacher, studentId);
                } else {
                    teacher.sendMessage(ChatColor.RED + "מערכת המטבעות לא זמינה.");
                }
                break;
            }
            case ENDER_PEARL: {
                if (event.getClick() != ClickType.RIGHT) break;
                this.lessonService.teleportToTeacher(teacher, studentId);
                break;
            }
            case DIAMOND_SWORD: {
                if (event.getClick() != ClickType.RIGHT) break;
                this.lessonService.toggleGamemode(studentId);
                teacher.sendMessage(ChatColor.YELLOW + "מצב משחק הוחלף");
                teacher.closeInventory();
                teacher.openInventory(this.gui.build(session, studentId));
                break;
            }
            case CHEST: {
                if (event.getClick() != ClickType.RIGHT) break;
                Player student = Bukkit.getPlayer((UUID)studentId);
                if (student != null && student.isOnline()) {
                    teacher.performCommand("invsee " + student.getName());
                    break;
                }
                teacher.sendMessage(ChatColor.RED + "התלמיד לא מחובר כרגע.");
                break;
            }
            case OAK_DOOR: {
                if (event.getClick() != ClickType.RIGHT) break;
                // Remove the student from the current lesson via service (kick from class)
                this.lessonService.removePlayer(teacher.getUniqueId(), studentId, "Removed via student card GUI");
                teacher.sendMessage(ChatColor.GREEN + "התלמיד הוצא מהשיעור.");
                teacher.closeInventory();
                break;
            }
        }
    }
}

