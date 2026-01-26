package com.englishroom.overhead.lesson.service.question;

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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Service for managing question arena functionality in lessons.
 */
public final class QuestionArenaService {
    
    private final Plugin plugin;
    private final LessonService lessonService;
    
    // Arena configuration
    private static final int ARENA_Y_LEVEL = 200; // High in the sky
    private static final int ARENA_X_OFFSET = 1000; // Far from spawn
    private static final int ARENA_Z_OFFSET = 1000;
    
    public QuestionArenaService(Plugin plugin, LessonService lessonService) {
        this.plugin = plugin;
        this.lessonService = lessonService;
    }
    
    /**
     * Start a question arena for the given lesson session (no reward commands).
     * 
     * @param session The lesson session
     * @param teacher The teacher player
     * @param questionText The question text
     * @param correctAnswer The correct answer
     * @param wrongAnswers List of wrong answers
     * @return The created QuestionArenaState or null if failed
     */
    public QuestionArenaState startQuestion(LessonSession session, Player teacher, 
                                            String questionText, String correctAnswer, 
                                            List<String> wrongAnswers) {
        return startQuestion(session, teacher, questionText, correctAnswer, wrongAnswers, new ArrayList<>());
    }
    
    /**
     * Start a question arena for the given lesson session with reward commands.
     * 
     * @param session The lesson session
     * @param teacher The teacher player
     * @param questionText The question text
     * @param correctAnswer The correct answer
     * @param wrongAnswers List of wrong answers
     * @param rewardCommands Commands to execute for students who answer correctly
     * @return The created QuestionArenaState or null if failed
     */
    public QuestionArenaState startQuestion(LessonSession session, Player teacher, 
                                            String questionText, String correctAnswer, 
                                            List<String> wrongAnswers, List<String> rewardCommands) {
        
        World world = teacher.getWorld();
        
        // Build the options list and randomize
        List<String> allOptions = new ArrayList<>();
        allOptions.add(correctAnswer);
        allOptions.addAll(wrongAnswers);
        
        // Shuffle to randomize positions
        Collections.shuffle(allOptions);
        
        // Find the correct answer index after shuffling
        int correctIndex = allOptions.indexOf(correctAnswer);
        
        // Calculate arena origin position
        Location arenaOrigin = new Location(world, ARENA_X_OFFSET, ARENA_Y_LEVEL, ARENA_Z_OFFSET);
        
        // Create the state
        QuestionArenaState state = new QuestionArenaState(
            questionText, correctAnswer, wrongAnswers, 
            arenaOrigin, correctIndex, allOptions
        );
        
        // Store reward commands
        state.setRewardCommands(rewardCommands);
        
        // Save and disable PVP state
        state.setPreviousPvpState(session.isPvpEnabled());
        session.setPvpEnabled(false);
        
        // Build the arena
        buildArena(state);
        
        // Create text displays for options
        spawnOptionDisplays(state);
        
        // Spawn question display
        spawnQuestionDisplay(state, questionText);
        
        // Save positions and teleport players
        teleportPlayers(session, teacher, state);
        
        // Apply vanish to students (not teacher) - includes hiding equipment
        applyVanish(session, teacher, state);
        
        // Hide overhead holograms for all participants
        hideOverheadForParticipants(session, teacher);
        
        // Show question title to all
        showQuestionTitle(session, teacher, questionText);
        
        return state;
    }
    
