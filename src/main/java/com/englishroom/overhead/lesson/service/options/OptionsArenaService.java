package com.englishroom.overhead.lesson.service.options;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service for managing options arena functionality in lessons.
 * Similar to QuestionArenaService but executes commands per student choice.
 */
public final class OptionsArenaService {
    
    private final Plugin plugin;
    private final LessonService lessonService;
    
    // Arena configuration - offset from question arena to avoid overlap
    private static final int ARENA_Y_LEVEL = 200; // High in the sky
    private static final int ARENA_X_OFFSET = 1500; // Different from question arena (1000)
    private static final int ARENA_Z_OFFSET = 1500;
    
    private static final String DEFAULT_HEADER = "בחרו אפשרות!";
    
    public OptionsArenaService(Plugin plugin, LessonService lessonService) {
        this.plugin = plugin;
        this.lessonService = lessonService;
    }
    
    /**
     * Start an options arena for the given lesson session.
     * 
     * @param session The lesson session
     * @param teacher The teacher player
     * @param optionLabels Labels for each option
     * @param optionCommands Commands to execute for each option (list per option)
     * @return The created OptionsArenaState or null if failed
     */
    public OptionsArenaState startOptions(LessonSession session, Player teacher, 
                                          List<String> optionLabels, List<List<String>> optionCommands) {
        
        World world = teacher.getWorld();
        
        // Calculate arena origin position
        Location arenaOrigin = new Location(world, ARENA_X_OFFSET, ARENA_Y_LEVEL, ARENA_Z_OFFSET);
        
        // Create the state
        OptionsArenaState state = new OptionsArenaState(optionLabels, optionCommands, arenaOrigin);
        
        // Save and disable PVP state
        state.setPreviousPvpState(session.isPvpEnabled());
        session.setPvpEnabled(false);
        
        // Build the arena
        buildArena(state);
        
        // Create text displays for options
        spawnOptionDisplays(state);
        
        // Spawn header display
        spawnHeaderDisplay(state);
        
        // Save positions and teleport players
        teleportPlayers(session, teacher, state);
        
        // Apply vanish to students (not teacher) - includes hiding equipment
        applyVanish(session, teacher, state);
        
        // Hide overhead holograms for all participants
        hideOverheadForParticipants(session, teacher);
        
        // Show header title to all
        showHeaderTitle(session, teacher);
        
        return state;
    }
    
    /**
     * Build the barrier arena with wool floor sections.
     */
    private void buildArena(OptionsArenaState state) {
        Location origin = state.getArenaOrigin();
        World world = origin.getWorld();
        
        int totalWidth = state.getTotalWidth();
        int depth = state.getArenaDepth();
        int wallHeight = state.getWallHeight();
        int numOptions = state.getNumOptions();
        int optionWidth = state.getOptionWidth();
        
        // Generate floor with colored wool sections
        for (int optionIdx = 0; optionIdx < numOptions; optionIdx++) {
            Material woolMaterial = state.getOptionMaterial(optionIdx);
            int startX = optionIdx * optionWidth;
            
            for (int x = startX; x < startX + optionWidth; x++) {
                for (int z = 0; z < depth; z++) {
                    Location blockLoc = origin.clone().add(x, 0, z);
                    storeAndSetBlock(state, blockLoc, woolMaterial);
                }
            }
        }
        
        // Generate walls (barrier blocks around the perimeter)
        for (int y = 1; y <= wallHeight; y++) {
            // North wall (z = -1)
            for (int x = -1; x <= totalWidth; x++) {
                Location blockLoc = origin.clone().add(x, y, -1);
                storeAndSetBlock(state, blockLoc, Material.BARRIER);
            }
            // South wall (z = depth)
            for (int x = -1; x <= totalWidth; x++) {
                Location blockLoc = origin.clone().add(x, y, depth);
                storeAndSetBlock(state, blockLoc, Material.BARRIER);
            }
            // West wall (x = -1)
            for (int z = 0; z < depth; z++) {
                Location blockLoc = origin.clone().add(-1, y, z);
                storeAndSetBlock(state, blockLoc, Material.BARRIER);
            }
            // East wall (x = totalWidth)
            for (int z = 0; z < depth; z++) {
                Location blockLoc = origin.clone().add(totalWidth, y, z);
                storeAndSetBlock(state, blockLoc, Material.BARRIER);
            }
        }
        
        // Generate ceiling (barrier blocks)
        for (int x = -1; x <= totalWidth; x++) {
            for (int z = -1; z <= depth; z++) {
                Location blockLoc = origin.clone().add(x, wallHeight + 1, z);
                storeAndSetBlock(state, blockLoc, Material.BARRIER);
            }
        }
        
        // Generate floor barrier (below the wool to prevent falling)
        for (int x = -1; x <= totalWidth; x++) {
            for (int z = -1; z <= depth; z++) {
                Location blockLoc = origin.clone().add(x, -1, z);
                storeAndSetBlock(state, blockLoc, Material.BARRIER);
            }
        }
    }
    
