package com.englishroom.overhead.lesson.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.AddStudentConfirmGui;
import com.englishroom.overhead.lesson.ui.gui.NextStudentConfirmGui;
import com.englishroom.overhead.lesson.ui.gui.ParticipantsGui;
import com.englishroom.overhead.lesson.ui.gui.QuickCommandsGui;
import com.englishroom.overhead.lesson.ui.gui.StudentDetailGui;
import com.englishroom.overhead.lesson.ui.gui.TeleportMenuGui;
import com.englishroom.overhead.lesson.ui.gui.WorldMacroGui;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Handles teacher hotbar item interactions.
 * Opens GUIs for World Management, Student Detail, Add Student Confirm, Teleport Menu, and Next Student Confirm.
 */
public final class TeacherItemListener implements Listener {
    private final LessonService lessonService;
    private final ParticipantsGui participantsGui;
    private final WorldMacroGui worldMacroGui;
    private final QuickCommandsGui quickCommandsGui;
    private final StudentDetailGui studentDetailGui;
    private final AddStudentConfirmGui addStudentConfirmGui;
    private final TeleportMenuGui teleportMenuGui;
    private final NextStudentConfirmGui nextStudentConfirmGui;
    private final NamespacedKey lessonItemKey;
    private final Map<UUID, Map<Material, Long>> lastActionTime = new HashMap<>();
    private static final long ACTION_COOLDOWN_MS = 800L;
    private static final long EMERALD_COOLDOWN_MS = 5000L;

    public TeacherItemListener(LessonService lessonService, ParticipantsGui participantsGui, 
                               WorldMacroGui worldMacroGui, QuickCommandsGui quickCommandsGui, 
                               StudentDetailGui studentDetailGui, AddStudentConfirmGui addStudentConfirmGui,
                               TeleportMenuGui teleportMenuGui, NextStudentConfirmGui nextStudentConfirmGui) {
        this.lessonService = lessonService;
        this.participantsGui = participantsGui;
        this.worldMacroGui = worldMacroGui;
        this.quickCommandsGui = quickCommandsGui;
        this.studentDetailGui = studentDetailGui;
        this.addStudentConfirmGui = addStudentConfirmGui;
        this.teleportMenuGui = teleportMenuGui;
        this.nextStudentConfirmGui = nextStudentConfirmGui;
        this.lessonItemKey = new NamespacedKey(lessonService.getPlugin(), "lesson_item");
    }

    private boolean isLessonItem(ItemStack item) {
        return item != null && item.hasItemMeta() && 
               item.getItemMeta().getPersistentDataContainer().has(this.lessonItemKey, PersistentDataType.BYTE);
    }

    private boolean applyCooldown(Player player, Material type) {
        long currentTime = System.currentTimeMillis();
        Map<Material, Long> playerActions = this.lastActionTime.computeIfAbsent(
            player.getUniqueId(), k -> new HashMap<>()
        );
        Long lastTime = playerActions.get(type);
        long cooldown = this.getCooldownMs(type);
        if (lastTime != null && currentTime - lastTime < cooldown) {
            return false;
        }
        playerActions.put(type, currentTime);
        return true;
    }

    private long getCooldownMs(Material type) {
        if (type == Material.EMERALD) {
            return EMERALD_COOLDOWN_MS;
        }
        return ACTION_COOLDOWN_MS;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (!event.getAction().toString().contains("CLICK")) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.hasPermission("englishroom.lesson")) {
            return;
        }
        
        Material type = event.getItem() != null ? event.getItem().getType() : Material.AIR;
        String displayName = event.getItem() != null && event.getItem().hasItemMeta() && 
                             event.getItem().getItemMeta().hasDisplayName() 
                             ? event.getItem().getItemMeta().getDisplayName() : "";
        boolean isLessonItem = this.isLessonItem(event.getItem());
        
        if (isLessonItem) {
            if (!this.applyCooldown(player, type)) {
                event.setCancelled(true);
                return;
            }
        }
        
