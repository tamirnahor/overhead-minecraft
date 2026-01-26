package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.model.LessonGuiCommand;
import com.englishroom.overhead.lesson.model.LessonGuiConfig;
import com.englishroom.overhead.lesson.model.LessonGuiLesson;
import com.englishroom.overhead.lesson.repository.LessonCommandsRepository;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.LessonCommandsGui;
import com.englishroom.overhead.lesson.ui.gui.LessonManagementGui;
import java.util.List;
import java.util.Optional;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

public final class LessonCommandsGuiListener implements Listener {
    private final LessonService lessonService;
    private final LessonCommandsGui gui;
    private final LessonManagementGui lessonManagementGui;
    private final LessonCommandsRepository repository;
    private final Plugin plugin;

    public LessonCommandsGuiListener(LessonService lessonService, LessonCommandsGui gui, LessonManagementGui lessonManagementGui, LessonCommandsRepository repository, Plugin plugin) {
        this.lessonService = lessonService;
        this.gui = gui;
        this.lessonManagementGui = lessonManagementGui;
        this.repository = repository;
        this.plugin = plugin;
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
        if (!LessonCommandsGui.TITLE.equals(event.getView().getTitle())) {
            return;
        }
        event.setCancelled(true);
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (!sessionOpt.isPresent()) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל." + ChatColor.GRAY + " הפעלת פקודות שיעור מחייבת שיעור פעיל.");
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
        String key = event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(this.gui.getCommandKey(), PersistentDataType.STRING);
        if (key == null || key.trim().isEmpty()) {
            return;
        }
        if ("back".equals(key)) {
            teacher.closeInventory();
            teacher.openInventory(this.lessonManagementGui.build(session));
            return;
        }

        LessonGuiConfig config = this.repository.getConfig();
        if (config == null) {
            return;
        }
        String lessonIdStr = String.valueOf(session.getLesson().getId());
        LessonGuiLesson targetLesson = null;
        for (LessonGuiLesson lesson : config.getLessons()) {
            if (lesson != null && lessonIdStr.equals(lesson.getId())) {
                targetLesson = lesson;
                break;
            }
        }
        if (targetLesson == null) {
            teacher.sendMessage(ChatColor.RED + "לא נמצאו פקודות לשיעור זה.");
            return;
        }
        LessonGuiCommand entry = null;
        for (LessonGuiCommand cmd : targetLesson.getCommandGui()) {
            if (cmd != null && key.equals(cmd.getName())) {
                entry = cmd;
                break;
            }
        }
        if (entry == null) {
            teacher.sendMessage(ChatColor.RED + "פקודה לא נמצאה עבור שיעור זה.");
            return;
        }

        List<String> commands = entry.getCommands();
        if (commands.isEmpty()) {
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

            if (command.toLowerCase().startsWith("wait")) {
                String numberPart = command.substring(4).trim();
                if (!numberPart.isEmpty()) {
                    try {
                        int seconds = Integer.parseInt(numberPart);
                        if (seconds > 0) {
                            delayTicks += seconds * 20L;
                        }
                    }
                    catch (NumberFormatException ignored) {
                        // ignore invalid wait format and treat as no-op
                    }
                }
                continue;
            }

            String toExecute = command.startsWith("/") ? command.substring(1) : command;
            long finalDelayTicks = delayTicks;

            new BukkitRunnable() {
                @Override
                public void run() {
                    if (!teacher.isOnline()) {
                        return;
                    }
                    teacher.performCommand(toExecute);
                }
            }.runTaskLater(this.plugin, finalDelayTicks);
        }
    }
}
