package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.ui.gui.WeatherGui;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.persistence.PersistentDataType;

public final class WeatherGuiListener
implements Listener {
    private final LessonService lessonService;
    private final WeatherGui gui;

    public WeatherGuiListener(LessonService lessonService, WeatherGui gui) {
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
        if (!"מזג אוויר".equals(event.getView().getTitle())) {
            return;
        }
        event.setCancelled(true);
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
            case "day": {
                this.lessonService.runMacro(teacher, "day");
                teacher.closeInventory();
                break;
            }
            case "night": {
                this.lessonService.runMacro(teacher, "night");
                teacher.closeInventory();
                break;
            }
            case "rain": {
                this.lessonService.runMacro(teacher, "rain");
                teacher.closeInventory();
                break;
            }
            default: {
                teacher.sendMessage(ChatColor.YELLOW + "פעולה לא מוכרת: " + action);
            }
        }
    }
}