        switch (type) {
            case REDSTONE -> {
                // Teacher: ניהול עולם, Co-teacher: ניהול עולם (עזר)
                if (displayName.equals(ChatColor.GOLD + "ניהול עולם")) {
                    Optional<LessonSession> sessionOpt = this.lessonService.getSession(player.getUniqueId());
                    if (sessionOpt.isPresent()) {
                        player.openInventory(this.worldMacroGui.build(sessionOpt.get()));
                    } else {
                        player.sendMessage(ChatColor.RED + "אין לך שיעור פעיל");
                    }
                    event.setCancelled(true);
                } else if (displayName.equals(ChatColor.LIGHT_PURPLE + "ניהול עולם (עזר)")) {
                    // Co-teacher version - find their teacher's session
                    Optional<UUID> teacherIdOpt = this.lessonService.findTeacherForCoTeacher(player.getUniqueId());
                    if (teacherIdOpt.isPresent()) {
                        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacherIdOpt.get());
                        if (sessionOpt.isPresent()) {
                            player.openInventory(this.worldMacroGui.buildForCoTeacher(sessionOpt.get()));
                        }
                    } else {
                        player.sendMessage(ChatColor.RED + "אינך מורה-עזר בשיעור פעיל");
                    }
                    event.setCancelled(true);
                }
            }
            case SHIELD -> {
                // Teacher: מעגל אבירים, Co-teacher: מעגל אבירים (עזר)
                // SHIFT+right click: toggle silence mode
                boolean sneaking = player.isSneaking();
                
                if (displayName.equals(ChatColor.GOLD + "מעגל אבירים")) {
                    Optional<LessonSession> circleSessionOpt = this.lessonService.getSession(player.getUniqueId());
                    if (circleSessionOpt.isPresent()) {
                        if (sneaking) {
                            // SHIFT+click: toggle silence mode
                            this.lessonService.toggleSilence(player);
                        } else {
                            // Normal click: toggle circle of knights
                            LessonSession circleSession = circleSessionOpt.get();
                            boolean isCircleActive = circleSession.isCircleActive();
                            this.lessonService.setCircleOfKnightsEx(player, !isCircleActive, true);
                        }
                    } else {
                        player.sendMessage(ChatColor.RED + "אין לך שיעור פעיל");
                    }
                    event.setCancelled(true);
                } else if (displayName.equals(ChatColor.LIGHT_PURPLE + "מעגל אבירים (עזר)")) {
                    // Co-teacher can toggle knightslock or silence
                    Optional<UUID> teacherIdOpt = this.lessonService.findTeacherForCoTeacher(player.getUniqueId());
                    if (teacherIdOpt.isPresent()) {
                        Player teacher = org.bukkit.Bukkit.getPlayer(teacherIdOpt.get());
                        if (teacher != null && teacher.isOnline()) {
                            Optional<LessonSession> circleSessionOpt = this.lessonService.getSession(teacherIdOpt.get());
                            if (circleSessionOpt.isPresent()) {
                                if (sneaking) {
                                    // SHIFT+click: toggle silence mode
                                    this.lessonService.toggleSilence(teacher);
                                    player.sendMessage(ChatColor.GREEN + "מצב שקט הוחלף.");
                                } else {
                                    // Normal click: toggle circle of knights
                                    LessonSession circleSession = circleSessionOpt.get();
                                    boolean isCircleActive = circleSession.isCircleActive();
                                    this.lessonService.setCircleOfKnightsEx(teacher, !isCircleActive, true);
                                    player.sendMessage(ChatColor.GREEN + "מעגל אבירים " + (isCircleActive ? "בוטל" : "הופעל"));
                                }
                            }
                        }
                    } else {
                        player.sendMessage(ChatColor.RED + "אינך מורה-עזר בשיעור פעיל");
                    }
                    event.setCancelled(true);
                }
            }
            case RECOVERY_COMPASS -> {
                // Teacher: התלמיד הבא, Co-teacher: התלמיד הבא (עזר)
                if (displayName.equals(ChatColor.GOLD + "התלמיד הבא")) {
                    Optional<LessonSession> sessionOpt = this.lessonService.getSession(player.getUniqueId());
                    if (sessionOpt.isEmpty()) {
                        player.sendMessage(ChatColor.RED + "אין לך שיעור פעיל");
                        event.setCancelled(true);
                        break;
                    }
                    
                    // Check if a round is already active
                    if (!this.lessonService.isNextStudentRoundActive(player.getUniqueId())) {
                        // No active round - show confirmation GUI
                        player.openInventory(this.nextStudentConfirmGui.build());
                    } else {
                        // Active round - continue to next student
                        Optional<UUID> nextOpt = this.lessonService.nextStudent(player.getUniqueId());
                        if (nextOpt.isPresent()) {
                            this.lessonService.teleportTeacherToStudent(player, nextOpt.get());
                        }
                    }
                    event.setCancelled(true);
                } else if (displayName.equals(ChatColor.LIGHT_PURPLE + "התלמיד הבא (עזר)")) {
                    // Co-teacher independent "next student" - cycles and teleports co-teacher
                    Optional<UUID> teacherIdOpt = this.lessonService.findTeacherForCoTeacher(player.getUniqueId());
                    if (teacherIdOpt.isPresent()) {
                        // Co-teacher has their own independent cycle
                        Optional<UUID> nextOpt = this.lessonService.nextStudentForCoTeacher(teacherIdOpt.get(), player.getUniqueId());
                        if (nextOpt.isPresent()) {
                            this.lessonService.teleportTeacherToStudent(player, nextOpt.get());
                        }
                    } else {
                        player.sendMessage(ChatColor.RED + "אינך מורה-עזר בשיעור פעיל");
                    }
                    event.setCancelled(true);
                }
            }
            case ENDER_PEARL -> {
                // Teacher: טלפורט לכולם, Co-teacher: טלפורט לכולם (עזר)
                // Right click opens TeleportMenuGui
                if (displayName.equals(ChatColor.GOLD + "טלפורט לכולם")) {
                    Optional<LessonSession> teleportSessionOpt = this.lessonService.getSession(player.getUniqueId());
                    if (teleportSessionOpt.isPresent()) {
                        // Open the teleport menu GUI
                        player.openInventory(this.teleportMenuGui.build(teleportSessionOpt.get()));
                    } else {
                        player.sendMessage(ChatColor.RED + "אין לך שיעור פעיל");
                    }
                    event.setCancelled(true);
                } else if (displayName.equals(ChatColor.LIGHT_PURPLE + "טלפורט לכולם (עזר)")) {
                    // Co-teacher teleports students to THEIR location (not to main teacher)
                    Optional<UUID> teacherIdOpt = this.lessonService.findTeacherForCoTeacher(player.getUniqueId());
                    if (teacherIdOpt.isPresent()) {
                        this.lessonService.teleportStudentsToCoTeacher(teacherIdOpt.get(), player);
                    } else {
                        player.sendMessage(ChatColor.RED + "אינך מורה-עזר בשיעור פעיל");
                    }
                    event.setCancelled(true);
                }
            }
            case EMERALD -> {
                if (!displayName.equals(ChatColor.DARK_AQUA + "פקודת השיעור הבאה..")) break;
                
                // Block emerald while "התלמיד הבא" round is active
                if (this.lessonService.isNextStudentRoundActive(player.getUniqueId())) {
                    player.sendMessage(ChatColor.RED + "לא ניתן לעבור לשלב הבא לפני סיום סבב התלמיד הבא");
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                    event.setCancelled(true);
                    break;
                }
                
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.9f, 1.2f);
                player.performCommand("lesson lessoncommandprompt");
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntityInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (!(event.getRightClicked() instanceof Player)) {
            return;
        }
        Player teacher = event.getPlayer();
        if (!teacher.hasPermission("englishroom.lesson")) {
            return;
        }

