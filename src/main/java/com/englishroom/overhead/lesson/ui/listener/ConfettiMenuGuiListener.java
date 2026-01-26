package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.ConfettiMenuGui;
import java.util.Optional;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class ConfettiMenuGuiListener
implements Listener {
    private final LessonService lessonService;
    private final ConfettiMenuGui gui;

    public ConfettiMenuGuiListener(LessonService lessonService, ConfettiMenuGui gui) {
        this.lessonService = lessonService;
        this.gui = gui;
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
        if (!"תפריט קונפטי".equals(event.getView().getTitle())) {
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
        if (event.getClick() != ClickType.RIGHT) {
            return;
        }
        String action = (String)clicked.getItemMeta().getPersistentDataContainer().get(this.gui.getActionKey(), PersistentDataType.STRING);
        if (action == null || action.trim().isEmpty()) {
            return;
        }
        switch (action) {
            case "firework_show": {
                this.lessonService.spawnFireworkShow(teacher);
                teacher.sendMessage(ChatColor.GOLD + "✨ " + ChatColor.AQUA + "מופע זיקוקים החל (5 שניות)!" + ChatColor.GOLD + " ✨");
                break;
            }
            case "firework_show_long": {
                this.lessonService.spawnFireworkShowLong(teacher);
                teacher.sendMessage(ChatColor.LIGHT_PURPLE + "🎆 " + ChatColor.GOLD + "מופע זיקוקים מורחב החל (10 שניות)!" + ChatColor.LIGHT_PURPLE + " 🎆");
                break;
            }
            case "firework_rainbow": {
                this.lessonService.spawnRainbowFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק קשת!");
                break;
            }
            case "firework_star": {
                this.lessonService.spawnStarFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק כוכב!");
                break;
            }
            case "firework_creeper": {
                this.lessonService.spawnCreeperFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק קריפר!");
                break;
            }
            case "firework_burst": {
                this.lessonService.spawnBurstFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק פיצוץ!");
                break;
            }
            case "firework_large": {
                this.lessonService.spawnLargeFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק גדול!");
                break;
            }
            case "firework_double": {
                this.lessonService.spawnDoubleFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק כפול!");
                break;
            }
            case "firework_complex": {
                this.lessonService.spawnComplexFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק מורכב!");
                break;
            }
            case "firework_ultra": {
                this.lessonService.spawnUltraFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק על!");
                break;
            }
            default: {
                teacher.sendMessage(ChatColor.YELLOW + "פעולה לא מוכרת: " + action);
            }
        }
        teacher.closeInventory();
    }
}

