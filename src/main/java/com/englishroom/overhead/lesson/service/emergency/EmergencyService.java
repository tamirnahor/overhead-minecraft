package com.englishroom.overhead.lesson.service.emergency;

import com.englishroom.overhead.lesson.service.student.StudentService;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

public class EmergencyService {
    private final StudentService studentService;
    private final Map<UUID, Boolean> emergencyLockActive = new ConcurrentHashMap<>();
    private final Map<UUID, Location> emergencyLockCenter = new ConcurrentHashMap<>();

    public EmergencyService(StudentService studentService) {
        this.studentService = studentService;
    }

    public boolean isEmergencyLockActive(UUID teacherId) {
        return this.emergencyLockActive.getOrDefault(teacherId, false);
    }

    public Location toggleEmergencyLock(Player teacher) {
        UUID teacherId = teacher.getUniqueId();
        boolean currentlyActive = this.emergencyLockActive.getOrDefault(teacherId, false);

        if (currentlyActive) {
            this.removeEmergencyLock(teacher);
            this.emergencyLockActive.put(teacherId, false);
            teacher.sendMessage(ChatColor.GREEN + "כליאת חירום בוטלה");
            return null;
        }

        Location safeLocation = this.createEmergencyLock(teacher);
        if (safeLocation != null) {
            this.emergencyLockActive.put(teacherId, true);
            teacher.sendMessage(ChatColor.RED + "כליאת חירום הופעלה!");
        }

        return safeLocation;
    }

    public void resetEmergencyLock(UUID teacherId) {
        this.emergencyLockActive.remove(teacherId);
        this.emergencyLockCenter.remove(teacherId);

        Map<Location, Material> originalBlocks = this.studentService.getOriginalBarrierBlocks().remove(teacherId);
        if (originalBlocks != null) {
            for (Map.Entry<Location, Material> entry : originalBlocks.entrySet()) {
                entry.getKey().getBlock().setType(entry.getValue());
            }
        }
    }

