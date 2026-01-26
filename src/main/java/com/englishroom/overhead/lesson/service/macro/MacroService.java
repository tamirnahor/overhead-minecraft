package com.englishroom.overhead.lesson.service.macro;

import com.englishroom.overhead.lesson.service.CustomGameMode;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.service.MacroType;
import com.englishroom.overhead.lesson.service.TeacherData;
import com.englishroom.overhead.lesson.service.firework.FireworkService;
import com.englishroom.overhead.lesson.service.student.StudentService;
import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

public final class MacroService {
    private final Plugin plugin;
    private final StudentService studentService;
    private final FireworkService fireworkService;
    private final LessonService lessonService;

    public enum MonsterSize {
        SMALL,
        NORMAL,
        BIG,
        HUGE
    }

    public MacroService(Plugin plugin, StudentService studentService, FireworkService fireworkService, LessonService lessonService) {
        this.plugin = plugin;
        this.studentService = studentService;
        this.fireworkService = fireworkService;
        this.lessonService = lessonService;
    }

    public void runMacro(Player teacher, String actionRaw, Map<UUID, TeacherData> teacherData) {
        this.runMacro(teacher, actionRaw, teacherData, null, null);
    }

    public void runMacro(Player teacher, String actionRaw, Map<UUID, TeacherData> teacherData, Integer customCount, MonsterSize customSize) {
        MacroType macroType = MacroType.fromString(actionRaw).orElse(null);
        if (macroType == null) {
            teacher.sendMessage(ChatColor.RED + "פקודה לא ידועה: " + actionRaw);
            return;
        }

        TeacherData data = teacherData.get(teacher.getUniqueId());
        LessonSession session = data != null ? data.getSession() : null;

        switch (macroType) {
            case ZOMBIE_APOCALYPSE -> this.executeSpawnCircle(teacher, session, EntityType.ZOMBIE, "זומבים", customCount, customSize);
            case COW_APOCALYPSE -> this.executeSpawnCircle(teacher, session, EntityType.COW, "פרות", customCount, customSize);
            case CHICKEN_APOCALYPSE -> this.executeSpawnCircle(teacher, session, EntityType.CHICKEN, "תרנגולות", customCount, customSize);
            case SKELETON_APOCALYPSE -> this.executeSpawnCircle(teacher, session, EntityType.SKELETON, "שלדים", customCount, customSize);
            case CREEPER_APOCALYPSE -> this.executeSpawnCircle(teacher, session, EntityType.CREEPER, "קריפרים", customCount, customSize);
            case PIG_APOCALYPSE -> this.executeSpawnCircle(teacher, session, EntityType.PIG, "חזירים", customCount, customSize);
            case PILLAGER_APOCALYPSE -> this.executeSpawnCircle(teacher, session, EntityType.PILLAGER, "פילג'רים", customCount, customSize);
            case SILVERFISH_APOCALYPSE -> this.executeSpawnCircle(teacher, session, EntityType.SILVERFISH, "סילברפיש", customCount, customSize);
            case VILLAGER_APOCALYPSE -> this.executeSpawnCircle(teacher, session, EntityType.VILLAGER, "כפריים", customCount, customSize);
            case GHAST_APOCALYPSE -> this.executeSpawnCircle(teacher, session, EntityType.GHAST, "גאסטים", customCount, customSize);
            case BLAZE_APOCALYPSE -> this.executeSpawnCircle(teacher, session, EntityType.BLAZE, "בלייזים", customCount, customSize);
            case ENDERMAN_APOCALYPSE -> this.executeSpawnCircle(teacher, session, EntityType.ENDERMAN, "אנדרמנים", customCount, customSize);
            case NIGHT -> this.executeNightMacro(teacher, session);
            case DAY -> this.executeDayMacro(teacher, session);
            case RAIN -> this.executeRainMacro(teacher, session);
            case NEXT_STUDENT -> this.lessonService.nextStudent(teacher.getUniqueId());
            case CIRCLE_OF_KNIGHTS -> { if (session != null) this.executeCircleOfKnights(teacher, session, teacherData); }
            case CONFETTI -> this.fireworkService.spawnConfetti(teacher, teacherData);
            case TELEPORT_TO_PARKOUR -> { if (session != null) this.executeTeleportToParkour(teacher, session); }
            case TRAINING_MAP -> { if (session != null) this.executeTeleportToTraining(teacher, session); }
            case CLEAR -> this.executeClearWeather(teacher);
            case TELEPORT_TO_TEACHER -> { if (session != null) this.executeTeleportToTeacher(teacher, session); }
            case TOGGLE_TEACHER_GAMEMODE -> this.executeToggleTeacherGamemode(teacher);
            case TOGGLE_STUDENTS_GAMEMODE -> this.executeToggleStudentsGamemode(teacher, session);
        }
    }

