package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.LocationTeleportOptionsGui;
import com.englishroom.overhead.lesson.ui.gui.LocationsGui;
import java.util.Optional;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class LocationsGuiListener
implements Listener {
    private final LessonService lessonService;
    private final LocationsGui gui;
    private final LocationTeleportOptionsGui teleportOptionsGui;

    public LocationsGuiListener(LessonService lessonService, LocationsGui gui, LocationTeleportOptionsGui teleportOptionsGui) {
        this.lessonService = lessonService;
        this.gui = gui;
        this.teleportOptionsGui = teleportOptionsGui;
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
        if (!"מיקומים".equals(event.getView().getTitle())) {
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
        teacher.openInventory(this.teleportOptionsGui.build(action));
    }
}