    private Location createEmergencyLock(Player teacher) {
        Location teacherLocation = teacher.getLocation();
        Location safeLocation = this.findSafePlatformLocation(teacherLocation);
        if (safeLocation == null) {
            teacher.sendMessage(ChatColor.RED + "לא נמצא מיקום בטוח לכליאה!");
            return null;
        }

        HashMap<Location, Material> originalBlocks = new HashMap<>();
        int radius = 5;
        int height = 5;

        // Store and place floor
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                Location blockLocation = safeLocation.clone().add(x, -1, z);
                originalBlocks.put(blockLocation, blockLocation.getBlock().getType());
            }
        }

        // Store and place walls
        for (int y = 0; y < height; y++) {
            for (int x = -radius; x <= radius; x++) {
                Location northWall = safeLocation.clone().add(x, y, -radius);
                originalBlocks.put(northWall, northWall.getBlock().getType());
                Location southWall = safeLocation.clone().add(x, y, radius);
                originalBlocks.put(southWall, southWall.getBlock().getType());
            }
            for (int z = -radius + 1; z < radius; z++) {
                Location eastWall = safeLocation.clone().add(radius, y, z);
                originalBlocks.put(eastWall, eastWall.getBlock().getType());
                Location westWall = safeLocation.clone().add(-radius, y, z);
                originalBlocks.put(westWall, westWall.getBlock().getType());
            }
        }

        // Store and place ceiling
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                Location ceilingLocation = safeLocation.clone().add(x, height - 1, z);
                originalBlocks.put(ceilingLocation, ceilingLocation.getBlock().getType());
            }
        }

        // Store inside area
        for (int x = -radius + 1; x < radius; x++) {
            for (int y = 0; y < height - 1; y++) {
                for (int z = -radius + 1; z < radius; z++) {
                    Location insideLocation = safeLocation.clone().add(x, y, z);
                    originalBlocks.put(insideLocation, insideLocation.getBlock().getType());
                }
            }
        }

        // Place barriers for floor
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                Location blockLocation = safeLocation.clone().add(x, -1, z);
                blockLocation.getBlock().setType(Material.BARRIER);
            }
        }

        // Place barrier walls
        for (int y = 0; y < height; y++) {
            for (int x = -radius; x <= radius; x++) {
                safeLocation.clone().add(x, y, -radius).getBlock().setType(Material.BARRIER);
                safeLocation.clone().add(x, y, radius).getBlock().setType(Material.BARRIER);
            }
            for (int z = -radius + 1; z < radius; z++) {
                safeLocation.clone().add(radius, y, z).getBlock().setType(Material.BARRIER);
                safeLocation.clone().add(-radius, y, z).getBlock().setType(Material.BARRIER);
            }
        }

        // Place barrier ceiling
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                safeLocation.clone().add(x, height - 1, z).getBlock().setType(Material.BARRIER);
            }
        }

        // Clear inside
        for (int x = -radius + 1; x < radius; x++) {
            for (int y = 0; y < height - 1; y++) {
                for (int z = -radius + 1; z < radius; z++) {
                    safeLocation.clone().add(x, y, z).getBlock().setType(Material.AIR);
                }
            }
        }

        this.studentService.getOriginalBarrierBlocks().put(teacher.getUniqueId(), originalBlocks);
        this.emergencyLockCenter.put(teacher.getUniqueId(), safeLocation);

        teacher.teleport(safeLocation);
        return safeLocation;
    }

    private void removeEmergencyLock(Player teacher) {
        UUID teacherId = teacher.getUniqueId();

        Map<Location, Material> originalBlocks = this.studentService.getOriginalBarrierBlocks().remove(teacherId);
        if (originalBlocks != null) {
            for (Map.Entry<Location, Material> entry : originalBlocks.entrySet()) {
                entry.getKey().getBlock().setType(entry.getValue());
            }
        }

        this.emergencyLockCenter.remove(teacherId);
    }

    private Location findSafePlatformLocation(Location center) {
        if (this.isPlatformLocationSafe(center)) {
            return center;
        }

        int searchRadius = 20;
        int maxHeight = 50;

        for (int radius = 1; radius <= searchRadius; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.abs(x) != radius && Math.abs(z) != radius) continue;
                    Location testLocation = center.clone().add(x, 0, z);
                    if (this.isPlatformLocationSafe(testLocation)) {
                        return testLocation;
                    }
                }
            }
        }

        for (int y = 1; y <= maxHeight; y++) {
            Location elevatedCenter = center.clone().add(0, y, 0);
            if (this.isPlatformLocationSafe(elevatedCenter)) {
                return elevatedCenter;
            }

            for (int radius = 1; radius <= searchRadius; radius++) {
                for (int x = -radius; x <= radius; x++) {
                    for (int z = -radius; z <= radius; z++) {
                        if (Math.abs(x) != radius && Math.abs(z) != radius) continue;
                        Location testLocation = elevatedCenter.clone().add(x, 0, z);
                        if (this.isPlatformLocationSafe(testLocation)) {
                            return testLocation;
                        }
                    }
                }
            }
        }

        return null;
    }

    private boolean isPlatformLocationSafe(Location center) {
        int radius = 5;
        int height = 4;

        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                Location checkLocation = center.clone().add(x, -1, z);
                Material material = checkLocation.getBlock().getType();
                if (this.isBlockDangerous(material)) {
                    return false;
                }
            }
        }

        for (int y = 0; y < height; y++) {
            for (int x = -radius; x <= radius; x++) {
                if (this.isBlockDangerous(center.clone().add(x, y, -radius).getBlock().getType())) return false;
                if (this.isBlockDangerous(center.clone().add(x, y, radius).getBlock().getType())) return false;
            }
            for (int z = -radius + 1; z < radius; z++) {
                if (this.isBlockDangerous(center.clone().add(radius, y, z).getBlock().getType())) return false;
                if (this.isBlockDangerous(center.clone().add(-radius, y, z).getBlock().getType())) return false;
            }
        }

        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (this.isBlockDangerous(center.clone().add(x, height - 1, z).getBlock().getType())) {
                    return false;
                }
            }
        }

        return this.isLocationSafe(center);
    }

    private boolean isBlockDangerous(Material material) {
        return material == Material.LAVA || material == Material.WATER || material == Material.FIRE 
            || material == Material.CACTUS || material == Material.MAGMA_BLOCK 
            || material == Material.CAMPFIRE || material == Material.SOUL_CAMPFIRE;
    }

    private boolean isLocationSafe(Location location) {
        Block block = location.getBlock();
        Block above = location.clone().add(0, 1, 0).getBlock();
        Block below = location.clone().add(0, -1, 0).getBlock();

        return block.getType().isAir() && above.getType().isAir() && below.getType().isSolid();
    }
}