    private void executeSpawnCircle(Player teacher, LessonSession session, EntityType entityType, String entityName, Integer customCount, MonsterSize size) {
        World world = teacher.getWorld();
        Location base = teacher.getLocation();
        Random rnd = new Random();
        int count = customCount != null && customCount > 0 ? customCount : 20;
        MonsterSize effectiveSize = size != null ? size : MonsterSize.NORMAL;

        for (int i = 0; i < count; i++) {
            double dx = rnd.nextDouble() * 20.0 - 10.0;
            double dz = rnd.nextDouble() * 20.0 - 10.0;
            Location spawn = base.clone().add(dx, 0, dz);
            Entity entity = world.spawnEntity(spawn, entityType);

            if (effectiveSize == MonsterSize.SMALL && entity instanceof Ageable) {
                ((Ageable) entity).setBaby();
            } else if (effectiveSize != MonsterSize.SMALL && entity instanceof Ageable) {
                ((Ageable) entity).setAdult();
            }

            if (entity instanceof LivingEntity living) {
                double healthMultiplier = switch (effectiveSize) {
                    case SMALL -> 0.6;
                    case BIG -> 1.8;
                    case HUGE -> 2.5;
                    default -> 1.0;
                };
                double damageMultiplier = switch (effectiveSize) {
                    case SMALL -> 0.6;
                    case BIG -> 1.7;
                    case HUGE -> 1.9;
                    default -> 1.0;
                };
                double speedMultiplier = switch (effectiveSize) {
                    case SMALL -> 1.2;
                    case BIG -> 0.9;
                    case HUGE -> 0.8;
                    default -> 1.0;
                };

                AttributeInstance maxHealthAttr = living.getAttribute(Attribute.GENERIC_MAX_HEALTH);
                if (maxHealthAttr != null) {
                    double baseHealth = maxHealthAttr.getBaseValue();
                    maxHealthAttr.setBaseValue(baseHealth * healthMultiplier);
                    living.setHealth(maxHealthAttr.getBaseValue());
                }

                AttributeInstance attackAttr = living.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE);
                if (attackAttr != null) {
                    double baseDamage = attackAttr.getBaseValue();
                    attackAttr.setBaseValue(baseDamage * damageMultiplier);
                }

                AttributeInstance speedAttr = living.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
                if (speedAttr != null) {
                    double baseSpeed = speedAttr.getBaseValue();
                    speedAttr.setBaseValue(baseSpeed * speedMultiplier);
                }

                AttributeInstance scaleAttr = living.getAttribute(Attribute.GENERIC_SCALE);
                if (scaleAttr != null) {
                    double newScale = switch (effectiveSize) {
                        case BIG -> 10.0;
                        case HUGE -> 25.0;
                        default -> scaleAttr.getBaseValue();
                    };
                    scaleAttr.setBaseValue(newScale);
                }
            }
        }

        teacher.sendMessage(ChatColor.RED + "הופעלה מתקפת " + entityName + "!");