    /**
     * Store original block and set new material.
     */
    private void storeAndSetBlock(OptionsArenaState state, Location location, Material material) {
        Block block = location.getBlock();
        state.storeOriginalBlock(location, block.getType());
        block.setType(material);
    }
    
    /**
     * Spawn text display entities for each option.
     * White text on black background.
     */
    private void spawnOptionDisplays(OptionsArenaState state) {
        for (int i = 0; i < state.getNumOptions(); i++) {
            String optionText = state.getOptionLabel(i);
            
            Location displayLoc = state.getOptionHologramLocation(i);
            World world = displayLoc.getWorld();
            
            TextDisplay display = (TextDisplay) world.spawnEntity(displayLoc, EntityType.TEXT_DISPLAY);
            // White text for all options
            display.setText("§f§l" + optionText);
            display.setBillboard(Display.Billboard.CENTER);
            display.setBackgroundColor(Color.fromARGB(220, 0, 0, 0)); // Black background
            display.setSeeThrough(false);
            
            // Make option text larger
            display.setTransformation(new org.bukkit.util.Transformation(
                new org.joml.Vector3f(0, 0, 0),
                new org.joml.AxisAngle4f(0, 0, 0, 1),
                new org.joml.Vector3f(2.0f, 2.0f, 2.0f),
                new org.joml.AxisAngle4f(0, 0, 0, 1)
            ));
            
            state.addSpawnedDisplay(display);
        }
    }
    
    /**
     * Spawn the header display above the arena.
     * Yellow text on black background, larger size.
     */
    private void spawnHeaderDisplay(OptionsArenaState state) {
        Location displayLoc = state.getHeaderDisplayLocation();
        World world = displayLoc.getWorld();
        
        TextDisplay display = (TextDisplay) world.spawnEntity(displayLoc, EntityType.TEXT_DISPLAY);
        // Yellow bold text for the header
        display.setText("§e§l" + DEFAULT_HEADER);
        display.setBillboard(Display.Billboard.CENTER);
        display.setBackgroundColor(Color.fromARGB(230, 0, 0, 0)); // Black background
        display.setSeeThrough(false);
        
        // Make header text much larger (3x scale)
        display.setTransformation(new org.bukkit.util.Transformation(
            new org.joml.Vector3f(0, 0, 0),
            new org.joml.AxisAngle4f(0, 0, 0, 1),
            new org.joml.Vector3f(3.0f, 3.0f, 3.0f),
            new org.joml.AxisAngle4f(0, 0, 0, 1)
        ));
        
        state.addSpawnedDisplay(display);
    }
    
