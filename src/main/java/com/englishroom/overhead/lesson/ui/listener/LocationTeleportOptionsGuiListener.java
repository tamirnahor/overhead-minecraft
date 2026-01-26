package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.model.MapLocation;
import com.englishroom.overhead.lesson.repository.MapLocationsRepository;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.LocationTeleportOptionsGui;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class LocationTeleportOptionsGuiListener implements Listener {
    private final Plugin plugin;
    private final LessonService lessonService;
    private final LocationTeleportOptionsGui gui;
    private final MapLocationsRepository repository;

    public LocationTeleportOptionsGuiListener(Plugin plugin, LessonService lessonService, LocationTeleportOptionsGui gui, MapLocationsRepository repository) {
        this.plugin = plugin;
        this.lessonService = lessonService;
        this.gui = gui;
        this.repository = repository;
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
        if (!event.getView().getTitle().startsWith(LocationTeleportOptionsGui.TITLE_PREFIX)) {
            return;
        }
        event.setCancelled(true);
        if (event.getCurrentItem() == null || event.getCurrentItem().getType().isAir() || event.getCurrentItem().getItemMeta() == null) {
            return;
        }
        if (event.getClick() != ClickType.RIGHT) {
            return;
        }
        String action = event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(this.gui.getActionKey(), PersistentDataType.STRING);
        if (action == null || action.trim().isEmpty()) {
            return;
        }

        String[] parts = action.split(":", 2);
        if (parts.length != 2) {
            return;
        }
        String mode = parts[0];
        String locationName = parts[1];

        MapLocation mapLocation = this.repository.findByName(locationName);
        if (mapLocation == null) {
            teacher.sendMessage(ChatColor.RED + "מיקום לא נמצא בקובץ Locations.json: " + locationName);
            teacher.closeInventory();
            return;
        }

        Location target = this.parseLocation(mapLocation.getLocation(), teacher.getWorld(), teacher.getLocation());
        if (target == null) {
            teacher.sendMessage(ChatColor.RED + "פורמט מיקום לא תקין עבור: " + locationName);
            teacher.closeInventory();
            return;
        }

        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (!sessionOpt.isPresent()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            teacher.closeInventory();
            return;
        }
        LessonSession session = sessionOpt.get();
        if (!session.getTeacherId().equals(teacher.getUniqueId())) {
            teacher.sendMessage(ChatColor.RED + "אתה לא המורה של השיעור הזה.");
            teacher.closeInventory();
            return;
        }

        if ("teleport_alone".equals(mode)) {
            teacher.teleport(target);
            teacher.sendMessage(ChatColor.GREEN + "הועברת למיקום: " + locationName);
            teacher.closeInventory();
        } else if ("teleport_with_students".equals(mode)) {
            teacher.teleport(target);
            teacher.sendMessage(ChatColor.GREEN + "הועברת למיקום: " + locationName + " יחד עם התלמידים.");
            UUID teacherId = teacher.getUniqueId();
            this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
                Player currentTeacher = Bukkit.getPlayer(teacherId);
                if (currentTeacher == null || !currentTeacher.isOnline()) {
                    return;
                }
                Optional<LessonSession> currentSessionOpt = this.lessonService.getSession(teacherId);
                if (!currentSessionOpt.isPresent()) {
                    return;
                }
                LessonSession currentSession = currentSessionOpt.get();
                Location studentsTarget = currentTeacher.getLocation();
                for (UUID sid : currentSession.getStudents()) {
                    Player student = Bukkit.getPlayer(sid);
                    if (student == null || !student.isOnline()) {
                        continue;
                    }
                    student.teleport(studentsTarget);
                    student.sendMessage(ChatColor.GREEN + "הועברת למורה " + currentTeacher.getName() + ".");
                }
            }, 20L);
            teacher.closeInventory();
        }
    }

    private Location parseLocation(String value, World defaultWorld, Location fallback) {
        if (value == null) {
            return fallback;
        }
        String[] parts = value.split(",");
        if (parts.length < 5) {
            return fallback;
        }
        try {
            double x = Double.parseDouble(parts[0].trim());
            double y = Double.parseDouble(parts[1].trim());
            double z = Double.parseDouble(parts[2].trim());
            float pitch = Float.parseFloat(parts[3].trim());
            float yaw = Float.parseFloat(parts[4].trim());
            World world = defaultWorld != null ? defaultWorld : fallback.getWorld();
            if (world == null) {
                return fallback;
            }
            return new Location(world, x, y, z, yaw, pitch);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
