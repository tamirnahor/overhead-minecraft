package com.englishroom.overhead.npcevent.service;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.npcevent.NPCEventManager;
import com.englishroom.overhead.npcevent.model.*;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.Duration;
import java.util.*;

/**
 * Core service for executing NPC Event phases and actions.
 */
public class NPCEventService {
    
    private final OverheadCursorPlugin plugin;
    private final NPCEventManager manager;
    private final PlatformService platformService;
    
    // Track scheduled tasks per session for cleanup
    private final Map<String, List<Integer>> sessionTasks = new HashMap<>();
    
    public NPCEventService(OverheadCursorPlugin plugin, NPCEventManager manager, PlatformService platformService) {
        this.plugin = plugin;
        this.manager = manager;
        this.platformService = platformService;
    }
    
    // ==================== Session Lifecycle ====================
    
    /**
     * Start a session - set up platform, teleport players, begin first phase.
     */
    public void startSession(NPCEventSession session, List<Player> players) {
        NPCEventConfig config = session.getConfig();
        World world = Bukkit.getWorld(config.getWorldName());
        
        if (world == null) {
            throw new IllegalStateException("העולם לא נמצא: " + config.getWorldName());
        }
        
        // Generate platform
        Location platformOrigin = platformService.generatePlatform(session, world);
        Location spawnLocation = platformService.getPlayerSpawnLocation(session);
        
        // Set up players
        for (Player player : players) {
            // Store original location
            session.storePlayerOriginalLocation(player.getUniqueId(), player.getLocation());
            
            // Clear inventory and armor if configured
            if (config.isClearInventory()) {
                player.getInventory().clear();
                player.getInventory().setArmorContents(null);
            }
            
            // Give Book of Courage if configured
            if (config.isGiveBookOfCourage()) {
                plugin.getBookOfCourage().giveBook(player);
            }
            
            // Set gamemode
            try {
                GameMode gameMode = GameMode.valueOf(config.getGamemode().toUpperCase());
                player.setGameMode(gameMode);
            } catch (IllegalArgumentException e) {
                player.setGameMode(GameMode.ADVENTURE);
            }
            
            // Teleport player
            player.teleport(spawnLocation);
            
            // Send join message
            player.sendMessage("§a=================================");
            player.sendMessage("§e" + config.getName());
            player.sendMessage("§7" + config.getDescription());
            player.sendMessage("§a=================================");
        }
        
        // Mark session as running
        session.setState(NPCEventSession.SessionState.RUNNING);
        
        // Start first phase
        if (!config.getPhases().isEmpty()) {
            startPhase(session, 0);
        }
    }
    
    /**
     * Abort a session - cleanup and return players.
     */
    public void abortSession(NPCEventSession session, String reason) {
        session.setState(NPCEventSession.SessionState.ABORTED);
        
        // Cancel scheduled tasks
        cancelSessionTasks(session);
        
        // Remove NPC and mobs
        if (session.getNpcEntity() != null && !session.getNpcEntity().isDead()) {
            session.getNpcEntity().remove();
        }
        session.clearSpawnedMobs();
        session.clearQuestionHolograms();
        
        // Cleanup platform
        platformService.cleanupPlatform(session);
        
        // Return players
        for (UUID playerId : session.getPlayers()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                Location original = session.getPlayerOriginalLocation(playerId);
                if (original != null) {
                    player.teleport(original);
                }
                player.sendMessage("§c" + session.getConfig().getName() + " הופסק: " + reason);
            }
        }
        
