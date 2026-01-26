package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.session.StepStatus;
import com.englishroom.overhead.lesson.ui.gui.StepGui;
import java.util.Optional;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class StepGuiListener
implements Listener {
    private final LessonService lessonService;
    private final StepGui gui;

    public StepGuiListener(LessonService lessonService, StepGui gui) {
        this.lessonService = lessonService;
        this.gui = gui;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        if (event.getView() == null || event.getView().getTitle() == null) {
            return;
        }
        if (!"ניהול שיעור".equals(event.getView().getTitle())) {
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
            return;
        }
        LessonSession session = sessionOpt.get();
        if (!session.getTeacherId().equals(teacher.getUniqueId())) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אתה לא המורה של השיעור הזה.");
            return;
        }
        ItemStack current = event.getCurrentItem();
        if (current == null || current.getType().isAir() || current.getItemMeta() == null) {
            return;
        }
        if (event.getClick() != ClickType.RIGHT) {
            return;
        }
        if (current.hasItemMeta() && current.getItemMeta().getPersistentDataContainer().has(this.gui.getStepKey(), PersistentDataType.INTEGER)) {
            int stepId = (Integer)current.getItemMeta().getPersistentDataContainer().get(this.gui.getStepKey(), PersistentDataType.INTEGER);
            StepStatus currentStatus = session.getStepStatus(stepId);
            this.lessonService.requestStepStatusChange(teacher.getUniqueId(), stepId, switch (currentStatus) {
                case NOT_STARTED -> StepStatus.PARTIAL;
                case PARTIAL -> StepStatus.COMPLETED;
                default -> StepStatus.NOT_STARTED;
            });
            teacher.sendMessage(ChatColor.YELLOW + "הקלד את ההערה לשינוי סטטוס השלב:");
            teacher.closeInventory();
            return;
        }
        Material type = current.getType();
        if (type == Material.ARROW) {
            Integer targetPage;
            if (current.hasItemMeta() && (targetPage = (Integer)current.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(this.gui.getStepKey().getNamespace(), "step-page"), PersistentDataType.INTEGER)) != null) {
                teacher.openInventory(this.gui.build(session, targetPage));
            }
            return;
        }
    }
}