        ItemStack itemInHand = teacher.getInventory().getItemInMainHand();
        if (itemInHand == null || itemInHand.getType() != Material.REDSTONE) {
            return;
        }

        String displayName = itemInHand.hasItemMeta() && itemInHand.getItemMeta().hasDisplayName() 
            ? itemInHand.getItemMeta().getDisplayName() : "";
        if (!displayName.equals(ChatColor.GOLD + "ניהול עולם")) {
            return;
        }

        if (!this.isLessonItem(itemInHand)) {
            return;
        }

        if (!this.applyCooldown(teacher, Material.REDSTONE)) {
            event.setCancelled(true);
            return;
        }

        event.setCancelled(true);

        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (!sessionOpt.isPresent()) {
            teacher.sendMessage(ChatColor.RED + "אין לך שיעור פעיל");
            return;
        }

        LessonSession session = sessionOpt.get();
        Player target = (Player) event.getRightClicked();
        UUID targetId = target.getUniqueId();

        Optional<UUID> targetTeacherOpt = this.lessonService.findTeacherForStudent(targetId);
        if (targetTeacherOpt.isPresent() && !targetTeacherOpt.get().equals(teacher.getUniqueId())) {
            teacher.sendMessage(ChatColor.RED + "התלמיד כבר נמצא בשיעור אחר.");
            return;
        }

        if (session.getStudents().contains(targetId)) {
            // Open Student Detail GUI
            teacher.openInventory(this.studentDetailGui.build(session, targetId));
        } else {
            // Open Add Student Confirm GUI
            teacher.openInventory(this.addStudentConfirmGui.build(target));
        }
    }

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission("englishroom.lesson")) {
            return;
        }
        ItemStack item = event.getItemDrop().getItemStack();
        if (this.lessonService.getSession(player.getUniqueId()).isPresent() && 
            item.hasItemMeta() && 
            item.getItemMeta().getPersistentDataContainer().has(this.lessonItemKey, PersistentDataType.BYTE)) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "לא ניתן לזרוק פריטי שיעור במהלך השיעור.");
        }
    }
}
