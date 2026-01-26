package com.englishroom.overhead.lesson.service.firework;

import com.englishroom.overhead.lesson.service.TeacherData;
import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.Plugin;

public final class FireworkService {
    private final Plugin plugin;
    private final NamespacedKey safeFireworkKey;

    public FireworkService(Plugin plugin, NamespacedKey safeFireworkKey) {
        this.plugin = plugin;
        this.safeFireworkKey = safeFireworkKey;
    }

    public void spawnConfetti(Player teacher, Map<UUID, TeacherData> teacherData) {
        World world = teacher.getWorld();
        Location base = teacher.getLocation();

        for (int i = 0; i < 6; i++) {
            Firework firework = world.spawn(base, Firework.class);
            FireworkMeta meta = firework.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.AQUA, Color.YELLOW, Color.LIME)
                    .flicker(true)
                    .trail(true)
                    .build());
            meta.setPower(0);
            firework.setFireworkMeta(meta);
            firework.setMetadata(this.safeFireworkKey.getKey(), new FixedMetadataValue(this.plugin, true));
            int delay = 10 + (i * 2);
            Bukkit.getScheduler().runTaskLater(this.plugin, firework::detonate, delay);
        }

        teacher.sendMessage(ChatColor.GREEN + "קונפטי!");
        TeacherData data = teacherData.get(teacher.getUniqueId());
        LessonSession session = data != null ? data.getSession() : null;
        if (session != null) {
            for (UUID sid : session.getStudents()) {
                Player student = Bukkit.getPlayer(sid);
                if (student != null && student.isOnline()) {
                    student.sendMessage(ChatColor.LIGHT_PURPLE + "קונפטי! 🎉");
                }
            }
        }
    }

    public void spawnRainbowFirework(Player teacher) {
        this.spawnSingleFirework(teacher, fw -> {
            FireworkMeta meta = fw.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0xFF0000), Color.fromRGB(0xFFA500), Color.fromRGB(0xFFFF00), 
                               Color.fromRGB(0x00FF00), Color.fromRGB(0x0000FF), Color.fromRGB(0xAA00AA))
                    .withFade(Color.fromRGB(0xFFFFFF))
                    .with(FireworkEffect.Type.BALL)
                    .flicker(true)
                    .build());
            meta.setPower(0);
            fw.setFireworkMeta(meta);
            fw.setTicksLived(1);
        });
    }

    public void spawnStarFirework(Player teacher) {
        this.spawnSingleFirework(teacher, fw -> {
            FireworkMeta meta = fw.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0xFFFF00), Color.fromRGB(0xFFFFFF))
                    .withFade(Color.fromRGB(0x0000FF))
                    .with(FireworkEffect.Type.STAR)
                    .trail(true)
                    .build());
            meta.setPower(0);
            fw.setFireworkMeta(meta);
            fw.setTicksLived(1);
        });
    }

    public void spawnCreeperFirework(Player teacher) {
        this.spawnSingleFirework(teacher, fw -> {
            FireworkMeta meta = fw.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0x00FF00))
                    .withFade(Color.fromRGB(0xAA00AA))
                    .with(FireworkEffect.Type.CREEPER)
                    .trail(true)
                    .flicker(true)
                    .build());
            meta.setPower(0);
            fw.setFireworkMeta(meta);
            fw.setTicksLived(1);
        });
    }

    public void spawnBurstFirework(Player teacher) {
        this.spawnSingleFirework(teacher, fw -> {
            FireworkMeta meta = fw.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0xFFFFFF), Color.fromRGB(0xAA00AA))
                    .withFade(Color.fromRGB(0xFF0000))
                    .with(FireworkEffect.Type.BURST)
                    .trail(true)
                    .flicker(true)
                    .build());
            meta.setPower(0);
            fw.setFireworkMeta(meta);
            fw.setTicksLived(1);
        });
    }

    public void spawnLargeFirework(Player teacher) {
        this.spawnSingleFirework(teacher, fw -> {
            FireworkMeta meta = fw.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0x0000FF), Color.fromRGB(0xAA00AA), Color.fromRGB(0xFFFFFF))
                    .withFade(Color.fromRGB(0x0000FF))
                    .with(FireworkEffect.Type.BALL_LARGE)
                    .trail(true)
                    .build());
            meta.setPower(0);
            fw.setFireworkMeta(meta);
            fw.setTicksLived(1);
        });
    }

    public void spawnDoubleFirework(Player teacher) {
        this.spawnSingleFirework(teacher, fw -> {
            FireworkMeta meta = fw.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0xFF0000), Color.fromRGB(0x00FF00), Color.fromRGB(0x0000FF))
                    .with(FireworkEffect.Type.BALL)
                    .flicker(true)
                    .build());
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0xFFFF00))
                    .withFade(Color.fromRGB(0xFFFFFF))
                    .with(FireworkEffect.Type.STAR)
                    .trail(true)
                    .build());
            meta.setPower(0);
            fw.setFireworkMeta(meta);
            fw.setTicksLived(1);
        });
    }

    public void spawnComplexFirework(Player teacher) {
        this.spawnSingleFirework(teacher, fw -> {
            FireworkMeta meta = fw.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0x00FF00), Color.fromRGB(0xFFFFFF))
                    .with(FireworkEffect.Type.CREEPER)
                    .trail(true)
                    .build());
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0xFFA500))
                    .withFade(Color.fromRGB(0xFF0000))
                    .with(FireworkEffect.Type.BURST)
                    .trail(true)
                    .build());
            meta.setPower(0);
            fw.setFireworkMeta(meta);
            fw.setTicksLived(1);
        });
    }

    public void spawnUltraFirework(Player teacher) {
        this.spawnSingleFirework(teacher, fw -> {
            FireworkMeta meta = fw.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0xFFFFFF))
                    .with(FireworkEffect.Type.BURST)
                    .trail(true)
                    .build());
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0xFFFF00), Color.fromRGB(0xFFA500))
                    .withFade(Color.fromRGB(0xFF0000))
                    .with(FireworkEffect.Type.BALL_LARGE)
                    .trail(true)
                    .flicker(true)
                    .build());
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0x00FF00), Color.fromRGB(0x0000FF))
                    .withFade(Color.fromRGB(0xFFFFFF))
                    .with(FireworkEffect.Type.STAR)
                    .trail(true)
                    .build());
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.fromRGB(0xFF0000), Color.fromRGB(0xFFA500), Color.fromRGB(0xFFFF00),
                               Color.fromRGB(0x00FF00), Color.fromRGB(0x0000FF), Color.fromRGB(0xAA00AA))
                    .with(FireworkEffect.Type.BALL)
                    .flicker(true)
                    .build());
            meta.setPower(0);
            fw.setFireworkMeta(meta);
            fw.setTicksLived(1);
        });
    }

    /**
     * Spawns an amazing firework show with ~30 fireworks over 5 seconds
     * around the teacher in a 10-block radius, heights up to 7 blocks.
     */
    public void spawnFireworkShow(Player teacher) {
        spawnFireworkShowAtLocation(teacher.getWorld(), teacher.getLocation(), 5, 30);
        teacher.sendMessage(ChatColor.LIGHT_PURPLE + "✨ מופע זיקוקים (5 שניות)! ✨");
    }

    /**
     * Spawns an extended firework show with ~60 fireworks over 10 seconds
     * around the teacher in a 10-block radius, heights up to 7 blocks.
     */
    public void spawnFireworkShowLong(Player teacher) {
        spawnFireworkShowAtLocation(teacher.getWorld(), teacher.getLocation(), 10, 60);
        teacher.sendMessage(ChatColor.LIGHT_PURPLE + "✨ מופע זיקוקים מורחב (10 שניות)! ✨");
    }

    /**
     * Spawns a celebration firework show around a specific player (e.g., winner celebration).
     * 5 seconds, 30 fireworks, closer radius (6 blocks) for more intimate celebration.
     */
    public void spawnWinnerFireworkShow(Player winner) {
        spawnFireworkShowAtLocation(winner.getWorld(), winner.getLocation(), 5, 30, 6.0, 5.0);
        winner.sendMessage(ChatColor.GOLD + "🏆 " + ChatColor.AQUA + "מזל טוב! זיקוקים לכבודך!" + ChatColor.GOLD + " 🏆");
    }

    /**
     * Internal method to spawn a configurable firework show at a location.
     * @param world The world to spawn in
     * @param base The center location
     * @param durationSeconds Duration in seconds
     * @param totalFireworks Number of fireworks to spawn
     */
    private void spawnFireworkShowAtLocation(World world, Location base, int durationSeconds, int totalFireworks) {
        spawnFireworkShowAtLocation(world, base, durationSeconds, totalFireworks, 10.0, 7.0);
    }

    /**
     * Internal method to spawn a configurable firework show at a location.
     * @param world The world to spawn in
     * @param base The center location
     * @param durationSeconds Duration in seconds
     * @param totalFireworks Number of fireworks to spawn
     * @param maxRadius Maximum radius around the location
     * @param maxHeight Maximum height above the location
     */
    private void spawnFireworkShowAtLocation(World world, Location base, int durationSeconds, int totalFireworks, double maxRadius, double maxHeight) {
        java.util.Random random = new java.util.Random();
        
        // Firework effect types to cycle through
        FireworkEffect.Type[] types = {
            FireworkEffect.Type.BALL,
            FireworkEffect.Type.BALL_LARGE,
            FireworkEffect.Type.STAR,
            FireworkEffect.Type.BURST,
            FireworkEffect.Type.CREEPER
        };
        
        // Beautiful color palettes for the show
        Color[][] colorPalettes = {
            // Rainbow
            {Color.fromRGB(0xFF0000), Color.fromRGB(0xFFA500), Color.fromRGB(0xFFFF00), 
             Color.fromRGB(0x00FF00), Color.fromRGB(0x0000FF), Color.fromRGB(0xAA00AA)},
            // Gold & White
            {Color.fromRGB(0xFFD700), Color.fromRGB(0xFFFFFF), Color.fromRGB(0xFFA500)},
            // Blue & Purple
            {Color.fromRGB(0x0000FF), Color.fromRGB(0x8B00FF), Color.fromRGB(0x00FFFF)},
            // Green & Lime
            {Color.fromRGB(0x00FF00), Color.fromRGB(0x32CD32), Color.fromRGB(0xADFF2F)},
            // Red & Pink
            {Color.fromRGB(0xFF0000), Color.fromRGB(0xFF69B4), Color.fromRGB(0xFF1493)},
            // Silver & White
            {Color.fromRGB(0xC0C0C0), Color.fromRGB(0xFFFFFF), Color.fromRGB(0xE5E5E5)},
            // Sunset
            {Color.fromRGB(0xFF4500), Color.fromRGB(0xFF6347), Color.fromRGB(0xFFD700)},
            // Ocean
            {Color.fromRGB(0x00CED1), Color.fromRGB(0x20B2AA), Color.fromRGB(0x48D1CC)}
        };
        
        Color[] fadeColors = {
            Color.fromRGB(0xFFFFFF),
            Color.fromRGB(0xFFD700),
            Color.fromRGB(0x0000FF),
            Color.fromRGB(0xFF0000)
        };
        
        int totalDuration = durationSeconds * 20; // Convert seconds to ticks
        
        for (int i = 0; i < totalFireworks; i++) {
            final int index = i;
            // Spread the fireworks over the duration with some randomness
            long delay = (long)((index * totalDuration / totalFireworks) + random.nextInt(10));
            
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                // Random position within radius
                double angle = random.nextDouble() * 2 * Math.PI;
                double radius = random.nextDouble() * maxRadius;
                double offsetX = Math.cos(angle) * radius;
                double offsetZ = Math.sin(angle) * radius;
                // Height between 2 and maxHeight blocks above center
                double offsetY = 2.0 + random.nextDouble() * (maxHeight - 2.0);
                
                Location spawnLoc = base.clone().add(offsetX, offsetY, offsetZ);
                
                Firework firework = world.spawn(spawnLoc, Firework.class);
                FireworkMeta meta = firework.getFireworkMeta();
                
                // Select random type and colors
                FireworkEffect.Type type = types[random.nextInt(types.length)];
                Color[] colors = colorPalettes[random.nextInt(colorPalettes.length)];
                Color fadeColor = fadeColors[random.nextInt(fadeColors.length)];
                
                // Build the effect with random features
                FireworkEffect.Builder effectBuilder = FireworkEffect.builder()
                        .with(type)
                        .withColor(colors)
                        .withFade(fadeColor);
                
                // Random trail and flicker
                if (random.nextBoolean()) {
                    effectBuilder.trail(true);
                }
                if (random.nextBoolean()) {
                    effectBuilder.flicker(true);
                }
                
                meta.addEffect(effectBuilder.build());
                
                // Some fireworks get extra effects for more spectacle
                if (random.nextInt(3) == 0) {
                    Color[] secondColors = colorPalettes[random.nextInt(colorPalettes.length)];
                    FireworkEffect.Type secondType = types[random.nextInt(types.length)];
                    meta.addEffect(FireworkEffect.builder()
                            .with(secondType)
                            .withColor(secondColors)
                            .trail(true)
                            .build());
                }
                
                meta.setPower(0);
                firework.setFireworkMeta(meta);
                firework.setMetadata(this.safeFireworkKey.getKey(), new FixedMetadataValue(this.plugin, true));
                
                // Detonate with slight random delay for natural feel
                Bukkit.getScheduler().runTaskLater(this.plugin, firework::detonate, 1L + random.nextInt(5));
            }, delay);
        }
    }

    private void spawnSingleFirework(Player teacher, Consumer<Firework> effectConfigurer) {
        World world = teacher.getWorld();
        Location base = teacher.getLocation().add(0, 4, 0);
        Firework firework = world.spawn(base, Firework.class);
        effectConfigurer.accept(firework);
        firework.setMetadata(this.safeFireworkKey.getKey(), new FixedMetadataValue(this.plugin, true));
        Bukkit.getScheduler().runTaskLater(this.plugin, firework::detonate, 1L);
        teacher.sendMessage(ChatColor.LIGHT_PURPLE + "זיקוק! 🎆");
    }
}