        if (session != null) {
            for (UUID sid : session.getStudents()) {
                Player student = Bukkit.getPlayer(sid);
                if (student != null && student.isOnline()) {
                    student.sendMessage(ChatColor.RED + "זהירות! מתקפת " + entityName + "!");
                }
            }
        }
    }

    private void executeNightMacro(Player teacher, LessonSession session) {
        teacher.getWorld().setTime(13000L);
        teacher.getWorld().setStorm(false);
        teacher.sendMessage(ChatColor.BLUE + "העולם הוגדר ללילה.");

        if (session != null) {
            for (UUID sid : session.getStudents()) {
                Player student = Bukkit.getPlayer(sid);
                if (student != null && student.isOnline()) {
                    student.sendMessage(ChatColor.BLUE + "המורה שינה את הזמן ללילה.");
                }
            }
        }
    }

    private void executeDayMacro(Player teacher, LessonSession session) {
        teacher.getWorld().setTime(1000L);
        teacher.getWorld().setStorm(false);
        teacher.getWorld().setThundering(false);
        teacher.sendMessage(ChatColor.YELLOW + "העולם הוגדר ליום עם שמש.");

        if (session != null) {
            for (UUID sid : session.getStudents()) {
                Player student = Bukkit.getPlayer(sid);
                if (student != null && student.isOnline()) {
                    student.sendMessage(ChatColor.YELLOW + "המורה שינה את הזמן ליום.");
                }
            }
        }
    }

    private void executeRainMacro(Player teacher, LessonSession session) {
        teacher.getWorld().setStorm(true);
        teacher.getWorld().setThundering(true);
        teacher.sendMessage(ChatColor.AQUA + "הופעל גשם ורעמים בעולם.");

        if (session != null) {
            for (UUID sid : session.getStudents()) {
                Player student = Bukkit.getPlayer(sid);
                if (student != null && student.isOnline()) {
                    student.sendMessage(ChatColor.AQUA + "המורה הפעיל גשם ורעמים.");
                }
            }
        }
    }

    private void executeCircleOfKnights(Player teacher, LessonSession session, Map<UUID, TeacherData> teacherData) {
        TeacherData data = teacherData.get(teacher.getUniqueId());
        boolean saveOrRestorePositions = data != null && data.isCircleSavePositions();
        
        if (session.isCircleActive()) {
            session.setCircleActive(false);
            teacher.sendMessage(ChatColor.GREEN + "בוטל מעגל אבירים");

            Map<Location, Material> environmentBlocks = this.studentService.getCircleEnvironmentBlocks().remove(session.getTeacherId());
            if (environmentBlocks != null) {
                for (Map.Entry<Location, Material> entry : environmentBlocks.entrySet()) {
                    entry.getKey().getBlock().setType(entry.getValue());
                }
            }

            // Determine teleport destination: saved positions or teacher location
            boolean restoreToSavedPositions = saveOrRestorePositions && session.hasPreCirclePositions();
            Location fallbackTarget = teacher.getLocation();
            
            for (UUID sid : session.getStudents()) {
                Player student = Bukkit.getPlayer(sid);
                if (student == null || !student.isOnline()) continue;

                if (!student.getUniqueId().equals(session.getTeacherId())) {
                    if (restoreToSavedPositions) {
                        Location savedLocation = session.getPreCirclePosition(sid);
                        if (savedLocation != null) {
                            student.teleport(savedLocation);
                            student.sendMessage(ChatColor.GREEN + "הוחזרת למיקום הקודם שלך");
                        } else {
                            student.teleport(fallbackTarget);
                        }
                    } else {
                        student.teleport(fallbackTarget);
                    }
                }

                student.setGlowing(false);
                Boolean grantedFlight = this.studentService.getGrantedFlightStates().remove(sid);
                if (grantedFlight != null) {
                    student.setAllowFlight(false);
                }

                Map<Location, Material> originalBlocks = this.studentService.getOriginalBarrierBlocks().remove(sid);
                if (originalBlocks != null) {
                    for (Map.Entry<Location, Material> entry : originalBlocks.entrySet()) {
                        entry.getKey().getBlock().setType(entry.getValue());
                    }
                }

                student.sendMessage(ChatColor.GOLD + "בוטל מעגל אבירים");
                // Play release sound when knights circle is deactivated
                student.playSound(student.getLocation(), org.bukkit.Sound.BLOCK_BEACON_DEACTIVATE, 1.0f, 1.0f);
            }
            
            // Clear saved positions after restoring
            session.clearPreCirclePositions();
            
            // Reset the save positions flag
            if (data != null) {
                data.setCircleSavePositions(false);
            }
        } else {
            UUID teacherId = teacher.getUniqueId();
            if (this.lessonService.isEmergencyLockActive(teacherId)) {
                this.lessonService.setEmergencyLock(teacher, false);
            }

            // Filter out co-teachers from the roster - they don't participate in knightslock
            List<UUID> roster = session.getStudents().stream()
                .filter(sid -> !session.isCoTeacher(sid))
                .collect(java.util.stream.Collectors.toList());
            if (roster.isEmpty()) {
                teacher.sendMessage(ChatColor.YELLOW + "אין תלמידים (לא מורי-עזר) להכנסה למעגל אבירים.");
                return;
            }
            
            // Save positions before teleporting if the flag is set
            if (saveOrRestorePositions) {
                for (UUID studentId : roster) {
                    Player student = Bukkit.getPlayer(studentId);
                    if (student != null && student.isOnline()) {
                        session.savePreCirclePosition(studentId, student.getLocation());
                    }
                }
                teacher.sendMessage(ChatColor.GRAY + "מיקומי התלמידים נשמרו");
            }

            Location center = teacher.getLocation();
            int count = roster.size();
            
            // Calculate dynamic radius based on player count
            // Each student needs ~3 blocks for their barrier cage (3x3x3)
            // Formula: For N students in a circle, minimum radius = (N * cageWidth) / (2 * π)
            // This ensures cages don't overlap
            double cageWidth = 3.5; // 3 block cage + 0.5 buffer between cages
            double minRadiusForCages = (count * cageWidth) / (2 * Math.PI);
            double radius = Math.max(5.0, minRadiusForCages + 1.0); // Minimum 5 blocks, with 1 block buffer

            ArrayList<Location> circlePositions = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                double angle = Math.PI * 2 * (double) i / (double) count;
                double x = center.getX() + radius * Math.cos(angle);
                double z = center.getZ() + radius * Math.sin(angle);
                x = Math.floor(x) + 0.5;
                z = Math.floor(z) + 0.5;
                Location spot = new Location(center.getWorld(), x, center.getY(), z, center.getYaw() + 180.0f, center.getPitch());
                circlePositions.add(spot);
            }

            HashMap<Location, Material> environmentBlocks = new HashMap<>();
            this.prepareCircleEnvironment(center, circlePositions, environmentBlocks);
            this.studentService.getCircleEnvironmentBlocks().put(session.getTeacherId(), environmentBlocks);

            for (int i = 0; i < count; i++) {
                UUID studentId = roster.get(i);
                Player target = Bukkit.getPlayer(studentId);
                if (target == null || !target.isOnline()) continue;

                Location spot = circlePositions.get(i);
                target.teleport(spot);

                if (!target.getUniqueId().equals(session.getTeacherId())) {
                    target.setGlowing(true);
                }
            }

            for (UUID sid : roster) {
                Player student = Bukkit.getPlayer(sid);
                if (student == null || !student.isOnline() || student.getUniqueId().equals(session.getTeacherId()) || student.getAllowFlight()) continue;
                this.studentService.getGrantedFlightStates().put(sid, true);
                student.setAllowFlight(true);
            }

            for (UUID sid : roster) {
                Player student = Bukkit.getPlayer(sid);
                if (student == null || !student.isOnline() || student.getUniqueId().equals(session.getTeacherId())) continue;

                Location studentLoc = student.getLocation();
                double dxToCenter = center.getX() - studentLoc.getX();
                double dzToCenter = center.getZ() - studentLoc.getZ();
                int towardCenterX = 0;
                int towardCenterZ = 0;
                if (Math.abs(dxToCenter) > Math.abs(dzToCenter)) {
                    towardCenterX = dxToCenter >= 0.0 ? 1 : -1;
                } else {
                    towardCenterZ = dzToCenter >= 0.0 ? 1 : -1;
                }
                int baseX = studentLoc.getBlockX();
                int baseY = studentLoc.getBlockY();
                int baseZ = studentLoc.getBlockZ();

                HashMap<Location, Material> originalBlocks = new HashMap<>(environmentBlocks);
                this.createBarriersAroundStudent(studentLoc, baseX, baseY, baseZ, towardCenterX, towardCenterZ, originalBlocks);
                this.studentService.getOriginalBarrierBlocks().put(sid, originalBlocks);
            }

            session.setCircleActive(true);
            teacher.sendMessage(ChatColor.GREEN + "הוצב מעגל אבירים");
            for (UUID sid : roster) {
                Player student = Bukkit.getPlayer(sid);
                if (student != null && student.isOnline()) {
                    student.sendMessage(ChatColor.GOLD + "הוצב מעגל אבירים");
                    // Show title and play calming focus sound for knights circle activation
                    student.sendTitle(ChatColor.GOLD + "מעגל אבירים!", "", 10, 50, 20);
                    student.playSound(student.getLocation(), org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 0.8f);
                }
            }
        }
    }

    private void createBarriersAroundStudent(Location studentLoc, int baseX, int baseY, int baseZ, int towardCenterX, int towardCenterZ, Map<Location, Material> originalBlocks) {
        Location[] barrierLocations = new Location[]{
            studentLoc.clone().add(0, -1, 0), studentLoc.clone().add(1, -1, 0), studentLoc.clone().add(-1, -1, 0),
            studentLoc.clone().add(0, -1, 1), studentLoc.clone().add(0, -1, -1),
            studentLoc.clone().add(1, -1, 1), studentLoc.clone().add(1, -1, -1),
            studentLoc.clone().add(-1, -1, 1), studentLoc.clone().add(-1, -1, -1),
            studentLoc.clone().add(1, 0, 0), studentLoc.clone().add(-1, 0, 0),
            studentLoc.clone().add(0, 0, 1), studentLoc.clone().add(0, 0, -1),
            studentLoc.clone().add(1, 0, 1), studentLoc.clone().add(1, 0, -1),
            studentLoc.clone().add(-1, 0, 1), studentLoc.clone().add(-1, 0, -1),
            studentLoc.clone().add(1, 1, 0), studentLoc.clone().add(-1, 1, 0),
            studentLoc.clone().add(0, 1, 1), studentLoc.clone().add(0, 1, -1),
            studentLoc.clone().add(1, 1, 1), studentLoc.clone().add(1, 1, -1),
            studentLoc.clone().add(-1, 1, 1), studentLoc.clone().add(-1, 1, -1),
            studentLoc.clone().add(0, 2, 0), studentLoc.clone().add(1, 2, 0),
            studentLoc.clone().add(-1, 2, 0), studentLoc.clone().add(0, 2, 1),
            studentLoc.clone().add(0, 2, -1), studentLoc.clone().add(1, 2, 1),
            studentLoc.clone().add(1, 2, -1), studentLoc.clone().add(-1, 2, 1),
            studentLoc.clone().add(-1, 2, -1)
        };

        for (Location barrierLoc : barrierLocations) {
            int relX = barrierLoc.getBlockX() - baseX;
            int relY = barrierLoc.getBlockY() - baseY;
            int relZ = barrierLoc.getBlockZ() - baseZ;

            if (relY == 1 && ((towardCenterX != 0 && relX == towardCenterX && Math.abs(relZ) <= 1) 
                || (towardCenterZ != 0 && relZ == towardCenterZ && Math.abs(relX) <= 1))) {
                continue;
            }
            Material originalMaterial = barrierLoc.getBlock().getType();
            originalBlocks.put(barrierLoc, originalMaterial);
            barrierLoc.getBlock().setType(Material.BARRIER);
        }
    }

    private void prepareCircleEnvironment(Location center, List<Location> positions, Map<Location, Material> originalBlocks) {
        this.clearStandingSpace(center, originalBlocks);
        Location centerEye = center.clone().add(0, 1.6, 0);
        for (Location pos : positions) {
            this.clearStandingSpace(pos, originalBlocks);
            Location posEye = pos.clone().add(0, 1.6, 0);
            this.clearLineOfSight(centerEye, posEye, originalBlocks);
        }
    }

    private void clearStandingSpace(Location position, Map<Location, Material> originalBlocks) {
        World world = position.getWorld();
        int x = position.getBlockX();
        int y = position.getBlockY();
        int z = position.getBlockZ();

        Location floorLoc = new Location(world, x, y - 1, z);
        if (!floorLoc.getBlock().getType().isSolid()) {
            this.recordBlockChange(originalBlocks, floorLoc, Material.BARRIER);
        }

        Location bodyLoc = new Location(world, x, y, z);
        this.recordBlockChange(originalBlocks, bodyLoc, Material.AIR);

        Location headLoc = new Location(world, x, y + 1, z);
        this.recordBlockChange(originalBlocks, headLoc, Material.AIR);
    }

    private void clearLineOfSight(Location from, Location to, Map<Location, Material> originalBlocks) {
        if (from.getWorld() == null || to.getWorld() == null || from.getWorld() != to.getWorld()) {
            return;
        }

        World world = from.getWorld();
        Vector start = from.toVector();
        Vector end = to.toVector();
        Vector direction = end.clone().subtract(start);
        double length = direction.length();
        if (length == 0.0) {
            return;
        }
        direction.normalize();

        double stepSize = 0.5;
        int steps = (int) (length / stepSize);
        for (int i = 0; i <= steps; i++) {
            Vector point = start.clone().add(direction.clone().multiply(i * stepSize));
            int bx = point.getBlockX();
            int by = point.getBlockY();
            int bz = point.getBlockZ();
            Location blockLoc = new Location(world, bx, by, bz);
            Material type = blockLoc.getBlock().getType();

            if (type.isAir() || type == Material.BARRIER) {
                continue;
            }

            this.recordBlockChange(originalBlocks, blockLoc, Material.AIR);
        }
    }

    private void recordBlockChange(Map<Location, Material> originalBlocks, Location loc, Material newType) {
        if (!originalBlocks.containsKey(loc)) {
            originalBlocks.put(loc, loc.getBlock().getType());
        }
        if (loc.getBlock().getType() != newType) {
            loc.getBlock().setType(newType);
        }
    }

    private void executeTeleportToParkour(Player teacher, LessonSession session) {
        this.teleportGroup(teacher, session, "parkour", "הועברתם לנקודת הפארקור.");
    }

    private void executeTeleportToTraining(Player teacher, LessonSession session) {
        this.teleportGroup(teacher, session, "training", "הועברתם לאזור האימונים.");
    }

    private void executeClearWeather(Player teacher) {
        teacher.getWorld().setStorm(false);
        teacher.getWorld().setThundering(false);
        teacher.sendMessage(ChatColor.YELLOW + "המזג אוויר הוגדר לבהיר.");
    }

    private void executeTeleportToTeacher(Player teacher, LessonSession session) {
        Location target = teacher.getLocation();
        int teleported = 0;
        for (UUID sid : session.getStudents()) {
            // Skip co-teachers - they don't get teleported
            if (session.isCoTeacher(sid)) {
                continue;
            }
            Player student = Bukkit.getPlayer(sid);
            if (student != null && student.isOnline()) {
                student.teleport(target);
                student.sendMessage(ChatColor.GREEN + "הועברת למורה " + teacher.getName() + ".");
                teleported++;
            }
        }
        teacher.sendMessage(ChatColor.GREEN + "הועברו " + teleported + " תלמידים אליך.");
    }

    private void executeToggleTeacherGamemode(Player teacher) {
        GameMode next = teacher.getGameMode() == GameMode.CREATIVE ? GameMode.SURVIVAL : GameMode.CREATIVE;
        teacher.setGameMode(next);
        teacher.sendMessage(ChatColor.GREEN + "מצב המשחק שלך הוחלף ל: " + next.name());
    }

    private void executeToggleStudentsGamemode(Player teacher, LessonSession session) {
        if (session == null) {
            return;
        }

        boolean hasOnlineStudents = false;
        for (UUID studentId : session.getStudents()) {
            Player s = Bukkit.getPlayer(studentId);
            if (s != null && s.isOnline()) {
                hasOnlineStudents = true;
                break;
            }
        }

        if (!hasOnlineStudents) {
            teacher.sendMessage(ChatColor.RED + "אין שחקנים בקבוצה, אינך יכול לשנות את מצב המשחק.");
            return;
        }

        CustomGameMode targetGamemode = CustomGameMode.SURVIVAL;
        for (UUID sid : session.getStudents()) {
            Player student = Bukkit.getPlayer(sid);
            if (student == null || !student.isOnline() || student.hasPermission("lesson.teacher")) {
                continue;
            }

            CustomGameMode current = this.studentService.getPlayerCustomGamemode(sid);
            if (current == CustomGameMode.SURVIVAL) {
                targetGamemode = CustomGameMode.ADVENTURE;
            } else {
                targetGamemode = CustomGameMode.SURVIVAL;
            }
            break;
        }

        for (UUID sid : session.getStudents()) {
            Player student = Bukkit.getPlayer(sid);
            if (student == null || !student.isOnline()) {
                continue;
            }

            this.studentService.setPlayerCustomGamemode(sid, targetGamemode);
            student.sendMessage(ChatColor.GREEN + "מצב המשחק שלך הוחלף ל: " + targetGamemode.getDisplayName());
        }

        teacher.sendMessage(ChatColor.GREEN + "החלפת את מצב המשחק של התלמידים ל: " + targetGamemode.getDisplayName());
    }

    private void teleportGroup(Player teacher, LessonSession session, String key, String message) {
        Location target = this.resolveLocation(key, teacher);
        for (UUID sid : session.getStudents()) {
            Player student = Bukkit.getPlayer(sid);
            if (student != null && student.isOnline()) {
                student.teleport(target);
                student.sendMessage(ChatColor.GREEN + message);
            }
        }
        teacher.teleport(target);
        teacher.sendMessage(ChatColor.GREEN + "כל הקבוצה (כולל אתה) הועברה ל" + key + ".");
    }

    private Location resolveLocation(String key, Player teacher) {
        String path = "locations." + key;
        String worldName = this.plugin.getConfig().getString(path + ".world", teacher.getWorld().getName());
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            world = teacher.getWorld();
        }
        double x = this.plugin.getConfig().getDouble(path + ".x", teacher.getLocation().getX());
        double y = this.plugin.getConfig().getDouble(path + ".y", teacher.getLocation().getY());
        double z = this.plugin.getConfig().getDouble(path + ".z", teacher.getLocation().getZ());
        float yaw = (float) this.plugin.getConfig().getDouble(path + ".yaw", teacher.getLocation().getYaw());
        float pitch = (float) this.plugin.getConfig().getDouble(path + ".pitch", teacher.getLocation().getPitch());
        return new Location(world, x, y, z, yaw, pitch);
    }
}