    /**
     * Save positions and teleport all players to the arena.
     * If knightslock is active, uses pre-circle positions so students return to their original spots.
     */
    private void teleportPlayers(LessonSession session, Player teacher, OptionsArenaState state) {
        Location spawnLoc = state.getPlayerSpawnLocation();
        
        // Save and teleport teacher (teacher uses current location)
        state.savePreOptionsPosition(teacher.getUniqueId(), teacher.getLocation());
        teacher.teleport(spawnLoc);
        
        // Save and teleport students
        // If knightslock was active, use pre-circle positions so they return to original spots
        boolean hasPreCirclePositions = session.hasPreCirclePositions();
        
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student != null && student.isOnline()) {
                // Use pre-circle position if available, otherwise use current location
                Location returnLocation;
                if (hasPreCirclePositions) {
                    Location preCircle = session.getPreCirclePosition(studentId);
                    returnLocation = (preCircle != null) ? preCircle : student.getLocation();
                } else {
                    returnLocation = student.getLocation();
                }
                state.savePreOptionsPosition(studentId, returnLocation);
                student.teleport(spawnLoc);
            }
        }
    }
    
    /**
     * Apply vanish effect to all students (not teacher).
     * Uses invisibility + hiding from other players + clearing entire inventory.
     */
    private void applyVanish(LessonSession session, Player teacher, OptionsArenaState state) {
        // For each student, hide them completely
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student == null || !student.isOnline()) continue;
            
            // Store full inventory contents (all 36 slots)
            ItemStack[] inventoryContents = student.getInventory().getContents().clone();
            state.storeFullInventory(studentId, inventoryContents);
            
            // Store and clear equipment (armor and held items stored separately for compatibility)
            ItemStack[] armor = student.getInventory().getArmorContents().clone();
            ItemStack mainHand = student.getInventory().getItemInMainHand().clone();
            ItemStack offHand = student.getInventory().getItemInOffHand().clone();
            state.storeEquipment(studentId, armor, mainHand, offHand);
            
            // Clear entire inventory (students have nothing in arena)
            student.getInventory().clear();
            student.getInventory().setArmorContents(new ItemStack[4]);
            student.getInventory().setItemInOffHand(null);
            
            // Apply invisibility potion (long duration, no particles)
            student.addPotionEffect(new PotionEffect(
                PotionEffectType.INVISIBILITY, 
                20 * 60 * 10, // 10 minutes (will be removed when options resolved)
                0, 
                false, // ambient
                false, // particles - NO particles
                false  // icon
            ));
            
            // Hide this student from all other students (but not from teacher)
            for (UUID otherStudentId : session.getStudents()) {
                if (otherStudentId.equals(studentId)) continue;
                
                Player otherStudent = Bukkit.getPlayer(otherStudentId);
                if (otherStudent != null && otherStudent.isOnline()) {
                    otherStudent.hidePlayer(plugin, student);
                }
            }
        }
    }
    
    /**
     * Remove vanish effect from all students and restore their full inventory.
     */
    private void removeVanish(LessonSession session, Player teacher, OptionsArenaState state) {
        // For each student, show them and restore full inventory
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student == null || !student.isOnline()) continue;
            
            // Remove invisibility potion
            student.removePotionEffect(PotionEffectType.INVISIBILITY);
            
            // Restore full inventory contents
            if (state.hasStoredInventory(studentId)) {
                ItemStack[] inventoryContents = state.getStoredInventory(studentId);
                if (inventoryContents != null) {
                    student.getInventory().setContents(inventoryContents);
                }
            }
            
            // Restore armor and offhand (stored separately)
            if (state.hasStoredEquipment(studentId)) {
                ItemStack[] armor = state.getStoredArmor(studentId);
                ItemStack offHand = state.getStoredOffHand(studentId);
                
                if (armor != null) {
                    student.getInventory().setArmorContents(armor);
                }
                if (offHand != null) {
                    student.getInventory().setItemInOffHand(offHand);
                }
            }
            
            // Show this student to all other students
            for (UUID otherStudentId : session.getStudents()) {
                if (otherStudentId.equals(studentId)) continue;
                
                Player otherStudent = Bukkit.getPlayer(otherStudentId);
                if (otherStudent != null && otherStudent.isOnline()) {
                    otherStudent.showPlayer(plugin, student);
                }
            }
        }
    }
    
    /**
     * Show header title to all participants.
     */
    private void showHeaderTitle(LessonSession session, Player teacher) {
        Title title = Title.title(
            Component.text("§e§l" + DEFAULT_HEADER),
            Component.text("§7עברו לאפשרות שבחרתם!"),
            Title.Times.times(
                Duration.ofMillis(500),
                Duration.ofSeconds(4),
                Duration.ofMillis(500)
            )
        );
        
        teacher.showTitle(title);
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student != null && student.isOnline()) {
                student.showTitle(title);
            }
        }
    }
    
    /**
     * Execute options - called when teacher runs /lesson answerOptions
     * First detects each student's choice, then teleports everyone back,
     * then executes commands at their original positions.
     * No countdown - executes immediately.
     * 
     * @param session The lesson session
     * @param teacher The teacher player
     * @param state The options arena state
     */
    public void executeOptions(LessonSession session, Player teacher, OptionsArenaState state) {
        // Store teacherId before any operations to ensure we can clear state
        final UUID teacherId = teacher.getUniqueId();
        
        // First, detect and store each student's choice while still in arena
        Map<UUID, Integer> studentChoices = new HashMap<>();
        plugin.getLogger().info("[OptionsArena] Detecting choices for " + session.getStudents().size() + " students");
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student == null || !student.isOnline()) {
                plugin.getLogger().info("[OptionsArena] Student " + studentId + " is offline, skipping");
                continue;
            }
            
            int optionIndex = detectStudentChoice(student, state);
            if (optionIndex >= 0) {
                studentChoices.put(studentId, optionIndex);
                plugin.getLogger().info("[OptionsArena] " + student.getName() + " chose option " + optionIndex + " (" + state.getOptionLabel(optionIndex) + ")");
            } else {
                plugin.getLogger().warning("[OptionsArena] " + student.getName() + " could not be detected on any option! Position: " + student.getLocation());
            }
        }
        plugin.getLogger().info("[OptionsArena] Total choices detected: " + studentChoices.size());
        
        // CRITICAL: Clear the state FIRST to prevent "already active" issues
        // This ensures subsequent options commands can start even if cleanup partially fails
        lessonService.clearOptionsArenaState(teacherId);
        
        try {
            // Remove vanish from all students (restores equipment)
            removeVanish(session, teacher, state);
            
            // Cleanup arena and teleport everyone back to original positions
            cleanupArenaAndReturn(session, teacher, state);
            
            // Play execution sound
            if (teacher.isOnline()) {
                teacher.playSound(teacher.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
            }
            
            // Now execute commands for each student at their original position
            for (Map.Entry<UUID, Integer> entry : studentChoices.entrySet()) {
                Player student = Bukkit.getPlayer(entry.getKey());
                if (student == null || !student.isOnline()) continue;
                
                int optionIndex = entry.getValue();
                executeCommandsForStudent(student, state, optionIndex);
            }
            
            // Send confirmation to teacher
            if (teacher.isOnline()) {
                teacher.sendMessage("§a פקודות הופעלו לכל התלמידים!");
                teacher.sendMessage("§a בחירת אפשרויות הסתיימה. כולם הוחזרו למקומותיהם.");
            }
        } catch (Exception e) {
            // Log error but state is already cleared, so new options can start
            plugin.getLogger().warning("Error during options arena execution: " + e.getMessage());
        }
    }
    
    /**
     * Detect which option a student chose based on their position in the arena.
     * @return option index or -1 if not found
     */
    private int detectStudentChoice(Player student, OptionsArenaState state) {
        Location playerLoc = student.getLocation();
        
        // Use position-based detection (more reliable when colors repeat)
        int optionIndex = state.getOptionIndexForPosition(playerLoc);
        
        if (optionIndex < 0) {
            // Fallback: try material-based detection
            Block standingOn = playerLoc.clone().add(0, -1, 0).getBlock();
            Material floorMaterial = standingOn.getType();
            optionIndex = state.getOptionIndexForMaterial(floorMaterial);
        }
        
        return optionIndex;
    }
    
    /**
     * Execute commands for a specific student based on their stored choice.
     */
    private void executeCommandsForStudent(Player student, OptionsArenaState state, int optionIndex) {
        List<String> commands = state.getOptionCommands(optionIndex);
        String optionLabel = state.getOptionLabel(optionIndex);
        
        plugin.getLogger().info("[OptionsArena] Executing " + commands.size() + " commands for " + student.getName() + " (option " + optionIndex + ": " + optionLabel + ")");
        
        // Execute each command as if the student ran it
        for (String command : commands) {
            executeCommandAsPlayer(student, command);
        }
        
        // Show feedback to student
        showOptionFeedback(student, optionLabel);
    }
    
    /**
     * Execute a command as if the player ran it.
     * Handles @s selector and relative coordinates.
     */
    private void executeCommandAsPlayer(Player player, String command) {
        // Strip minecraft: prefix if present (Paper handles this automatically)
        String cleanCommand = command;
        if (cleanCommand.startsWith("minecraft:")) {
            cleanCommand = cleanCommand.substring("minecraft:".length());
        }
        
        // Replace @s with the player's name for direct execution
        String processedCommand = cleanCommand.replace("@s", player.getName());
        
        plugin.getLogger().info("[OptionsArena] Executing command for " + player.getName() + ": " + processedCommand);
        
        // Execute directly with player name substituted - simpler and more reliable
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), processedCommand);
    }
    
    /**
     * Show feedback to student about their choice.
     */
    private void showOptionFeedback(Player player, String optionLabel) {
        Title title = Title.title(
            Component.text("§a§l" + optionLabel),
            Component.text("§7הבחירה שלך!"),
            Title.Times.times(
                Duration.ofMillis(200),
                Duration.ofSeconds(2),
                Duration.ofMillis(500)
            )
        );
        player.showTitle(title);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
    }
    
    /**
     * Hide overhead holograms for all arena participants.
     */
    private void hideOverheadForParticipants(LessonSession session, Player teacher) {
        if (plugin instanceof OverheadCursorPlugin) {
            OverheadCursorPlugin overheadPlugin = (OverheadCursorPlugin) plugin;
            
            // Hide teacher's overhead
            overheadPlugin.hideOverheadForPlayer(teacher.getUniqueId());
            
            // Hide all students' overhead
            for (UUID studentId : session.getStudents()) {
                overheadPlugin.hideOverheadForPlayer(studentId);
            }
        }
    }
    
    /**
     * Show overhead holograms for all arena participants (restore after arena).
     */
    private void showOverheadForParticipants(LessonSession session, Player teacher) {
        if (plugin instanceof OverheadCursorPlugin) {
            OverheadCursorPlugin overheadPlugin = (OverheadCursorPlugin) plugin;
            
            // Show teacher's overhead
            overheadPlugin.showOverheadForPlayer(teacher.getUniqueId());
            
            // Show all students' overhead
            for (UUID studentId : session.getStudents()) {
                overheadPlugin.showOverheadForPlayer(studentId);
            }
        }
    }
    
    /**
     * Clean up the arena and teleport players back to their original positions.
     * Does NOT clear state or send completion message - those are handled separately.
     */
    private void cleanupArenaAndReturn(LessonSession session, Player teacher, OptionsArenaState state) {
        // Clear text displays
        state.clearSpawnedDisplays();
        
        // Restore original blocks
        for (var entry : state.getOriginalBlocks().entrySet()) {
            entry.getKey().getBlock().setType(entry.getValue());
        }
        
        // Teleport players back to their original positions
        Location teacherOriginal = state.getPreOptionsPosition(teacher.getUniqueId());
        if (teacherOriginal != null) {
            teacher.teleport(teacherOriginal);
        }
        
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student == null || !student.isOnline()) continue;
            
            Location studentOriginal = state.getPreOptionsPosition(studentId);
            if (studentOriginal != null) {
                student.teleport(studentOriginal);
            }
        }
        
        // Restore PVP state
        session.setPvpEnabled(state.getPreviousPvpState());
        
        // Show overhead holograms again
        showOverheadForParticipants(session, teacher);
    }
    
    /**
     * Force cleanup if arena is active (e.g., lesson ends).
     * Note: State clearing is handled by the caller (LessonService.endLesson).
     */
    public void forceCleanup(LessonSession session, Player teacher, OptionsArenaState state) {
        if (state == null) return;
        
        try {
            // Remove vanish and restore equipment
            removeVanish(session, teacher, state);
            
            // Clear displays
            state.clearSpawnedDisplays();
            
            // Restore blocks
            for (var entry : state.getOriginalBlocks().entrySet()) {
                try {
                    entry.getKey().getBlock().setType(entry.getValue());
                } catch (Exception e) {
                    // Continue cleanup even if a block fails
                }
            }
            
            // Teleport back
            if (teacher != null && teacher.isOnline()) {
                Location teacherOriginal = state.getPreOptionsPosition(teacher.getUniqueId());
                if (teacherOriginal != null) {
                    teacher.teleport(teacherOriginal);
                }
            }
            
            for (UUID studentId : session.getStudents()) {
                Player student = Bukkit.getPlayer(studentId);
                if (student == null || !student.isOnline()) continue;
                
                Location studentOriginal = state.getPreOptionsPosition(studentId);
                if (studentOriginal != null) {
                    student.teleport(studentOriginal);
                }
            }
            
            // Restore PVP state
            session.setPvpEnabled(state.getPreviousPvpState());
            
            // Show overhead holograms again
            if (teacher != null) {
                showOverheadForParticipants(session, teacher);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Error during forced options arena cleanup: " + e.getMessage());
        }
    }
}