    /**
     * Build the barrier arena with wool floor sections.
     */
    private void buildArena(QuestionArenaState state) {
        Location origin = state.getArenaOrigin();
        World world = origin.getWorld();
        
        int totalWidth = state.getTotalWidth();
        int depth = state.getArenaDepth();
        int wallHeight = state.getWallHeight();
        int numOptions = state.getAllOptions().size();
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
    private void storeAndSetBlock(QuestionArenaState state, Location location, Material material) {
        Block block = location.getBlock();
        state.storeOriginalBlock(location, block.getType());
        block.setType(material);
    }
    
    /**
     * Spawn text display entities for each option.
     * All answers use white text on black background.
     */
    private void spawnOptionDisplays(QuestionArenaState state) {
        List<String> options = state.getAllOptions();
        
        for (int i = 0; i < options.size(); i++) {
            String optionText = options.get(i);
            
            Location displayLoc = state.getOptionHologramLocation(i);
            World world = displayLoc.getWorld();
            
            TextDisplay display = (TextDisplay) world.spawnEntity(displayLoc, EntityType.TEXT_DISPLAY);
            // White text for all answers
            display.setText("§f§l" + optionText);
            display.setBillboard(Display.Billboard.CENTER);
            display.setBackgroundColor(Color.fromARGB(220, 0, 0, 0)); // Black background
            display.setSeeThrough(false);
            
            // Make answer text larger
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
     * Spawn the question display above the arena.
     * Yellow text on black background, larger size.
     */
    private void spawnQuestionDisplay(QuestionArenaState state, String questionText) {
        Location displayLoc = state.getQuestionDisplayLocation();
        World world = displayLoc.getWorld();
        
        TextDisplay display = (TextDisplay) world.spawnEntity(displayLoc, EntityType.TEXT_DISPLAY);
        // Yellow bold text for the question
        display.setText("§e§l" + questionText);
        display.setBillboard(Display.Billboard.CENTER);
        display.setBackgroundColor(Color.fromARGB(230, 0, 0, 0)); // Black background
        display.setSeeThrough(false);
        
        // Make question text much larger (3x scale)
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
    private void teleportPlayers(LessonSession session, Player teacher, QuestionArenaState state) {
        Location spawnLoc = state.getPlayerSpawnLocation();
        
        // Save and teleport teacher (teacher uses current location)
        state.savePreQuestionPosition(teacher.getUniqueId(), teacher.getLocation());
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
                state.savePreQuestionPosition(studentId, returnLocation);
                student.teleport(spawnLoc);
            }
        }
    }
    
    /**
     * Apply vanish effect to all students (not teacher).
     * Uses invisibility + hiding from other players + clearing entire inventory.
     */
    private void applyVanish(LessonSession session, Player teacher, QuestionArenaState state) {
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
                20 * 60 * 10, // 10 minutes (will be removed when answers revealed)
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
    private void removeVanish(LessonSession session, Player teacher, QuestionArenaState state) {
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
     * Show question title to all participants.
     */
    private void showQuestionTitle(LessonSession session, Player teacher, String questionText) {
        Title title = Title.title(
            Component.text("§e§l" + questionText),
            Component.text("§7בחרו את התשובה הנכונה!"),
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
     * Reveal answers - called when teacher runs /lesson answerQuestion
     * 
     * @param session The lesson session
     * @param teacher The teacher player
     * @param state The question arena state
     */
    public void revealAnswers(LessonSession session, Player teacher, QuestionArenaState state) {
        // Start 5 second countdown
        startCountdown(session, teacher, state, 5);
    }
    
    /**
     * Start the countdown before revealing answers.
     */
    private void startCountdown(LessonSession session, Player teacher, QuestionArenaState state, int seconds) {
        new BukkitRunnable() {
            int remaining = seconds;
            
            @Override
            public void run() {
                if (remaining > 0) {
                    // Show countdown title
                    Title title = Title.title(
                        Component.text("§e§l" + remaining),
                        Component.text("§7מתגלים..."),
                        Title.Times.times(
                            Duration.ofMillis(0),
                            Duration.ofMillis(1100),
                            Duration.ofMillis(0)
                        )
                    );
                    
                    teacher.showTitle(title);
                    teacher.playSound(teacher.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.0f);
                    
                    for (UUID studentId : session.getStudents()) {
                        Player student = Bukkit.getPlayer(studentId);
                        if (student != null && student.isOnline()) {
                            student.showTitle(title);
                            student.playSound(student.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.0f);
                        }
                    }
                    
                    remaining--;
                } else {
                    // Countdown finished - reveal!
                    cancel();
                    onCountdownFinished(session, teacher, state);
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }
    
    /**
     * Called when the countdown finishes - reveal positions and check answers.
     */
    private void onCountdownFinished(LessonSession session, Player teacher, QuestionArenaState state) {
        // Store teacherId before any async operations to ensure we can clear state
        final UUID teacherId = teacher.getUniqueId();
        
        // Remove vanish from all students (restores equipment)
        removeVanish(session, teacher, state);
        
        // Play reveal sound
        if (teacher.isOnline()) {
            teacher.playSound(teacher.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        }
        
        // Send correct answer in chat to all participants
        String correctAnswer = state.getCorrectAnswer();
        String correctAnswerMessage = "§a§l התשובה הנכונה: §f" + correctAnswer;
        if (teacher.isOnline()) {
            teacher.sendMessage(correctAnswerMessage);
        }
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student != null && student.isOnline()) {
                student.sendMessage(correctAnswerMessage);
            }
        }
        
        // Check each student's answer
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student == null || !student.isOnline()) continue;
            
            checkPlayerAnswer(student, state);
        }
        
        // Schedule cleanup and return after 5 seconds
        new BukkitRunnable() {
            @Override
            public void run() {
                cleanupAndReturn(session, teacherId, state);
            }
        }.runTaskLater(plugin, 20L * 5);
    }
    
    /**
     * Check a player's answer and show feedback.
     * Rewards are given later after returning to original position.
     */
    private void checkPlayerAnswer(Player player, QuestionArenaState state) {
        Location playerLoc = player.getLocation();
        Block standingOn = playerLoc.clone().add(0, -1, 0).getBlock();
        Material floorMaterial = standingOn.getType();
        
        boolean correct = state.isCorrectMaterial(floorMaterial);
        
        if (correct) {
            // Correct answer! Track for reward after returning
            state.addCorrectAnswerer(player.getUniqueId());
            showCorrectFeedback(player);
        } else {
            // Wrong answer (or not standing on any option)
            showWrongFeedback(player);
        }
    }
    
    /**
     * Execute a command as if the player ran it.
     * Handles @s selector and relative coordinates.
     */
    private void executeCommandAsPlayer(Player player, String command) {
        // Execute the command through the server console with execute as the player
        // This ensures proper permission handling and selector resolution
        String executeCommand = "execute as " + player.getName() + " at @s run " + command;
        
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), executeCommand);
    }
    
    /**
     * Show correct answer feedback.
     */
    private void showCorrectFeedback(Player player) {
        Title title = Title.title(
            Component.text("§a§l✓ נכון!"),
            Component.text("§a+1 מטבע אומץ"),
            Title.Times.times(
                Duration.ofMillis(200),
                Duration.ofSeconds(2),
                Duration.ofMillis(500)
            )
        );
        player.showTitle(title);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.5f);
    }
    
    /**
     * Show wrong answer feedback.
     */
    private void showWrongFeedback(Player player) {
        Title title = Title.title(
            Component.text("§c§lטעות!"),
            Component.empty(),
            Title.Times.times(
                Duration.ofMillis(200),
                Duration.ofSeconds(2),
                Duration.ofMillis(500)
            )
        );
        player.showTitle(title);
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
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
        showOverheadForParticipantsById(session, teacher.getUniqueId());
    }
    
    /**
     * Show overhead holograms for all arena participants by UUID (handles offline teacher).
     */
    private void showOverheadForParticipantsById(LessonSession session, UUID teacherId) {
        if (plugin instanceof OverheadCursorPlugin) {
            OverheadCursorPlugin overheadPlugin = (OverheadCursorPlugin) plugin;
            
            // Show teacher's overhead
            overheadPlugin.showOverheadForPlayer(teacherId);
            
            // Show all students' overhead
            for (UUID studentId : session.getStudents()) {
                overheadPlugin.showOverheadForPlayer(studentId);
            }
        }
    }
    
    /**
     * Clean up the arena, teleport players back, then give rewards to correct answerers.
     * Uses teacherId instead of Player to handle cases where teacher may have gone offline.
     */
    private void cleanupAndReturn(LessonSession session, UUID teacherId, QuestionArenaState state) {
        // CRITICAL: Clear the state FIRST to prevent "already active" issues
        // This ensures subsequent questions can start even if cleanup partially fails
        lessonService.clearQuestionArenaState(teacherId);
        
        try {
            // Clear text displays
            state.clearSpawnedDisplays();
            
            // Restore original blocks
            for (var entry : state.getOriginalBlocks().entrySet()) {
                try {
                    entry.getKey().getBlock().setType(entry.getValue());
                } catch (Exception e) {
                    // Continue cleanup even if a block fails
                }
            }
            
            // Get teacher (may be offline now)
            Player teacher = Bukkit.getPlayer(teacherId);
            
            // Teleport players back to their original positions
            if (teacher != null && teacher.isOnline()) {
                Location teacherOriginal = state.getPreQuestionPosition(teacherId);
                if (teacherOriginal != null) {
                    teacher.teleport(teacherOriginal);
                }
            }
            
            for (UUID studentId : session.getStudents()) {
                Player student = Bukkit.getPlayer(studentId);
                if (student == null || !student.isOnline()) continue;
                
                Location studentOriginal = state.getPreQuestionPosition(studentId);
                if (studentOriginal != null) {
                    student.teleport(studentOriginal);
                }
            }
            
            // Restore PVP state
            session.setPvpEnabled(state.getPreviousPvpState());
            
            // Show overhead holograms again (teacher may be null if offline)
            showOverheadForParticipantsById(session, teacherId);
            
            // NOW give rewards to correct answerers (after they've returned to original positions)
            giveRewardsToCorrectAnswerers(state);
            
            // Notify teacher if online
            if (teacher != null && teacher.isOnline()) {
                teacher.sendMessage("§a שאלה הסתיימה. כולם הוחזרו למקומותיהם.");
            }
        } catch (Exception e) {
            // Log error but state is already cleared, so new questions can start
            plugin.getLogger().warning("Error during question arena cleanup: " + e.getMessage());
        }
    }
    
    /**
     * Give rewards to all students who answered correctly.
     * Called after players have returned to their original positions.
     */
    private void giveRewardsToCorrectAnswerers(QuestionArenaState state) {
        for (UUID playerId : state.getCorrectAnswerers()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player == null || !player.isOnline()) continue;
            
            // Award 1 CC
            if (plugin instanceof OverheadCursorPlugin) {
                OverheadCursorPlugin overheadPlugin = (OverheadCursorPlugin) plugin;
                overheadPlugin.addCCToPlayer(player.getUniqueId(), player.getName(), 1, false);
            }
            
            // Execute reward commands if any
            if (state.hasRewardCommands()) {
                for (String command : state.getRewardCommands()) {
                    executeCommandAsPlayer(player, command);
                }
            }
        }
    }
    
    /**
     * Force cleanup if arena is active (e.g., lesson ends).
     * Note: State clearing is handled by the caller (LessonService.endLesson).
     */
    public void forceCleanup(LessonSession session, Player teacher, QuestionArenaState state) {
        if (state == null) return;
        
        try {
            // Remove vanish and restore full inventory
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
                Location teacherOriginal = state.getPreQuestionPosition(teacher.getUniqueId());
                if (teacherOriginal != null) {
                    teacher.teleport(teacherOriginal);
                }
            }
            
            for (UUID studentId : session.getStudents()) {
                Player student = Bukkit.getPlayer(studentId);
                if (student == null || !student.isOnline()) continue;
                
                Location studentOriginal = state.getPreQuestionPosition(studentId);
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
            plugin.getLogger().warning("Error during forced question arena cleanup: " + e.getMessage());
        }
    }
}