        // Remove session
        manager.removeSession(session);
    }
    
    /**
     * Complete a session successfully.
     */
    public void completeSession(NPCEventSession session) {
        session.setState(NPCEventSession.SessionState.COMPLETED);
        
        // Cancel scheduled tasks
        cancelSessionTasks(session);
        
        // Remove NPC and mobs
        if (session.getNpcEntity() != null && !session.getNpcEntity().isDead()) {
            session.getNpcEntity().remove();
        }
        session.clearSpawnedMobs();
        session.clearQuestionHolograms();
        
        // Cleanup platform
        platformService.cleanupPlatform(session);
        
        // Record completions for survivors
        NPCEventConfig config = session.getConfig();
        if (config.isTrackCompletion()) {
            for (UUID playerId : session.getSurvivors()) {
                if (!manager.hasCompleted(playerId, config.getId()) || !config.isOneTimeReward()) {
                    manager.recordCompletion(playerId, config.getId());
                }
            }
        }
        
        // Remove session
        manager.removeSession(session);
    }
    
    // ==================== Phase Management ====================
    
    /**
     * Start a specific phase.
     */
    private void startPhase(NPCEventSession session, int phaseIndex) {
        List<NPCEventPhase> phases = session.getConfig().getPhases();
        if (phaseIndex < 0 || phaseIndex >= phases.size()) {
            // No more phases - complete
            completeSession(session);
            return;
        }
        
        NPCEventPhase phase = phases.get(phaseIndex);
        session.setCurrentPhase(phaseIndex, phase);
        
        plugin.getLogger().info("Starting phase " + phase.getId() + " for session " + session.getSessionId());
        
        // Execute phase actions
        executePhaseActions(session, phase);
        
        // Handle phase-specific setup
        switch (phase.getType()) {
            case DIALOGUE:
                // Dialogue phases complete when actions finish
                schedulePhaseCompletion(session, phase, calculateDialogueDuration(phase));
                break;
            case COMBAT:
                // Combat phases run for duration or until condition met
                if (phase.getDurationTicks() > 0) {
                    schedulePhaseCompletion(session, phase, phase.getDurationTicks());
                }
                break;
            case QUESTION:
                // Set up question floor and wait for answers
                setupQuestionPhase(session, phase);
                break;
            case SPAWN_MOBS:
                // Spawn mobs, complete when all dead or time
                spawnPhaseMobs(session, phase);
                if (phase.getDurationTicks() > 0) {
                    schedulePhaseCompletion(session, phase, phase.getDurationTicks());
                }
                break;
            case VICTORY:
                // Handle victory - give rewards and complete
                scheduleTask(session, () -> completeSession(session), 100); // Small delay
                break;
            default:
                // Custom phases complete when actions finish
                if (phase.getDurationTicks() > 0) {
                    schedulePhaseCompletion(session, phase, phase.getDurationTicks());
                } else {
                    schedulePhaseCompletion(session, phase, 60); // Default 3 seconds
                }
                break;
        }
    }
    
    /**
     * Advance to next phase.
     */
    public void advancePhase(NPCEventSession session) {
        int nextIndex = session.getCurrentPhaseIndex() + 1;
        startPhase(session, nextIndex);
    }
    
    /**
     * Schedule phase completion after delay.
     */
    private void schedulePhaseCompletion(NPCEventSession session, NPCEventPhase phase, int delayTicks) {
        scheduleTask(session, () -> {
            if (session.getCurrentPhase() == phase && session.isRunning()) {
                advancePhase(session);
            }
        }, delayTicks);
    }
    
    /**
     * Calculate total duration for dialogue phase based on actions.
     */
    private int calculateDialogueDuration(NPCEventPhase phase) {
        int maxDuration = 0;
        
        for (NPCEventAction action : phase.getActions()) {
            int actionEnd = action.getDelayTicks();
            
            if (action.getType() == NPCEventAction.ActionType.TITLE) {
                actionEnd += action.getFadeIn() + action.getStay() + action.getFadeOut();
            } else if (action.getType() == NPCEventAction.ActionType.NPC_TITLE && action.getLines() != null) {
                actionEnd += action.getLines().size() * action.getDelayBetweenLines();
            }
            
            maxDuration = Math.max(maxDuration, actionEnd);
        }
        
        return maxDuration + 20; // Add 1 second buffer
    }
    
    // ==================== Action Execution ====================
    
    /**
     * Execute all actions for a phase.
     */
    private void executePhaseActions(NPCEventSession session, NPCEventPhase phase) {
        for (NPCEventAction action : phase.getActions()) {
            if (action.getDelayTicks() > 0) {
                scheduleTask(session, () -> executeAction(session, action), action.getDelayTicks());
            } else {
                executeAction(session, action);
            }
        }
    }
    
    /**
     * Execute a single action.
     */
    private void executeAction(NPCEventSession session, NPCEventAction action) {
        if (!session.isRunning()) return;
        
        switch (action.getType()) {
            case TITLE:
                showTitleToPlayers(session, action);
                break;
            case SOUND:
                playSoundToPlayers(session, action);
                break;
            case EFFECT:
                playEffectForPlayers(session, action);
                break;
            case SPAWN_NPC:
                spawnNPC(session);
                break;
            case NPC_TITLE:
                showNPCDialogue(session, action);
                break;
            case NPC_EQUIP:
                equipNPC(session, action);
                break;
            case NPC_AGGRO:
                setNPCAggressive(session);
                break;
            case NPC_REMOVE:
                removeNPC(session);
                break;
            case SPAWN_MOBS:
                spawnMobs(session, action);
                break;
            case REMOVE_MOBS:
                session.clearSpawnedMobs();
                break;
            case GIVE_ITEM:
                giveItemToPlayers(session, action);
                break;
            case TELEPORT:
                teleportPlayers(session, action);
                break;
            case SET_FLOOR:
                platformService.setFloorPattern(session, action.getFloorPattern());
                break;
            case REWARD:
                giveReward(session, action);
                break;
            case COMMAND:
                executeCommand(action.getCommand());
                break;
            case WAIT:
                // Wait does nothing, just delays subsequent actions
                break;
        }
    }
    
    // ==================== Action Implementations ====================
    
    private void showTitleToPlayers(NPCEventSession session, NPCEventAction action) {
        Component titleComp = Component.text(action.getTitle() != null ? action.getTitle() : "");
        Component subtitleComp = Component.text(action.getSubtitle() != null ? action.getSubtitle() : "");
        
        Title.Times times = Title.Times.times(
                Duration.ofMillis(action.getFadeIn() * 50L),
                Duration.ofMillis(action.getStay() * 50L),
                Duration.ofMillis(action.getFadeOut() * 50L)
        );
        
        Title title = Title.title(titleComp, subtitleComp, times);
        
        for (UUID playerId : session.getPlayers()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.showTitle(title);
            }
        }
    }
    
    private void playSoundToPlayers(NPCEventSession session, NPCEventAction action) {
        String soundKey = action.getSoundKey();
        if (soundKey == null) return;
        
        // Check if it's a key from the sounds map
        String actualSound = session.getConfig().getSound(soundKey);
        if (actualSound == null) {
            actualSound = soundKey;
        }
        
        final String finalSound = actualSound;
        
        for (UUID playerId : session.getPlayers()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.playSound(player.getLocation(), finalSound, action.getVolume(), action.getPitch());
            }
        }
    }
    
    private void playEffectForPlayers(NPCEventSession session, NPCEventAction action) {
        String effectType = action.getEffectType();
        if (effectType == null) return;
        
        Location center = platformService.getPlayerSpawnLocation(session);
        if (center == null) return;
        
        World world = center.getWorld();
        int count = action.getCount();
        
        if ("THUNDER".equalsIgnoreCase(effectType)) {
            for (int i = 0; i < count; i++) {
                double offsetX = (Math.random() - 0.5) * 10;
                double offsetZ = (Math.random() - 0.5) * 10;
                Location strikeLocation = center.clone().add(offsetX, 0, offsetZ);
                world.strikeLightningEffect(strikeLocation);
            }
        } else if ("EXPLOSION".equalsIgnoreCase(effectType)) {
            for (int i = 0; i < count; i++) {
                double offsetX = (Math.random() - 0.5) * 8;
                double offsetZ = (Math.random() - 0.5) * 8;
                Location effectLocation = center.clone().add(offsetX, 1, offsetZ);
                world.spawnParticle(Particle.EXPLOSION, effectLocation, 1);
                world.playSound(effectLocation, Sound.ENTITY_GENERIC_EXPLODE, 0.5f, 1.0f);
            }
        }
    }
    
    /**
     * Spawn the main NPC (immortal zombie with full netherite armor and totems).
     * The zombie holds a Totem of Undying which will revive it when it would die.
     */
    private void spawnNPC(NPCEventSession session) {
        Location spawnLoc = platformService.getNPCSpawnLocation(session);
        if (spawnLoc == null) return;
        
        NPCEventConfig config = session.getConfig();
        World world = spawnLoc.getWorld();
        
        // Spawn zombie using Bukkit API
        Zombie zombie = (Zombie) world.spawnEntity(spawnLoc, EntityType.ZOMBIE);
        
        // Configure zombie basic properties immediately
        zombie.setAdult();
        zombie.setShouldBurnInDay(false);
        zombie.setCanPickupItems(false);
        zombie.setPersistent(true);
        zombie.setSilent(true);
        
        // Store reference immediately so it can be tracked
        session.setNpcEntity(zombie);
        
        // Apply equipment and attributes after 1 tick delay
        // This ensures the entity is fully initialized by the server
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (zombie.isDead() || !zombie.isValid()) {
                plugin.getLogger().warning("Zombie died or became invalid before equipment could be applied");
                return;
            }
            
            // Set health (very high)
            zombie.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(config.getNpcHealth());
            zombie.setHealth(config.getNpcHealth());
            
            // Set speed
            zombie.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED).setBaseValue(config.getNpcSpeed());
            
            // Set damage
            zombie.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE).setBaseValue(config.getNpcDamage());
            
            // Equip armor with protection enchantments
            EntityEquipment equipment = zombie.getEquipment();
            String armorType = config.getNpcArmor().toUpperCase();
            
            // Create enchanted armor pieces
            ItemStack helmet = new ItemStack(Material.valueOf(armorType + "_HELMET"));
            ItemMeta helmetMeta = helmet.getItemMeta();
            helmetMeta.addEnchant(Enchantment.PROTECTION, 4, true);
            helmet.setItemMeta(helmetMeta);
            
            ItemStack chestplate = new ItemStack(Material.valueOf(armorType + "_CHESTPLATE"));
            ItemMeta chestMeta = chestplate.getItemMeta();
            chestMeta.addEnchant(Enchantment.PROTECTION, 4, true);
            chestplate.setItemMeta(chestMeta);
            
            ItemStack leggings = new ItemStack(Material.valueOf(armorType + "_LEGGINGS"));
            ItemMeta legsMeta = leggings.getItemMeta();
            legsMeta.addEnchant(Enchantment.BLAST_PROTECTION, 4, true);
            leggings.setItemMeta(legsMeta);
            
            ItemStack boots = new ItemStack(Material.valueOf(armorType + "_BOOTS"));
            ItemMeta bootsMeta = boots.getItemMeta();
            bootsMeta.addEnchant(Enchantment.PROTECTION, 4, true);
            boots.setItemMeta(bootsMeta);
            
            equipment.setHelmet(helmet);
            equipment.setChestplate(chestplate);
            equipment.setLeggings(leggings);
            equipment.setBoots(boots);
            
            // Give Totem of Undying in MAIN hand (makes zombie revive when it would die)
            int totems = config.getNpcTotems();
            if (totems > 0) {
                ItemStack totemStack = new ItemStack(Material.TOTEM_OF_UNDYING, Math.min(totems, 64));
                equipment.setItemInMainHand(totemStack);
            }
            
            // Give weapon in OFF hand if configured (since main hand has totem)
            String weapon = config.getNpcWeapon();
            if (weapon != null && !weapon.isEmpty()) {
                try {
                    equipment.setItemInOffHand(new ItemStack(Material.valueOf(weapon.toUpperCase())));
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Invalid NPC weapon material: " + weapon);
                }
            }
            
            // Set drop chances to 0
            equipment.setHelmetDropChance(0);
            equipment.setChestplateDropChance(0);
            equipment.setLeggingsDropChance(0);
            equipment.setBootsDropChance(0);
            equipment.setItemInMainHandDropChance(0);
            equipment.setItemInOffHandDropChance(0);
            
            plugin.getLogger().info("Equipped NPC zombie for session " + session.getSessionId());
        }, 1L);
        
        plugin.getLogger().info("Spawned NPC zombie for session " + session.getSessionId() + 
                " at " + spawnLoc.getBlockX() + ", " + spawnLoc.getBlockY() + ", " + spawnLoc.getBlockZ());
    }
    
    /**
     * Show NPC dialogue lines as titles.
     */
    private void showNPCDialogue(NPCEventSession session, NPCEventAction action) {
        List<String> lines = action.getLines();
        if (lines == null || lines.isEmpty()) return;
        
        int delayBetween = action.getDelayBetweenLines();
        
        for (int i = 0; i < lines.size(); i++) {
            final String line = lines.get(i);
            final int delay = i * delayBetween;
            
            scheduleTask(session, () -> {
                // Show as medium title (smaller than main title)
                Component titleComp = Component.text("§c" + line);
                Component subtitleComp = Component.empty();
                
                Title.Times times = Title.Times.times(
                        Duration.ofMillis(5 * 50L),
                        Duration.ofMillis(30 * 50L),
                        Duration.ofMillis(5 * 50L)
                );
                
                Title title = Title.title(titleComp, subtitleComp, times);
                
                for (UUID playerId : session.getPlayers()) {
                    Player player = Bukkit.getPlayer(playerId);
                    if (player != null && player.isOnline()) {
                        player.showTitle(title);
                    }
                }
            }, delay);
        }
    }
    
    /**
     * Equip the NPC with specified item.
     */
    private void equipNPC(NPCEventSession session, NPCEventAction action) {
        Entity npc = session.getNpcEntity();
        if (!(npc instanceof LivingEntity)) return;
        
        LivingEntity living = (LivingEntity) npc;
        EntityEquipment equipment = living.getEquipment();
        if (equipment == null) return;
        
        String slot = action.getSlot();
        String itemStr = action.getItem();
        
        ItemStack item = parseItemStack(itemStr, action.getEnchantments());
        
        switch (slot != null ? slot.toUpperCase() : "MAINHAND") {
            case "MAINHAND":
                equipment.setItemInMainHand(item);
                break;
            case "OFFHAND":
                equipment.setItemInOffHand(item);
                break;
            case "HEAD":
            case "HELMET":
                equipment.setHelmet(item);
                break;
            case "CHEST":
            case "CHESTPLATE":
                equipment.setChestplate(item);
                break;
            case "LEGS":
            case "LEGGINGS":
                equipment.setLeggings(item);
                break;
            case "FEET":
            case "BOOTS":
                equipment.setBoots(item);
                break;
        }
    }
    
    /**
     * Make NPC aggressive towards players.
     */
    private void setNPCAggressive(NPCEventSession session) {
        Entity npc = session.getNpcEntity();
        if (!(npc instanceof Mob)) return;
        
        Mob mob = (Mob) npc;
        
        // Find nearest player to target
        List<UUID> activePlayers = session.getActivePlayers();
        if (activePlayers.isEmpty()) return;
        
        Player nearest = null;
        double nearestDist = Double.MAX_VALUE;
        
        for (UUID playerId : activePlayers) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                double dist = player.getLocation().distance(mob.getLocation());
                if (dist < nearestDist) {
                    nearestDist = dist;
                    nearest = player;
                }
            }
        }
        
        if (nearest != null) {
            mob.setTarget(nearest);
        }
    }
    
    /**
     * Remove the NPC.
     */
    private void removeNPC(NPCEventSession session) {
        Entity npc = session.getNpcEntity();
        if (npc != null && !npc.isDead()) {
            npc.remove();
        }
        session.setNpcEntity(null);
    }
    
    /**
     * Spawn hostile mobs.
     */
    private void spawnMobs(NPCEventSession session, NPCEventAction action) {
        Location center = platformService.getPlayerSpawnLocation(session);
        if (center == null) return;
        
        String mobTypeStr = action.getMobType();
        if (mobTypeStr == null) mobTypeStr = "ZOMBIE";
        
        EntityType entityType;
        try {
            entityType = EntityType.valueOf(mobTypeStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid mob type: " + mobTypeStr);
            return;
        }
        
        int count = action.getMobCount();
        if (action.isMobCountPerPlayer()) {
            count *= session.getActivePlayers().size();
        }
        
        World world = center.getWorld();
        
        for (int i = 0; i < count; i++) {
            double offsetX = (Math.random() - 0.5) * 8;
            double offsetZ = (Math.random() - 0.5) * 8;
            Location spawnLoc = center.clone().add(offsetX, 2, offsetZ);
            
            Entity mob = world.spawnEntity(spawnLoc, entityType);
            session.addSpawnedMob(mob);
            
            // Target a random active player
            if (mob instanceof Mob) {
                List<UUID> activePlayers = session.getActivePlayers();
                if (!activePlayers.isEmpty()) {
                    UUID targetId = activePlayers.get(new Random().nextInt(activePlayers.size()));
                    Player target = Bukkit.getPlayer(targetId);
                    if (target != null) {
                        ((Mob) mob).setTarget(target);
                    }
                }
            }
        }
    }
    
    /**
     * Spawn mobs for a SPAWN_MOBS phase.
     */
    private void spawnPhaseMobs(NPCEventSession session, NPCEventPhase phase) {
        if (phase.getMobType() == null) return;
        
        NPCEventAction.Builder actionBuilder = new NPCEventAction.Builder()
                .type(NPCEventAction.ActionType.SPAWN_MOBS)
                .mobType(phase.getMobType())
                .mobCount(phase.getMobCountPerPlayer())
                .mobCountPerPlayer(true);
        
        spawnMobs(session, actionBuilder.build());
    }
    
    /**
     * Give item to all active players.
     */
    private void giveItemToPlayers(NPCEventSession session, NPCEventAction action) {
        ItemStack item = parseItemStack(action.getItemMaterial() + ":" + action.getItemAmount(), action.getItemEnchantments());
        
        for (UUID playerId : session.getActivePlayers()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.getInventory().addItem(item.clone());
            }
        }
    }
    
    /**
     * Teleport players to location or return world.
     */
    private void teleportPlayers(NPCEventSession session, NPCEventAction action) {
        String worldName = action.getTargetWorld();
        if (worldName == null) return;
        
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            plugin.getLogger().warning("Teleport target world not found: " + worldName);
            return;
        }
        
        Location target;
        if (action.getTargetX() != null && action.getTargetY() != null && action.getTargetZ() != null) {
            target = new Location(world, action.getTargetX(), action.getTargetY(), action.getTargetZ());
        } else {
            target = world.getSpawnLocation();
        }
        
        for (UUID playerId : session.getPlayers()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.teleport(target);
            }
        }
    }
    
    /**
     * Give CC reward to players.
     */
    private void giveReward(NPCEventSession session, NPCEventAction action) {
        int ccAmount = action.getCcAmount();
        if (ccAmount <= 0) return;
        
        Set<UUID> recipients = action.isOnlySurvivors() ? session.getSurvivors() : session.getPlayers();
        
        boolean anyRewardGiven = false;
        for (UUID playerId : recipients) {
            Player player = Bukkit.getPlayer(playerId);
            String name = player != null ? player.getName() : "Unknown";
            
            // Check if already completed (no double rewards)
            if (session.getConfig().isOneTimeReward() && manager.hasCompleted(playerId, session.getConfig().getId())) {
                if (player != null && player.isOnline()) {
                    player.sendMessage("§7כבר השלמת את האירוע הזה - בלי פרס נוסף.");
                }
                continue;
            }
            
            plugin.addCCToPlayer(playerId, name, ccAmount, true);
            anyRewardGiven = true;
        }
        
        // Save data to disk so CC persists after server reload
        if (anyRewardGiven) {
            plugin.saveData();
        }
        
        session.setRewardGiven(true);
    }
    
    /**
     * Execute console command.
     */
    private void executeCommand(String command) {
        if (command == null || command.isEmpty()) return;
        if (command.startsWith("/")) {
            command = command.substring(1);
        }
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
    }
    
    // ==================== Question Phase ====================
    
    /**
     * Set up a question phase.
     */
    private void setupQuestionPhase(NPCEventSession session, NPCEventPhase phase) {
        // Set floor pattern
        platformService.setFloorPattern(session, "HALF_GREEN_RED");
        
        // Show question title
        String questionTitle = phase.getQuestionTitle();
        String questionText = phase.getQuestionText();
        
        // Show title
        showQuestionTitle(session, questionTitle, questionText);
        
        // Play question sound
        String questionSound = session.getConfig().getSound("question");
        if (questionSound != null) {
            for (UUID playerId : session.getPlayers()) {
                Player player = Bukkit.getPlayer(playerId);
                if (player != null && player.isOnline()) {
                    player.playSound(player.getLocation(), questionSound, 1.0f, 1.0f);
                }
            }
        }
        
        // Show answer options after delay
        scheduleTask(session, () -> {
            showAnswerOptions(session, phase);
        }, 40);
        
        // Start countdown after showing options
        int countdownSeconds = phase.getCountdownSeconds();
        scheduleTask(session, () -> {
            startQuestionCountdown(session, phase, countdownSeconds);
        }, 60);
    }
    
    /**
     * Show question title.
     */
    private void showQuestionTitle(NPCEventSession session, String title, String subtitle) {
        Component titleComp = Component.text("§e" + (title != null ? title : ""));
        Component subtitleComp = Component.text("§f" + (subtitle != null ? subtitle : ""));
        
        Title.Times times = Title.Times.times(
                Duration.ofMillis(10 * 50L),
                Duration.ofMillis(60 * 50L),
                Duration.ofMillis(10 * 50L)
        );
        
        Title titleObj = Title.title(titleComp, subtitleComp, times);
        
        for (UUID playerId : session.getPlayers()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.showTitle(titleObj);
            }
        }
    }
    
    /**
     * Show answer options using holograms/text displays.
     */
    private void showAnswerOptions(NPCEventSession session, NPCEventPhase phase) {
        NPCEventQuestion question = phase.getQuestion();
        if (question == null) return;
        
        Location origin = session.getPlatformOrigin();
        if (origin == null) return;
        
        // Clear any existing question holograms before showing new ones
        session.clearQuestionHolograms();
        
        NPCEventConfig config = session.getConfig();
        int sizeX = config.getPlatformSizeX();
        int sizeZ = config.getPlatformSizeZ();
        
        // Green zone (left half) text display
        Location greenCenter = origin.clone().add(sizeX / 4.0, 2.5, sizeZ / 2.0);
        spawnQuestionTextDisplay(session, greenCenter, "§a" + question.getCorrectAnswer().getText());
        
        // Red zone (right half) text display  
        Location redCenter = origin.clone().add(3 * sizeX / 4.0, 2.5, sizeZ / 2.0);
        spawnQuestionTextDisplay(session, redCenter, "§c" + question.getWrongAnswer().getText());
    }
    
    /**
     * Spawn a text display entity for question answers.
     * Tracked separately so they can be cleaned up between questions.
     */
    private void spawnQuestionTextDisplay(NPCEventSession session, Location location, String text) {
        World world = location.getWorld();
        TextDisplay display = (TextDisplay) world.spawnEntity(location, EntityType.TEXT_DISPLAY);
        display.setText(text);
        display.setBillboard(Display.Billboard.CENTER);
        display.setBackgroundColor(Color.fromARGB(128, 0, 0, 0));
        session.addQuestionHologram(display); // Track for cleanup between questions
    }
    
    /**
     * Spawn a text display entity (for general use).
     */
    private void spawnTextDisplay(NPCEventSession session, Location location, String text) {
        World world = location.getWorld();
        TextDisplay display = (TextDisplay) world.spawnEntity(location, EntityType.TEXT_DISPLAY);
        display.setText(text);
        display.setBillboard(Display.Billboard.CENTER);
        display.setBackgroundColor(Color.fromARGB(128, 0, 0, 0));
        session.addSpawnedMob(display); // Track for cleanup
    }
    
    /**
     * Start countdown for question.
     */
    private void startQuestionCountdown(NPCEventSession session, NPCEventPhase phase, int seconds) {
        for (int i = seconds; i > 0; i--) {
            final int countdown = i;
            scheduleTask(session, () -> {
                // Show countdown in action bar
                for (UUID playerId : session.getPlayers()) {
                    Player player = Bukkit.getPlayer(playerId);
                    if (player != null && player.isOnline()) {
                        player.sendActionBar(Component.text("§e" + countdown + "..."));
                        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.5f, 1.0f);
                    }
                }
            }, (seconds - i) * 20);
        }
        
        // Check answers when countdown ends
        scheduleTask(session, () -> {
            checkQuestionAnswers(session, phase);
        }, seconds * 20);
    }
    
    /**
     * Check player positions for question answers.
     */
    private void checkQuestionAnswers(NPCEventSession session, NPCEventPhase phase) {
        NPCEventQuestion question = phase.getQuestion();
        if (question == null) {
            advancePhase(session);
            return;
        }
        
        boolean allCorrect = true;
        
        for (UUID playerId : session.getActivePlayers()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player == null || !player.isOnline()) continue;
            
            String standingOn = platformService.getStandingMaterial(player.getLocation());
            
            if (question.isCorrectZone(standingOn)) {
                // Correct answer!
                handleCorrectAnswer(session, player, phase, question);
            } else if (question.isWrongZone(standingOn)) {
                // Wrong answer
                allCorrect = false;
                handleWrongAnswer(session, player, phase, question);
            } else {
                // Not on any answer zone - treat as wrong
                allCorrect = false;
                player.sendMessage("§cלא עמדת על שטח תשובה!");
            }
        }
        
        if (allCorrect || !phase.isRetryOnWrong()) {
            // Show success dialogue and advance
            showSuccessDialogue(session, phase);
        }
    }
    
    /**
     * Handle correct answer.
     */
    private void handleCorrectAnswer(NPCEventSession session, Player player, NPCEventPhase phase, NPCEventQuestion question) {
        NPCEventQuestion.Answer answer = question.getCorrectAnswer();
        
        // Play success sound
        String successSound = session.getConfig().getSound("success");
        if (successSound != null) {
            player.playSound(player.getLocation(), successSound, 1.0f, 1.0f);
        }
        
        // Give reward item
        if (answer.hasReward()) {
            ItemStack reward = parseItemStack(answer.getRewardItem(), answer.getRewardEnchantments());
            player.getInventory().addItem(reward);
            
            // Give extra items
            if (answer.getExtraItems() != null) {
                for (String extraItem : answer.getExtraItems()) {
                    ItemStack extra = parseItemStack(extraItem, null);
                    player.getInventory().addItem(extra);
                }
            }
        }
        
        player.sendMessage("§a✓ תשובה נכונה!");
    }
    
    /**
     * Handle wrong answer.
     */
    private void handleWrongAnswer(NPCEventSession session, Player player, NPCEventPhase phase, NPCEventQuestion question) {
        NPCEventQuestion.Answer answer = question.getWrongAnswer();
        
        // Play failure sound
        String failSound = session.getConfig().getSound("failure");
        if (failSound != null) {
            player.playSound(player.getLocation(), failSound, 1.0f, 1.0f);
        }
        
        // Show penalty message
        if (answer.getPenaltyMessage() != null) {
            player.sendTitle("§c" + answer.getPenaltyMessage(), "", 5, 30, 5);
        }
        
        // Apply damage
        if (answer.hasPenalty()) {
            double damage = answer.getPenaltyDamage(); // Hearts * 2 for health
            player.damage(damage);
        }
        
        // Check if should retry
        if (phase.isRetryOnWrong()) {
            session.incrementQuestionAttempts();
            
            // Restart question if player is still alive
            scheduleTask(session, () -> {
                if (session.isPlayerActive(player.getUniqueId())) {
                    setupQuestionPhase(session, phase);
                }
            }, 40);
        }
    }
    
    /**
     * Show success dialogue after correct answers.
     */
    private void showSuccessDialogue(NPCEventSession session, NPCEventPhase phase) {
        // Clear question holograms immediately after question is answered
        session.clearQuestionHolograms();
        
        List<String> dialogue = phase.getSuccessDialogue();
        if (dialogue == null || dialogue.isEmpty()) {
            // Reset floor and advance
            scheduleTask(session, () -> {
                platformService.setFloorPattern(session, "RESET");
                advancePhase(session);
            }, 20);
            return;
        }
        
        // Show dialogue lines
        int totalDelay = 0;
        for (int i = 0; i < dialogue.size(); i++) {
            final String line = dialogue.get(i);
            final int delay = i * 40;
            totalDelay = delay + 40;
            
            scheduleTask(session, () -> {
                Component titleComp = Component.text("§a" + line);
                Title title = Title.title(titleComp, Component.empty());
                
                for (UUID playerId : session.getPlayers()) {
                    Player player = Bukkit.getPlayer(playerId);
                    if (player != null && player.isOnline()) {
                        player.showTitle(title);
                    }
                }
            }, delay);
        }
        
        // Reset floor and advance after dialogue
        scheduleTask(session, () -> {
            platformService.setFloorPattern(session, "RESET");
            advancePhase(session);
        }, totalDelay + 20);
    }
    
    // ==================== Tick Updates ====================
    
    /**
     * Tick update for a session.
     */
    public void tickSession(NPCEventSession session) {
        if (!session.isRunning()) return;
        
        NPCEventPhase phase = session.getCurrentPhase();
        if (phase == null) return;
        
        // Update NPC targeting
        if (session.getNpcEntity() instanceof Mob) {
            updateNPCTarget(session);
        }
        
        // Check combat phase conditions
        if (phase.getType() == NPCEventPhase.PhaseType.COMBAT) {
            checkCombatConditions(session, phase);
        }
        
        // Check mob phase conditions
        if (phase.getType() == NPCEventPhase.PhaseType.SPAWN_MOBS) {
            checkMobPhaseConditions(session, phase);
        }
    }
    
    /**
     * Update NPC target to nearest active player.
     */
    private void updateNPCTarget(NPCEventSession session) {
        Entity npcEntity = session.getNpcEntity();
        if (!(npcEntity instanceof Mob)) return;
        
        Mob mob = (Mob) npcEntity;
        
        // Only update target every 20 ticks or if no target
        if (mob.getTarget() != null && mob.getTarget() instanceof Player) {
            Player currentTarget = (Player) mob.getTarget();
            if (session.isPlayerActive(currentTarget.getUniqueId())) {
                return; // Keep current target
            }
        }
        
        // Find new target
        List<UUID> activePlayers = session.getActivePlayers();
        if (activePlayers.isEmpty()) return;
        
        Player nearest = null;
        double nearestDist = Double.MAX_VALUE;
        
        for (UUID playerId : activePlayers) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                double dist = player.getLocation().distance(mob.getLocation());
                if (dist < nearestDist) {
                    nearestDist = dist;
                    nearest = player;
                }
            }
        }
        
        if (nearest != null) {
            mob.setTarget(nearest);
        }
    }
    
    /**
     * Check combat phase end conditions.
     */
    private void checkCombatConditions(NPCEventSession session, NPCEventPhase phase) {
        NPCEventPhase.EndCondition condition = phase.getEndCondition();
        
        if (condition == NPCEventPhase.EndCondition.ALL_DEAD) {
            if (session.areAllPlayersDead()) {
                session.setState(NPCEventSession.SessionState.FAILED);
                abortSession(session, "כל השחקנים מתו");
            }
        }
        // TIME_ONLY and SURVIVE_OR_WIN handled by scheduled completion
    }
    
    /**
     * Check mob phase end conditions.
     */
    private void checkMobPhaseConditions(NPCEventSession session, NPCEventPhase phase) {
        // Check if all mobs are dead
        boolean allMobsDead = true;
        for (Entity mob : session.getSpawnedMobs()) {
            if (mob instanceof LivingEntity && !mob.isDead()) {
                if (!(mob instanceof TextDisplay)) { // Ignore text displays
                    allMobsDead = false;
                    break;
                }
            }
        }
        
        NPCEventPhase.EndCondition condition = phase.getEndCondition();
        if (condition == NPCEventPhase.EndCondition.MOBS_KILLED && allMobsDead) {
            advancePhase(session);
        } else if (condition == NPCEventPhase.EndCondition.SURVIVE_OR_WIN && allMobsDead) {
            advancePhase(session);
        }
    }
    
    // ==================== Player Death Handling ====================
    
    /**
     * Handle player death in an event.
     * Simple: you die, you're out. Teleport to t_hub, no rewards.
     */
    public void handlePlayerDeath(NPCEventSession session, Player player) {
        session.incrementPlayerDeathCount(player.getUniqueId());
        
        // Player is eliminated
        session.setPlayerState(player.getUniqueId(), NPCEventSession.PlayerState.DEAD);
        
        // Show game over title with sound
        showGameOverForPlayer(player);
        
        // Teleport to t_hub after a short delay (let player see title)
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                World hubWorld = Bukkit.getWorld("t_hub");
                if (hubWorld != null) {
                    player.teleport(hubWorld.getSpawnLocation());
                } else {
                    // Fallback to original location if t_hub doesn't exist
                    Location original = session.getPlayerOriginalLocation(player.getUniqueId());
                    if (original != null) {
                        player.teleport(original);
                    }
                }
            }
        }, 60L); // 3 second delay to see game over message
        
        // Check if all players are now dead/eliminated
        checkAllPlayersDead(session);
    }
    
    /**
     * Show game over screen to a player with title and sound.
     */
    private void showGameOverForPlayer(Player player) {
        Component titleComp = Component.text("§c§lנפלת בקרב!");
        Component subtitleComp = Component.text("§7חוזרים ל-HUB...");
        
        Title.Times times = Title.Times.times(
                Duration.ofMillis(10 * 50L),
                Duration.ofMillis(50 * 50L),
                Duration.ofMillis(20 * 50L)
        );
        
        Title gameOverTitle = Title.title(titleComp, subtitleComp, times);
        player.showTitle(gameOverTitle);
        
        // Play dramatic failure sound
        player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.7f, 0.5f);
        
        player.sendMessage("§c=================================");
        player.sendMessage("§c§lנפלת בקרב!");
        player.sendMessage("§7האירוע נגמר בשבילך - חוזרים ל-HUB.");
        player.sendMessage("§c=================================");
    }
    
    /**
     * Check if all players are dead and abort session if so.
     */
    private void checkAllPlayersDead(NPCEventSession session) {
        boolean allDead = true;
        
        for (UUID playerId : session.getPlayers()) {
            NPCEventSession.PlayerState state = session.getPlayerState(playerId);
            // Check if player is still active or spectating (not eliminated)
            if (state == NPCEventSession.PlayerState.ACTIVE || 
                state == NPCEventSession.PlayerState.SPECTATING) {
                // Also verify player is still online
                Player p = Bukkit.getPlayer(playerId);
                if (p != null && p.isOnline()) {
                    allDead = false;
                    break;
                }
            }
        }
        
        if (allDead) {
            // All players eliminated - abort the event
            session.setState(NPCEventSession.SessionState.FAILED);
            
            // Notify all players (those who might still be online)
            for (UUID playerId : session.getPlayers()) {
                Player p = Bukkit.getPlayer(playerId);
                if (p != null && p.isOnline()) {
                    p.sendMessage("§c§l[אירוע] §cכל השחקנים נפלו - האירוע הסתיים!");
                }
            }
            
            // Clean up the session
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                abortSession(session, "כל השחקנים נפלו");
            }, 40L);
        }
    }
    
    /**
     * Handle player disconnect - mark as game over for that player.
     */
    public void handlePlayerDisconnect(NPCEventSession session, Player player) {
        // Mark player as left
        session.setPlayerState(player.getUniqueId(), NPCEventSession.PlayerState.LEFT);
        
        // Notify remaining players
        for (UUID playerId : session.getPlayers()) {
            if (!playerId.equals(player.getUniqueId())) {
                Player p = Bukkit.getPlayer(playerId);
                if (p != null && p.isOnline()) {
                    p.sendMessage("§e" + player.getName() + " §cהתנתק מהשרת - האירוע נגמר בשבילו.");
                }
            }
        }
        
        // Check if all players are now dead/disconnected
        checkAllPlayersDead(session);
    }
    
    // ==================== Utility Methods ====================
    
    /**
     * Schedule a task for a session.
     */
    private void scheduleTask(NPCEventSession session, Runnable task, int delayTicks) {
        int taskId = Bukkit.getScheduler().scheduleSyncDelayedTask(plugin, task, delayTicks);
        sessionTasks.computeIfAbsent(session.getSessionId(), k -> new ArrayList<>()).add(taskId);
    }
    
    /**
     * Cancel all tasks for a session.
     */
    private void cancelSessionTasks(NPCEventSession session) {
        List<Integer> tasks = sessionTasks.remove(session.getSessionId());
        if (tasks != null) {
            for (int taskId : tasks) {
                Bukkit.getScheduler().cancelTask(taskId);
            }
        }
    }
    
    /**
     * Parse item stack from string like "DIAMOND_SWORD" or "ARROW:64".
     */
    private ItemStack parseItemStack(String itemStr, Map<String, Integer> enchantments) {
        if (itemStr == null || itemStr.isEmpty()) {
            return new ItemStack(Material.AIR);
        }
        
        String[] parts = itemStr.split(":");
        String materialStr = parts[0].toUpperCase();
        int amount = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
        
        Material material;
        try {
            material = Material.valueOf(materialStr);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid material: " + materialStr);
            return new ItemStack(Material.AIR);
        }
        
        ItemStack item = new ItemStack(material, amount);
        
        // Apply enchantments
        if (enchantments != null && !enchantments.isEmpty()) {
            ItemMeta meta = item.getItemMeta();
            for (Map.Entry<String, Integer> enchant : enchantments.entrySet()) {
                try {
                    Enchantment enchantment = Enchantment.getByKey(
                            NamespacedKey.minecraft(enchant.getKey().toLowerCase())
                    );
                    if (enchantment != null) {
                        meta.addEnchant(enchantment, enchant.getValue(), true);
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("Invalid enchantment: " + enchant.getKey());
                }
            }
            item.setItemMeta(meta);
        }
        
        return item;
    }
}

