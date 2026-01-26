package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.model.LessonGuiCommand;
import com.englishroom.overhead.lesson.model.LessonGuiConfig;
import com.englishroom.overhead.lesson.repository.LessonCommandsRepository;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.ui.gui.LessonCommandPromptGui;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

/**
 * Listener for lesson command prompt GUI clicks.
 * Handles good/bad/cancel choices.
 */
public final class LessonCommandPromptGuiListener implements Listener {
    private final LessonService lessonService;
    private final LessonCommandPromptGui gui;
    private final LessonCommandsRepository lessonCommandsRepository;
    private final Plugin plugin;

    public LessonCommandPromptGuiListener(LessonService lessonService, LessonCommandPromptGui gui,
                                          LessonCommandsRepository lessonCommandsRepository, Plugin plugin) {
        this.lessonService = lessonService;
        this.gui = gui;
        this.lessonCommandsRepository = lessonCommandsRepository;
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player teacher = (Player) event.getWhoClicked();
        if (!teacher.isOnline()) {
            return;
        }

        if (!teacher.hasPermission("englishroom.lesson")) {
            return;
        }

        if (event.getView() == null || event.getView().getTitle() == null) {
            return;
        }

        if (!LessonCommandPromptGui.TITLE.equals(event.getView().getTitle())) {
            return;
        }

        event.setCancelled(true);

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir() || clicked.getItemMeta() == null) {
            return;
        }

        String choice = clicked.getItemMeta().getPersistentDataContainer()
            .get(this.gui.getChoiceKey(), PersistentDataType.STRING);
        if (choice == null) {
            return;
        }

        teacher.closeInventory();

        if (this.lessonCommandsRepository == null || this.lessonCommandsRepository.getConfig() == null) {
            teacher.sendMessage(ChatColor.RED + "לא נטענו פקודות לשיעור (lessongui.json).");
            return;
        }

        LessonGuiConfig config = this.lessonCommandsRepository.getConfig();

        switch (choice.toLowerCase(Locale.ROOT)) {
            case "cancel" -> {
                Optional<LessonGuiCommand> entryOpt = this.lessonService.cancelPendingLessonCommand(
                    teacher.getUniqueId(), config);
                if (entryOpt.isEmpty()) {
                    teacher.sendMessage(ChatColor.YELLOW + "אין פקודת שיעור בהמתנה.");
                    return;
                }
                LessonGuiCommand entry = entryOpt.get();
                teacher.sendMessage(ChatColor.RED + "בוטל: " + entry.getName());
            }
            case "bad", "good" -> {
                Optional<LessonGuiCommand> entryOpt = this.lessonService.consumePendingLessonCommand(
                    teacher.getUniqueId(), config);
                if (entryOpt.isEmpty()) {
                    teacher.sendMessage(ChatColor.YELLOW + "אין פקודת שיעור בהמתנה.");
                    return;
                }
                LessonGuiCommand entry = entryOpt.get();
                this.runLessonGuiCommandEntry(teacher, entry);
            }
        }
    }

    private void runLessonGuiCommandEntry(Player teacher, LessonGuiCommand entry) {
        List<String> commands = entry.getCommands();
        if (commands == null || commands.isEmpty()) {
            return;
        }

        teacher.sendMessage(ChatColor.GREEN + "בוצעה פקודת שיעור: " + entry.getName());

        long delayTicks = 0L;
        for (String raw : commands) {
            if (raw == null) {
                continue;
            }

            String command = raw.trim();
            if (command.isEmpty()) {
                continue;
            }

            if (command.toLowerCase(Locale.ROOT).startsWith("wait")) {
                String numberPart = command.substring(4).trim();
                if (!numberPart.isEmpty()) {
                    try {
                        int seconds = Integer.parseInt(numberPart);
                        if (seconds > 0) {
                            delayTicks += seconds * 20L;
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
                continue;
            }

            String toExecute = command.startsWith("/") ? command.substring(1) : command;
            long finalDelayTicks = delayTicks;

            BukkitTask task = new BukkitRunnable() {
                @Override
                public void run() {
                    if (!teacher.isOnline()) {
                        return;
                    }
                    teacher.performCommand(toExecute);
                }
            }.runTaskLater(this.plugin, finalDelayTicks);

            this.lessonService.registerLessonCommandScheduledTask(teacher.getUniqueId(), task);
        }
    }
}

