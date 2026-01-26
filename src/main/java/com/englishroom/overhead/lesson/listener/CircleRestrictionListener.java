package com.englishroom.overhead.lesson.listener;

import com.englishroom.overhead.chatbot.gui.ChatbotGuiManager;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Listener that restricts player actions when they are in a "Circle of Knights" formation
 * or in isolation (בידוד).
 * During these modes, students cannot open inventory, attack entities, drop items, place blocks, etc.
 */
public final class CircleRestrictionListener implements Listener {
    private final LessonService lessonService;

    public CircleRestrictionListener(LessonService lessonService) {
        this.lessonService = lessonService;
    }
    
    /**
     * Check if a player is restricted (either in circle, isolation, question arena, or options arena).
     * Returns the restriction reason or null if not restricted.
     */
    private String getRestrictionReason(Player player) {
        UUID playerId = player.getUniqueId();
        
        // Check isolation first
        if (this.lessonService.isStudentInIsolation(playerId)) {
            return "בידוד";
        }
        
        // Check if teacher with active question arena
        if (this.lessonService.hasActiveQuestionArena(playerId)) {
            return "זירת שאלה";
        }
        
        // Check if teacher with active options arena
        if (this.lessonService.hasActiveOptionsArena(playerId)) {
            return "זירת אפשרויות";
        }
        
        // Check circle of knights or arenas as student
        Optional<UUID> teacherIdOpt = this.lessonService.findTeacherForStudent(playerId);
        if (teacherIdOpt.isEmpty()) {
            return null;
        }
        
        UUID teacherId = teacherIdOpt.get();
        
        // Check if student's teacher has active question arena
        if (this.lessonService.hasActiveQuestionArena(teacherId)) {
            return "זירת שאלה";
        }
        
        // Check if student's teacher has active options arena
        if (this.lessonService.hasActiveOptionsArena(teacherId)) {
            return "זירת אפשרויות";
        }
        
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacherId);
        if (sessionOpt.isEmpty()) {
            return null;
        }
        
        LessonSession session = sessionOpt.get();
        if (session.isCircleActive() && session.getStudents().contains(playerId)) {
            return "מעגל אבירים";
        }
        
        return null;
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        
        // Allow chatbot GUI to open even in knightslock/isolation
        if (ChatbotGuiManager.isChatbotGui(event.getInventory())) {
            return;
        }
        
        String restriction = getRestrictionReason(player);
        if (restriction != null) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "אתה ב" + restriction + " - אסור לפתוח אינבנטורי!");
        }
    }

    @EventHandler
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }
        
        String restriction = getRestrictionReason(player);
        if (restriction != null) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "אתה ב" + restriction + " - אסור להרביץ!");
        }
    }

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        
        String restriction = getRestrictionReason(player);
        if (restriction != null) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "אתה ב" + restriction + " - אסור לזרוק דברים!");
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        
        String restriction = getRestrictionReason(player);
        if (restriction != null) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "אתה ב" + restriction + " - אסור לשים בלוקים!");
        }
    }

    @EventHandler
    public void onBlockMultiPlace(BlockMultiPlaceEvent event) {
        Player player = event.getPlayer();
        
        String restriction = getRestrictionReason(player);
        if (restriction != null) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "אתה ב" + restriction + " - אסור לשים בלוקים!");
        }
    }
    
    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        
        String restriction = getRestrictionReason(player);
        if (restriction != null) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "אתה ב" + restriction + " - אסור לשבור בלוקים!");
        }
    }
    
    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        
        String restriction = getRestrictionReason(player);
        if (restriction == null) {
            return;
        }
        
        // Allow food eating in both isolation and knightslock
        ItemStack item = event.getItem();
        if (item != null && isFood(item.getType())) {
            return; // Allow food consumption
        }
        
        // Block usage of items like wind charges, ender pearls, etc. in knightslock
        if (item != null && isRestrictedItem(item.getType())) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "אתה ב" + restriction + " - אסור להשתמש בפריט זה!");
            return;
        }
        
        // Block interactions with blocks in isolation
        if (this.lessonService.isStudentInIsolation(player.getUniqueId())) {
            if (event.getAction().name().contains("RIGHT_CLICK") || event.getAction().name().contains("LEFT_CLICK")) {
                if (event.getClickedBlock() != null) {
                    event.setCancelled(true);
                }
            }
        }
    }
    
    @EventHandler
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        Player player = event.getPlayer();
        
        String restriction = getRestrictionReason(player);
        if (restriction != null) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "אתה ב" + restriction + " - אסור לשפוך נוזלים!");
        }
    }
    
    @EventHandler
    public void onBucketFill(PlayerBucketFillEvent event) {
        Player player = event.getPlayer();
        
        String restriction = getRestrictionReason(player);
        if (restriction != null) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "אתה ב" + restriction + " - אסור לאסוף נוזלים!");
        }
    }
    
    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity().getShooter() instanceof Player player)) {
            return;
        }
        
        String restriction = getRestrictionReason(player);
        if (restriction != null) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "אתה ב" + restriction + " - אסור לירות פרויקטילים!");
        }
    }
    
    /**
     * Check if the material is food that should be allowed.
     */
    private boolean isFood(Material material) {
        return material.isEdible();
    }
    
    /**
     * Check if the material is a restricted item (like wind charges, ender pearls, etc.)
     */
    private boolean isRestrictedItem(Material material) {
        // Define restricted items that shouldn't be used in knightslock/isolation
        Set<Material> restricted = Set.of(
            Material.WIND_CHARGE,
            Material.ENDER_PEARL,
            Material.SNOWBALL,
            Material.EGG,
            Material.SPLASH_POTION,
            Material.LINGERING_POTION,
            Material.EXPERIENCE_BOTTLE,
            Material.FIREWORK_ROCKET,
            Material.BOW,
            Material.CROSSBOW,
            Material.TRIDENT,
            Material.FISHING_ROD
        );
        return restricted.contains(material);
    }
}

