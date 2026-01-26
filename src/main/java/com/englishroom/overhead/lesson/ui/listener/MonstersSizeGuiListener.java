package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.service.macro.MacroService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.MonstersSizeGui;
import java.util.Optional;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.persistence.PersistentDataType;

public final class MonstersSizeGuiListener implements Listener {
    private final LessonService lessonService;
    private final MonstersSizeGui sizeGui;

    public MonstersSizeGuiListener(LessonService lessonService, MonstersSizeGui sizeGui) {
        this.lessonService = lessonService;
        this.sizeGui = sizeGui;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player teacher = (Player)event.getWhoClicked();
        if (!teacher.isOnline() || !teacher.hasPermission("lesson.teacher")) {
            return;
        }
        if (event.getView() == null || event.getView().getTitle() == null) {
            return;
        }
        if (!MonstersSizeGui.TITLE.equals(event.getView().getTitle())) {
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
        String macroCommand = event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(this.sizeGui.getCommandKey(), PersistentDataType.STRING);
        Integer amount = event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(this.sizeGui.getAmountKey(), PersistentDataType.INTEGER);
        String sizeRaw = event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(this.sizeGui.getSizeKey(), PersistentDataType.STRING);
        if (macroCommand == null || macroCommand.trim().isEmpty() || amount == null || amount <= 0 || sizeRaw == null || sizeRaw.trim().isEmpty()) {
            return;
        }
        MacroService.MonsterSize size;
        try {
            size = MacroService.MonsterSize.valueOf(sizeRaw.toUpperCase());
        } catch (IllegalArgumentException ex) {
            teacher.sendMessage(ChatColor.RED + "גודל לא חוקי: " + sizeRaw);
            teacher.closeInventory();
            return;
        }
        this.lessonService.runMonsterMacro(teacher, macroCommand, amount, size);
        teacher.closeInventory();
    }
}
