package com.englishroom.overhead.lesson.listener;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.group.GroupManager;
import com.englishroom.overhead.lesson.service.CustomGameMode;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;

public class StudentConnectionListener implements Listener {
    private final LessonService lessonService;
    private final Map<UUID, Location> lastLessonLocations = new HashMap<>();

    public StudentConnectionListener(LessonService lessonService) {
        this.lessonService = lessonService;
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        Optional<UUID> teacherIdOpt = this.lessonService.findTeacherForStudent(playerId);
        boolean isInLesson = teacherIdOpt.isPresent() || this.lessonService.getSession(playerId).isPresent();
        
        if (isInLesson) {
            this.lastLessonLocations.put(playerId, player.getLocation());
            if (teacherIdOpt.isPresent()) {
                UUID teacherId = teacherIdOpt.get();
                Boolean grantedFlight = this.lessonService.getGrantedFlightStates().remove(playerId);
                if (grantedFlight != null) {
                    player.setAllowFlight(false);
                }
                Map<Location, Material> originalBlocks = this.lessonService.getOriginalBarrierBlocks().remove(playerId);
                if (originalBlocks != null) {
                    for (Map.Entry<Location, Material> entry : originalBlocks.entrySet()) {
                        entry.getKey().getBlock().setType(entry.getValue());
                    }
                }
                Player teacher = this.lessonService.getPlugin().getServer().getPlayer(teacherId);
                if (teacher != null && teacher.isOnline()) {
                    teacher.sendMessage("התלמיד " + player.getDisplayName() + " יצא מהשיעור. (מהשרת)");
                }
            }
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();

        // Check if this is a new/deleted player (no overhead name)
        if (this.lessonService.getPlugin() instanceof OverheadCursorPlugin overheadPlugin) {
            String overheadName = overheadPlugin.getStoredText(playerId);
            if (overheadName == null || overheadName.isEmpty()) {
                // New player - send to tutorial world in adventure mode
                handleNewPlayer(player);
                return;
            }
        }

        Optional<UUID> teacherIdOpt = this.lessonService.findTeacherForStudent(playerId);
        Optional<LessonSession> teacherSessionOpt = this.lessonService.getSession(playerId);
        boolean autoJoinedFullLobby = false;
        boolean autoJoinedFromGroup = false;

        boolean isInLesson = teacherIdOpt.isPresent() || teacherSessionOpt.isPresent();

        // Check for FULLLOBBY auto-join - override any current lesson status
        Optional<UUID> fullLobbyTeacherIdOpt = this.lessonService.findActiveFullLobbyTeacherId();
        if (fullLobbyTeacherIdOpt.isPresent()) {
            UUID fullLobbyTeacherId = fullLobbyTeacherIdOpt.get();
            
            // Skip if player IS the fulllobby teacher
            if (!playerId.equals(fullLobbyTeacherId)) {
                // Check if player is OP - they become co-teacher
                if (player.isOp()) {
                    // Add as co-teacher (not student)
                    this.lessonService.addCoTeacher(fullLobbyTeacherId, playerId);
                    teacherIdOpt = Optional.of(fullLobbyTeacherId);
                    isInLesson = true;
                    autoJoinedFullLobby = true;
                    
                    // Give co-teacher hotbar
                    this.lessonService.giveCoTeacherHotbar(player);
                    
                    player.sendMessage(ChatColor.GOLD + "הצטרפת כמורה-עזר לשיעור FULLLOBBY!");
                } else {
                    // Remove from any existing lesson first
                    if (teacherIdOpt.isPresent() && !teacherIdOpt.get().equals(fullLobbyTeacherId)) {
                        this.lessonService.removePlayer(teacherIdOpt.get(), playerId, "Moved to FULLLOBBY lesson");
                    }
                    
                    // Add as student to fulllobby
                    this.lessonService.addPlayer(fullLobbyTeacherId, playerId, "Auto-joined FULLLOBBY on join");
                    teacherIdOpt = Optional.of(fullLobbyTeacherId);
                    isInLesson = true;
                    autoJoinedFullLobby = true;
                    
                    // Teleport to spawner or teacher
                    Optional<LessonSession> fullLobbySession = this.lessonService.getSession(fullLobbyTeacherId);
                    if (fullLobbySession.isPresent()) {
                        Location spawner = fullLobbySession.get().getRespawnLocation();
                        if (spawner != null) {
                            player.teleport(spawner);
                        } else {
                            Player teacher = Bukkit.getPlayer(fullLobbyTeacherId);
                            if (teacher != null && teacher.isOnline()) {
                                player.teleport(teacher.getLocation());
                            }
                        }
                    }
                }
            }
        }
        
        // Check for group-based lesson auto-join
        if (!isInLesson && this.lessonService.getPlugin() instanceof OverheadCursorPlugin overheadPlugin) {
            GroupManager groupManager = overheadPlugin.getGroupManager();
            if (groupManager != null) {
                // Get all groups this player belongs to
                List<GroupManager.GroupData> playerGroups = groupManager.getPlayerGroups(playerId);
                
                for (GroupManager.GroupData group : playerGroups) {
                    // Check if there's an active lesson for this group
                    Optional<UUID> groupTeacherIdOpt = this.lessonService.findTeacherForGroup(group.getGroupId());
                    if (groupTeacherIdOpt.isPresent()) {
                        UUID groupTeacherId = groupTeacherIdOpt.get();
                        this.lessonService.addPlayer(groupTeacherId, playerId, "Auto-joined from group: " + group.getGroupId());
                        teacherIdOpt = Optional.of(groupTeacherId);
                        isInLesson = true;
                        autoJoinedFromGroup = true;
                        
                        // Teleport player to teacher
                        Player teacher = this.lessonService.getPlugin().getServer().getPlayer(groupTeacherId);
                        if (teacher != null && teacher.isOnline()) {
                            player.teleport(teacher.getLocation());
                        }
                        break; // Join first matching group lesson
                    }
                }
            }
        }
        
        // Players keep their current gamemode unless they join a lesson
        // Teachers are not affected
        
        if (isInLesson) {
            Location lastLocation = this.lastLessonLocations.get(playerId);
            if (lastLocation != null && !autoJoinedFromGroup) {
                player.teleport(lastLocation);
                this.lastLessonLocations.remove(playerId);
            }
            
            UUID teacherId;
            Optional<LessonSession> sessionOpt;
            if (teacherIdOpt.isPresent() && (sessionOpt = this.lessonService.getSession(teacherId = teacherIdOpt.get())).isPresent()) {
                LessonSession session = sessionOpt.get();
                Player teacher = this.lessonService.getPlugin().getServer().getPlayer(teacherId);
                if (teacher != null && teacher.isOnline()) {
                    if (autoJoinedFullLobby) {
                        teacher.sendMessage(ChatColor.AQUA + "השחקן " + player.getDisplayName() + " הצטרף אוטומטית לשיעור FULLLOBBY.");
                    } else if (autoJoinedFromGroup) {
                        teacher.sendMessage(ChatColor.AQUA + "השחקן " + player.getDisplayName() + " הצטרף אוטומטית מהקבוצה.");
                    } else {
                        teacher.sendMessage("התלמיד " + player.getDisplayName() + " חזר לשיעור!");
                    }
                }
                if (autoJoinedFullLobby) {
                    player.sendMessage(ChatColor.AQUA + "נכנסת לשרת בזמן שיעור FULLLOBBY פעיל, והצטרפת אוטומטית לשיעור.");
                } else if (autoJoinedFromGroup) {
                    player.sendMessage(ChatColor.AQUA + "נכנסת לשרת בזמן שיעור פעיל לקבוצה שלך, והצטרפת אוטומטית.");
                }
                if (!this.lessonService.getOriginalStudentGamemodes().containsKey(playerId)) {
                    this.lessonService.getOriginalStudentGamemodes().put(playerId, player.getGameMode());
                    // Set to ADVENTURE by default for students in lessons
                    this.lessonService.setPlayerCustomGamemode(playerId, CustomGameMode.ADVENTURE);
                }
                
                // If knightslock (circle of knights) is active, reapply the barrier cage for the rejoining student
                if (session.isCircleActive() && !session.isCoTeacher(playerId)) {
                    final UUID finalTeacherId = teacherId;
                    // Delay slightly to ensure player has fully loaded and teleported
                    Bukkit.getScheduler().runTaskLater(this.lessonService.getPlugin(), () -> {
                        if (player.isOnline()) {
                            this.lessonService.reapplyKnightsLockForStudent(finalTeacherId, playerId);
                        }
                    }, 5L);
                }
            }
        } else {
            // Player is not in a lesson - send them to t_hub world
            // (This is for existing players who have overhead names)
            this.lastLessonLocations.remove(playerId); // Clear any stored lesson location
            this.teleportToHub(player);
        }
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        Optional<UUID> teacherIdOpt = this.lessonService.findTeacherForStudent(playerId);
        Optional<LessonSession> teacherSessionOpt = this.lessonService.getSession(playerId);
        if (!teacherIdOpt.isPresent() && !teacherSessionOpt.isPresent()) {
            this.lessonService.getPlugin().getServer().getScheduler().runTask(
                this.lessonService.getPlugin(), 
                () -> this.teleportToServerSpawnpoint(player)
            );
        }
    }

    private void teleportToServerSpawnpoint(Player player) {
        if (!this.lessonService.getPlugin().getConfig().contains("serverSpawnpoint")) {
            return;
        }
        String worldName = this.lessonService.getPlugin().getConfig().getString("serverSpawnpoint.world");
        double x = this.lessonService.getPlugin().getConfig().getDouble("serverSpawnpoint.x");
        double y = this.lessonService.getPlugin().getConfig().getDouble("serverSpawnpoint.y");
        double z = this.lessonService.getPlugin().getConfig().getDouble("serverSpawnpoint.z");
        float yaw = (float) this.lessonService.getPlugin().getConfig().getDouble("serverSpawnpoint.yaw");
        float pitch = (float) this.lessonService.getPlugin().getConfig().getDouble("serverSpawnpoint.pitch");
        World world = this.lessonService.getPlugin().getServer().getWorld(worldName);
        if (world != null) {
            Location spawnLocation = new Location(world, x, y, z, yaw, pitch);
            player.teleport(spawnLocation);
        }
    }

    /**
     * Teleport a player to the t_hub world (for existing players not in a lesson).
     */
    private void teleportToHub(Player player) {
        World hubWorld = Bukkit.getWorld("t_hub");
        if (hubWorld == null) {
            // Fallback to server spawnpoint if t_hub doesn't exist
            this.teleportToServerSpawnpoint(player);
            return;
        }
        
        // Teleport to hub world spawn
        Location spawnLocation = hubWorld.getSpawnLocation();
        player.teleport(spawnLocation);
    }

    /**
     * Handle new player (no overhead name) - send to tutorial world in adventure mode.
     */
    private void handleNewPlayer(Player player) {
        // Find the tutorial world
        World tutorialWorld = Bukkit.getWorld("tutorial");
        if (tutorialWorld == null) {
            // Fallback: just set adventure mode without teleporting
            player.setGameMode(GameMode.ADVENTURE);
            player.sendMessage(ChatColor.YELLOW + "ברוכים הבאים! אתה שחקן חדש.");
            return;
        }
        
        // Teleport to tutorial world spawn
        Location spawnLocation = tutorialWorld.getSpawnLocation();
        player.teleport(spawnLocation);
        
        // Set adventure mode
        player.setGameMode(GameMode.ADVENTURE);
        
        player.sendMessage(ChatColor.YELLOW + "ברוכים הבאים לעולם המדריך! השלם את ההדרכה כדי להתקדם.");
    }

    /**
     * Ensure new players in tutorial world stay in adventure mode.
     */
    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        
        // Check if player has overhead name
        if (this.lessonService.getPlugin() instanceof OverheadCursorPlugin overheadPlugin) {
            String overheadName = overheadPlugin.getStoredText(playerId);
            if (overheadName == null || overheadName.isEmpty()) {
                // New player - if they're in tutorial world, force adventure mode
                if (player.getWorld().getName().equalsIgnoreCase("tutorial")) {
                    player.setGameMode(GameMode.ADVENTURE);
                }
            }
        }
    }
}

