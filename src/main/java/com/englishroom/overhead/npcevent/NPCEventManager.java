package com.englishroom.overhead.npcevent;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.npcevent.model.*;
import com.englishroom.overhead.npcevent.service.NPCEventService;
import com.englishroom.overhead.npcevent.service.PlatformService;
import com.englishroom.overhead.npcevent.repository.NPCEventCompletionRepository;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Main manager for the NPC Event system.
 * Loads event configurations from YML files and manages active sessions.
 */
public class NPCEventManager {
    
    private final OverheadCursorPlugin plugin;
    private final NPCEventService eventService;
    private final PlatformService platformService;
    private final NPCEventCompletionRepository completionRepository;
    
    // Loaded event configurations
    private final Map<String, NPCEventConfig> eventConfigs = new HashMap<>();
    
    // Active sessions (sessionId -> session)
    private final Map<String, NPCEventSession> activeSessions = new ConcurrentHashMap<>();
    
    // Player to session mapping for quick lookup
    private final Map<UUID, String> playerSessionMap = new ConcurrentHashMap<>();
    
    // Tick task for session updates
    private BukkitTask tickTask;
    
    private File eventsFolder;
    
    public NPCEventManager(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
        this.platformService = new PlatformService(plugin);
        this.eventService = new NPCEventService(plugin, this, platformService);
        this.completionRepository = new NPCEventCompletionRepository(plugin);
    }
    
    /**
     * Initialize the NPC Event system.
     */
    public void initialize() {
        // Create events folder
        eventsFolder = new File(plugin.getDataFolder(), "npc_events");
        if (!eventsFolder.exists()) {
            eventsFolder.mkdirs();
        }
        
        // Always create example files if they don't exist
        createExampleEventFile();
        createDepressoSelfTalk1File();
        
        // Load event configurations
        loadEventConfigs();
        
        // Load completion data
        completionRepository.load();
        
        // Start tick task
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        
        plugin.getLogger().info("NPC Event Manager initialized with " + eventConfigs.size() + " event configurations.");
    }
    
    /**
     * Shutdown the NPC Event system.
     */
    public void shutdown() {
        // Cancel tick task
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        
        // End all active sessions
        for (NPCEventSession session : new ArrayList<>(activeSessions.values())) {
            eventService.abortSession(session, "שרת נכבה");
        }
        activeSessions.clear();
        playerSessionMap.clear();
        
        // Save completion data
        completionRepository.save();
    }
    
    /**
     * Reload event configurations.
     */
    public void reload() {
        loadEventConfigs();
        completionRepository.load();
        plugin.getLogger().info("NPC Event configurations reloaded. " + eventConfigs.size() + " events loaded.");
    }
    
    /**
     * Tick update for active sessions.
     */
    private void tick() {
        for (NPCEventSession session : new ArrayList<>(activeSessions.values())) {
            if (session.isRunning()) {
                eventService.tickSession(session);
            }
        }
    }
    
    // ==================== Event Starting ====================
    
    /**
     * Start an NPC event for a group of players.
     * @param initiator The OP who started the event
     * @param eventId The event configuration ID
     * @param players The players to participate
     * @return Error message if failed, null if successful
     */
    public String startEvent(Player initiator, String eventId, List<Player> players) {
        // Validate event exists
        NPCEventConfig config = eventConfigs.get(eventId);
        if (config == null) {
            return "§cאירוע לא נמצא: §e" + eventId + "\n§7אירועים זמינים: " + String.join(", ", eventConfigs.keySet());
        }
        
        // Validate world exists
        World world = Bukkit.getWorld(config.getWorldName());
        if (world == null) {
            return "§cהעולם לא נמצא: §e" + config.getWorldName() + "\n§7בדוק שגיאות כתיב בקובץ ההגדרות.";
        }
        
        // Validate players
        if (players.isEmpty()) {
            return "§cיש לציין לפחות שחקן אחד.";
        }
        
        // Check if any player is already in an event
        for (Player player : players) {
            String existingSession = playerSessionMap.get(player.getUniqueId());
            if (existingSession != null) {
                return "§cהשחקן §e" + player.getName() + " §cכבר נמצא באירוע אחר.";
            }
        }
        
        // Check completion for one-time rewards
        if (config.isOneTimeReward() && !config.isAllowReplay()) {
            for (Player player : players) {
                if (completionRepository.hasCompleted(player.getUniqueId(), eventId)) {
                    return "§cהשחקן §e" + player.getName() + " §cכבר השלים את האירוע הזה.";
                }
            }
        }
        
        // Generate unique session ID
        String sessionId = generateSessionId(eventId);
        
        // Collect player UUIDs
        Set<UUID> playerIds = players.stream()
                .map(Player::getUniqueId)
                .collect(Collectors.toSet());
        
        // Create session
        NPCEventSession session = new NPCEventSession(sessionId, config, initiator.getUniqueId(), playerIds);
        
        // Register session
        activeSessions.put(sessionId, session);
        for (UUID playerId : playerIds) {
            playerSessionMap.put(playerId, sessionId);
        }
        
        // Start the event
        try {
            eventService.startSession(session, players);
            initiator.sendMessage("§aאירוע §e" + config.getName() + " §aהתחיל עם §e" + players.size() + " §aשחקנים.");
            return null; // Success
        } catch (Exception e) {
            // Cleanup on failure
            activeSessions.remove(sessionId);
            for (UUID playerId : playerIds) {
                playerSessionMap.remove(playerId);
            }
            plugin.getLogger().severe("Failed to start NPC event: " + e.getMessage());
            e.printStackTrace();
            return "§cשגיאה בהפעלת האירוע: " + e.getMessage();
        }
    }
    
    /**
     * Stop an event session.
     */
    public String stopEvent(Player initiator, String sessionId) {
        NPCEventSession session = activeSessions.get(sessionId);
        if (session == null) {
            // Try to find session by player
            String foundSessionId = playerSessionMap.get(initiator.getUniqueId());
            if (foundSessionId != null) {
                session = activeSessions.get(foundSessionId);
            }
        }
        
        if (session == null) {
            return "§cלא נמצא אירוע פעיל.";
        }
        
        eventService.abortSession(session, "הופסק על ידי " + initiator.getName());
        return null;
    }
    
    /**
     * Stop all events for a specific event ID.
     */
    public int stopAllEvents(String eventId) {
        int stopped = 0;
        for (NPCEventSession session : new ArrayList<>(activeSessions.values())) {
            if (session.getConfig().getId().equals(eventId)) {
                eventService.abortSession(session, "הופסק על ידי מנהל");
                stopped++;
            }
        }
        return stopped;
    }
    
    // ==================== Session Management ====================
    
    /**
     * Get a session by ID.
     */
    public Optional<NPCEventSession> getSession(String sessionId) {
        return Optional.ofNullable(activeSessions.get(sessionId));
    }
    
    /**
     * Get the session a player is in.
     */
    public Optional<NPCEventSession> getPlayerSession(UUID playerId) {
        String sessionId = playerSessionMap.get(playerId);
        if (sessionId == null) return Optional.empty();
        return Optional.ofNullable(activeSessions.get(sessionId));
    }
    
    /**
     * Check if a player is in an event.
     */
    public boolean isPlayerInEvent(UUID playerId) {
        return playerSessionMap.containsKey(playerId);
    }
    
    /**
     * Remove a session (called when session ends).
     */
    public void removeSession(NPCEventSession session) {
        activeSessions.remove(session.getSessionId());
        for (UUID playerId : session.getPlayers()) {
            playerSessionMap.remove(playerId);
        }
    }
    
    /**
     * Get all active sessions.
     */
    public Collection<NPCEventSession> getActiveSessions() {
        return Collections.unmodifiableCollection(activeSessions.values());
    }
    
    /**
     * Get count of active sessions for an event.
     */
    public int getActiveSessionCount(String eventId) {
        int count = 0;
        for (NPCEventSession session : activeSessions.values()) {
            if (session.getConfig().getId().equals(eventId)) {
                count++;
            }
        }
        return count;
    }
    
    // ==================== Configuration ====================
    
    /**
     * Get an event configuration by ID.
     */
    public Optional<NPCEventConfig> getEventConfig(String eventId) {
        return Optional.ofNullable(eventConfigs.get(eventId));
    }
    
    /**
     * Get all event configuration IDs.
     */
    public Set<String> getEventIds() {
        return Collections.unmodifiableSet(eventConfigs.keySet());
    }
    
    /**
     * Get all event configurations.
     */
    public Collection<NPCEventConfig> getAllEventConfigs() {
        return Collections.unmodifiableCollection(eventConfigs.values());
    }
    
    // ==================== Completion ====================
    
    /**
     * Record that a player completed an event.
     */
    public void recordCompletion(UUID playerId, String eventId) {
        completionRepository.recordCompletion(playerId, eventId);
    }
    
    /**
     * Check if a player has completed an event.
     */
    public boolean hasCompleted(UUID playerId, String eventId) {
        return completionRepository.hasCompleted(playerId, eventId);
    }
    
    // ==================== Service Access ====================
    
    public NPCEventService getEventService() {
        return eventService;
    }
    
    public PlatformService getPlatformService() {
        return platformService;
    }
    
    public NPCEventCompletionRepository getCompletionRepository() {
        return completionRepository;
    }
    
    // ==================== Private Helpers ====================
    
    private String generateSessionId(String eventId) {
        return eventId + "_" + System.currentTimeMillis() + "_" + new Random().nextInt(1000);
    }
    
    /**
     * Load all event configurations from YML files.
     */
    private void loadEventConfigs() {
        eventConfigs.clear();
        
        File[] files = eventsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) return;
        
        for (File file : files) {
            try {
                NPCEventConfig config = loadEventConfig(file);
                if (config != null) {
                    eventConfigs.put(config.getId(), config);
                    plugin.getLogger().info("Loaded NPC event: " + config.getId());
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to load NPC event from " + file.getName() + ": " + e.getMessage());
            }
        }
    }
    
    /**
     * Load a single event configuration from a YML file.
     */
    private NPCEventConfig loadEventConfig(File file) {
        FileConfiguration yml = YamlConfiguration.loadConfiguration(file);
        
        String id = yml.getString("id");
        if (id == null || id.isEmpty()) {
            plugin.getLogger().warning("Event file " + file.getName() + " missing 'id' field");
            return null;
        }
        
        String name = yml.getString("name", id);
        String description = yml.getString("description", "");
        
        // World settings
        String worldName = yml.getString("world.name", "world");
        
        // Platform settings
        int platformSizeX = yml.getInt("platform.size_x", 16);
        int platformSizeZ = yml.getInt("platform.size_z", 16);
        String floorMaterial = yml.getString("platform.floor_material", "STONE");
        String wallMaterial = yml.getString("platform.wall_material", "BARRIER");
        int wallHeight = yml.getInt("platform.wall_height", 3);
        
        // Player settings
        boolean clearInventory = yml.getBoolean("player_setup.clear_inventory", true);
        boolean giveBookOfCourage = yml.getBoolean("player_setup.give_book_of_courage", true);
        String gamemode = yml.getString("player_setup.gamemode", "ADVENTURE");
        boolean allowPvp = yml.getBoolean("player_setup.allow_pvp", false);
        boolean allowBuild = yml.getBoolean("player_setup.allow_build", false);
        boolean allowBreak = yml.getBoolean("player_setup.allow_break", false);
        
        // NPC settings
        int npcHealth = yml.getInt("npc.health", 9999);
        double npcSpeed = yml.getDouble("npc.speed", 0.35);
        double npcDamage = yml.getDouble("npc.damage", 6);
        int npcTotems = yml.getInt("npc.totems", 128);
        String npcWeapon = yml.getString("npc.weapon", "WOODEN_SWORD");
        String npcArmor = yml.getString("npc.armor", "NETHERITE");
        
        // Sounds
        Map<String, String> sounds = new HashMap<>();
        ConfigurationSection soundsSection = yml.getConfigurationSection("sounds");
        if (soundsSection != null) {
            for (String key : soundsSection.getKeys(false)) {
                sounds.put(key, soundsSection.getString(key));
            }
        }
        
        // Phases
        List<NPCEventPhase> phases = loadPhases(yml.getConfigurationSection("phases"));
        
        // Completion settings
        boolean trackCompletion = yml.getBoolean("completion.track", true);
        boolean oneTimeReward = yml.getBoolean("completion.one_time_reward", true);
        boolean allowReplay = yml.getBoolean("completion.allow_replay", true);
        int ccReward = yml.getInt("completion.cc_reward", 30);
        String returnWorld = yml.getString("completion.return_world", "t_hub");
        
        return new NPCEventConfig(
                id, name, description,
                worldName,
                platformSizeX, platformSizeZ, floorMaterial, wallMaterial, wallHeight,
                clearInventory, giveBookOfCourage, gamemode, allowPvp, allowBuild, allowBreak,
                npcHealth, npcSpeed, npcDamage, npcTotems, npcWeapon, npcArmor,
                sounds,
                phases,
                trackCompletion, oneTimeReward, allowReplay, ccReward, returnWorld
        );
    }
    
    /**
     * Load phases from configuration section.
     */
    private List<NPCEventPhase> loadPhases(ConfigurationSection phasesSection) {
        List<NPCEventPhase> phases = new ArrayList<>();
        if (phasesSection == null) return phases;
        
        for (String key : phasesSection.getKeys(false)) {
            ConfigurationSection phaseSection = phasesSection.getConfigurationSection(key);
            if (phaseSection == null) continue;
            
            NPCEventPhase phase = loadPhase(phaseSection);
            if (phase != null) {
                phases.add(phase);
            }
        }
        
        return phases;
    }
    
    /**
     * Load a single phase from configuration section.
     */
    private NPCEventPhase loadPhase(ConfigurationSection section) {
        String id = section.getString("id", "phase_" + section.getName());
        String typeStr = section.getString("type", "CUSTOM");
        NPCEventPhase.PhaseType type;
        try {
            type = NPCEventPhase.PhaseType.valueOf(typeStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            type = NPCEventPhase.PhaseType.CUSTOM;
        }
        
        int durationTicks = section.getInt("duration_ticks", 0);
        
        String endConditionStr = section.getString("end_condition", "TIME_ONLY");
        NPCEventPhase.EndCondition endCondition;
        try {
            endCondition = NPCEventPhase.EndCondition.valueOf(endConditionStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            endCondition = NPCEventPhase.EndCondition.TIME_ONLY;
        }
        
        // Load actions
        List<NPCEventAction> actions = loadActions(section.getConfigurationSection("actions"));
        
        // Question fields
        String questionTitle = section.getString("question_title");
        String questionText = section.getString("question_text");
        NPCEventQuestion question = loadQuestion(section.getConfigurationSection("question"));
        int countdownSeconds = section.getInt("countdown_seconds", 5);
        boolean retryOnWrong = section.getBoolean("retry_on_wrong", true);
        List<String> successDialogue = section.getStringList("success_dialogue");
        
        // Combat fields
        String mobType = section.getString("mob_type");
        int mobCountPerPlayer = section.getInt("mob_count_per_player", 1);
        
        return new NPCEventPhase.Builder()
                .id(id)
                .type(type)
                .durationTicks(durationTicks)
                .endCondition(endCondition)
                .actions(actions)
                .questionTitle(questionTitle)
                .questionText(questionText)
                .question(question)
                .countdownSeconds(countdownSeconds)
                .retryOnWrong(retryOnWrong)
                .successDialogue(successDialogue)
                .mobType(mobType)
                .mobCountPerPlayer(mobCountPerPlayer)
                .build();
    }
    
    /**
     * Load actions from configuration section.
     */
    private List<NPCEventAction> loadActions(ConfigurationSection actionsSection) {
        List<NPCEventAction> actions = new ArrayList<>();
        if (actionsSection == null) return actions;
        
        for (String key : actionsSection.getKeys(false)) {
            ConfigurationSection actionSection = actionsSection.getConfigurationSection(key);
            if (actionSection == null) continue;
            
            NPCEventAction action = loadAction(actionSection);
            if (action != null) {
                actions.add(action);
            }
        }
        
        return actions;
    }
    
    /**
     * Load a single action from configuration section.
     */
    private NPCEventAction loadAction(ConfigurationSection section) {
        String typeStr = section.getString("type", "WAIT");
        NPCEventAction.ActionType type;
        try {
            type = NPCEventAction.ActionType.valueOf(typeStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
        
        NPCEventAction.Builder builder = new NPCEventAction.Builder()
                .type(type)
                .delayTicks(section.getInt("delay_ticks", 0));
        
        // Type-specific fields
        switch (type) {
            case TITLE:
                builder.title(section.getString("title"))
                       .subtitle(section.getString("subtitle"))
                       .fadeIn(section.getInt("fade_in", 10))
                       .stay(section.getInt("stay", 70))
                       .fadeOut(section.getInt("fade_out", 20));
                break;
            case SOUND:
                builder.soundKey(section.getString("sound"))
                       .volume((float) section.getDouble("volume", 1.0))
                       .pitch((float) section.getDouble("pitch", 1.0));
                break;
            case EFFECT:
                builder.effectType(section.getString("effect"))
                       .count(section.getInt("count", 1));
                break;
            case NPC_TITLE:
                builder.lines(section.getStringList("lines"))
                       .delayBetweenLines(section.getInt("delay_between_lines", 40));
                break;
            case NPC_EQUIP:
                builder.slot(section.getString("slot"))
                       .item(section.getString("item"));
                break;
            case SPAWN_MOBS:
                builder.mobType(section.getString("mob_type"))
                       .mobCount(section.getInt("count", 1))
                       .mobCountPerPlayer(section.getBoolean("per_player", false));
                break;
            case GIVE_ITEM:
                builder.itemMaterial(section.getString("item"))
                       .itemAmount(section.getInt("amount", 1));
                ConfigurationSection enchants = section.getConfigurationSection("enchantments");
                if (enchants != null) {
                    Map<String, Integer> enchantMap = new HashMap<>();
                    for (String enchant : enchants.getKeys(false)) {
                        enchantMap.put(enchant, enchants.getInt(enchant));
                    }
                    builder.itemEnchantments(enchantMap);
                }
                break;
            case TELEPORT:
                builder.targetWorld(section.getString("world"))
                       .targetX(section.isSet("x") ? section.getDouble("x") : null)
                       .targetY(section.isSet("y") ? section.getDouble("y") : null)
                       .targetZ(section.isSet("z") ? section.getDouble("z") : null);
                break;
            case SET_FLOOR:
                builder.floorPattern(section.getString("pattern"));
                break;
            case REWARD:
                builder.ccAmount(section.getInt("cc", 0))
                       .onlySurvivors(section.getBoolean("only_survivors", true));
                break;
            case WAIT:
                // delay_ticks already set
                break;
            case COMMAND:
                builder.command(section.getString("command"));
                break;
        }
        
        return builder.build();
    }
    
    /**
     * Load a question from configuration section.
     */
    private NPCEventQuestion loadQuestion(ConfigurationSection section) {
        if (section == null) return null;
        
        ConfigurationSection correctSection = section.getConfigurationSection("correct");
        ConfigurationSection wrongSection = section.getConfigurationSection("wrong");
        
        NPCEventQuestion.Answer correct = loadAnswer(correctSection, false);
        NPCEventQuestion.Answer wrong = loadAnswer(wrongSection, true);
        
        return new NPCEventQuestion(correct, wrong);
    }
    
    /**
     * Load an answer from configuration section.
     */
    private NPCEventQuestion.Answer loadAnswer(ConfigurationSection section, boolean isWrongAnswer) {
        if (section == null) return null;
        
        String zoneMaterial = section.getString("zone");
        String text = section.getString("text");
        String rewardItem = section.getString("reward_item");
        List<String> extraItemsList = section.getStringList("extra_items");
        String[] extraItems = extraItemsList.isEmpty() ? null : extraItemsList.toArray(new String[0]);
        int penaltyDamage = section.getInt("penalty_damage", isWrongAnswer ? 4 : 0);
        String penaltyMessage = section.getString("penalty_message", "טעות!");
        
        // Load enchantments
        Map<String, Integer> enchantments = null;
        ConfigurationSection enchantsSection = section.getConfigurationSection("enchantments");
        if (enchantsSection != null) {
            enchantments = new HashMap<>();
            for (String key : enchantsSection.getKeys(false)) {
                enchantments.put(key, enchantsSection.getInt(key));
            }
        }
        
        return new NPCEventQuestion.AnswerBuilder()
                .zoneMaterial(zoneMaterial)
                .text(text)
                .rewardItem(rewardItem)
                .rewardEnchantments(enchantments)
                .extraItems(extraItems)
                .penaltyDamage(penaltyDamage)
                .penaltyMessage(penaltyMessage)
                .build();
    }
    
    /**
     * Create an example event file.
     */
    private void createExampleEventFile() {
        File exampleFile = new File(eventsFolder, "depresso_negative_talk1.yml");
        if (exampleFile.exists()) return;
        
        try {
            exampleFile.createNewFile();
            FileConfiguration yml = YamlConfiguration.loadConfiguration(exampleFile);
            
            // Basic info
            yml.set("id", "depresso_negative_talk1");
            yml.set("name", "דיפרסו - שיחה שלילית");
            yml.set("description", "מפגש עם הליצן השלילי");
            
            // World
            yml.set("world.name", "depresso");
            
            // Platform
            yml.set("platform.size_x", 16);
            yml.set("platform.size_z", 16);
            yml.set("platform.floor_material", "STONE");
            yml.set("platform.wall_material", "BARRIER");
            yml.set("platform.wall_height", 3);
            
            // Player setup
            yml.set("player_setup.clear_inventory", true);
            yml.set("player_setup.give_book_of_courage", true);
            yml.set("player_setup.gamemode", "ADVENTURE");
            yml.set("player_setup.allow_pvp", false);
            yml.set("player_setup.allow_build", false);
            yml.set("player_setup.allow_break", false);
            
            // NPC (Zombie)
            yml.set("npc.health", 9999);
            yml.set("npc.speed", 0.35);
            yml.set("npc.damage", 6);
            yml.set("npc.totems", 128);
            yml.set("npc.weapon", "WOODEN_SWORD");
            yml.set("npc.armor", "NETHERITE");
            
            // Sounds
            yml.set("sounds.intro", "minecraft:english_room.undertaker_bell");
            yml.set("sounds.combat", "minecraft:english_room.boss_1");
            yml.set("sounds.question", "minecraft:block.note_block.pling");
            yml.set("sounds.success", "minecraft:entity.player.levelup");
            yml.set("sounds.failure", "minecraft:entity.villager.no");
            yml.set("sounds.victory", "minecraft:english_room.trophy_1");
            
            // Phases
            // Phase 1: Intro
            yml.set("phases.1.id", "intro");
            yml.set("phases.1.type", "DIALOGUE");
            yml.set("phases.1.actions.1.type", "TITLE");
            yml.set("phases.1.actions.1.title", "הגעתם לדיפרסו");
            yml.set("phases.1.actions.1.subtitle", "האדם השלילי בעולם");
            yml.set("phases.1.actions.1.fade_in", 10);
            yml.set("phases.1.actions.1.stay", 60);
            yml.set("phases.1.actions.1.fade_out", 10);
            yml.set("phases.1.actions.2.type", "SOUND");
            yml.set("phases.1.actions.2.sound", "intro");
            yml.set("phases.1.actions.3.type", "EFFECT");
            yml.set("phases.1.actions.3.effect", "THUNDER");
            yml.set("phases.1.actions.3.count", 4);
            yml.set("phases.1.actions.3.delay_ticks", 40);
            yml.set("phases.1.actions.4.type", "SPAWN_NPC");
            yml.set("phases.1.actions.4.delay_ticks", 60);
            
            // Phase 2: NPC Dialogue
            yml.set("phases.2.id", "npc_dialogue_1");
            yml.set("phases.2.type", "DIALOGUE");
            yml.set("phases.2.actions.1.type", "NPC_TITLE");
            yml.set("phases.2.actions.1.lines", Arrays.asList(
                "פעם הייתי גם ילד",
                "ואף אחד לא האמין בי",
                "והיום יש לי מטרה אחת",
                "לגרום לכל ילד לוותר!"
            ));
            yml.set("phases.2.actions.1.delay_between_lines", 40);
            
            // Phase 3: Combat
            yml.set("phases.3.id", "combat_1");
            yml.set("phases.3.type", "COMBAT");
            yml.set("phases.3.duration_ticks", 1200);
            yml.set("phases.3.end_condition", "TIME_ONLY");
            yml.set("phases.3.actions.1.type", "SOUND");
            yml.set("phases.3.actions.1.sound", "combat");
            yml.set("phases.3.actions.2.type", "NPC_AGGRO");
            
            // Phase 4: Post-combat dialogue
            yml.set("phases.4.id", "post_combat_dialogue");
            yml.set("phases.4.type", "DIALOGUE");
            yml.set("phases.4.actions.1.type", "NPC_TITLE");
            yml.set("phases.4.actions.1.lines", Arrays.asList(
                "אמרתי לכם",
                "אתם צריכים לוותר",
                "בחיים שום דבר לא אפשרי",
                "תראו אותי אני ויתרתי מזמן",
                "אין לי חברים",
                "ובחיים לא יהיו לי"
            ));
            yml.set("phases.4.actions.1.delay_between_lines", 40);
            
            // Phase 5: Question 1
            yml.set("phases.5.id", "question_1");
            yml.set("phases.5.type", "QUESTION");
            yml.set("phases.5.question_title", "שאלה ראשונה");
            yml.set("phases.5.question_text", "האם דיפרסו צודק?");
            yml.set("phases.5.countdown_seconds", 5);
            yml.set("phases.5.retry_on_wrong", true);
            yml.set("phases.5.question.correct.zone", "RED_WOOL");
            yml.set("phases.5.question.correct.text", "לא דיפרסו טועה");
            yml.set("phases.5.question.correct.reward_item", "DIAMOND_SWORD");
            yml.set("phases.5.question.correct.enchantments.KNOCKBACK", 10);
            yml.set("phases.5.question.wrong.zone", "GREEN_WOOL");
            yml.set("phases.5.question.wrong.text", "כן דיפרסו צודק");
            yml.set("phases.5.question.wrong.penalty_damage", 4);
            yml.set("phases.5.question.wrong.penalty_message", "טעות!");
            yml.set("phases.5.success_dialogue", Arrays.asList(
                "נכון!",
                "זו רק הדעה שלו",
                "דיפרסו לא יודע",
                "שבחיים הכל אפשרי"
            ));
            
            // Phase 6: Question 2
            yml.set("phases.6.id", "question_2");
            yml.set("phases.6.type", "QUESTION");
            yml.set("phases.6.question_title", "שאלה שנייה");
            yml.set("phases.6.question_text", "מה יכול לעזור לו?");
            yml.set("phases.6.countdown_seconds", 5);
            yml.set("phases.6.retry_on_wrong", true);
            yml.set("phases.6.question.correct.zone", "GREEN_WOOL");
            yml.set("phases.6.question.correct.text", "דיבור פנימי!");
            yml.set("phases.6.question.correct.reward_item", "BOW");
            yml.set("phases.6.question.correct.extra_items", Arrays.asList("ARROW:64"));
            yml.set("phases.6.question.wrong.zone", "RED_WOOL");
            yml.set("phases.6.question.wrong.text", "נשימות עמוקות");
            yml.set("phases.6.question.wrong.penalty_damage", 4);
            yml.set("phases.6.success_dialogue", Arrays.asList(
                "נכון!",
                "דיבור פנימי עוזר",
                "תגידו עכשיו:",
                "אנחנו נתגבר!"
            ));
            
            // Phase 7: Final combat with phantoms
            yml.set("phases.7.id", "final_combat");
            yml.set("phases.7.type", "COMBAT");
            yml.set("phases.7.duration_ticks", 1200);
            yml.set("phases.7.end_condition", "SURVIVE_OR_WIN");
            yml.set("phases.7.mob_type", "PHANTOM");
            yml.set("phases.7.mob_count_per_player", 5);
            yml.set("phases.7.actions.1.type", "TITLE");
            yml.set("phases.7.actions.1.title", "קרב!");
            yml.set("phases.7.actions.1.subtitle", "עליכם לנצח פאנטומים!");
            yml.set("phases.7.actions.2.type", "SPAWN_MOBS");
            yml.set("phases.7.actions.2.mob_type", "PHANTOM");
            yml.set("phases.7.actions.2.count", 5);
            yml.set("phases.7.actions.2.per_player", true);
            
            // Phase 8: Victory
            yml.set("phases.8.id", "victory");
            yml.set("phases.8.type", "VICTORY");
            yml.set("phases.8.actions.1.type", "SOUND");
            yml.set("phases.8.actions.1.sound", "victory");
            yml.set("phases.8.actions.2.type", "REWARD");
            yml.set("phases.8.actions.2.cc", 30);
            yml.set("phases.8.actions.2.only_survivors", true);
            yml.set("phases.8.actions.3.type", "TITLE");
            yml.set("phases.8.actions.3.title", "§6ניצחון!");
            yml.set("phases.8.actions.3.subtitle", "קיבלתם 30 מטבעות אומץ!");
            yml.set("phases.8.actions.4.type", "TELEPORT");
            yml.set("phases.8.actions.4.world", "t_hub");
            yml.set("phases.8.actions.4.delay_ticks", 100);
            
            // Completion
            yml.set("completion.track", true);
            yml.set("completion.one_time_reward", true);
            yml.set("completion.allow_replay", true);
            yml.set("completion.cc_reward", 30);
            yml.set("completion.return_world", "t_hub");
            
            yml.save(exampleFile);
            plugin.getLogger().info("Created example NPC event file: depresso_negative_talk1.yml");
            
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to create example event file: " + e.getMessage());
        }
    }
    
    /**
     * Create the depresso_self_talk1 event file.
     * This is a self-talk event where players learn about positive inner dialogue.
     */
    private void createDepressoSelfTalk1File() {
        File eventFile = new File(eventsFolder, "depresso_self_talk1.yml");
        if (eventFile.exists()) return;
        
        try {
            eventFile.createNewFile();
            FileConfiguration yml = YamlConfiguration.loadConfiguration(eventFile);
            
            // ============================================================
            // EVENT DOCUMENTATION HEADER
            // ============================================================
            yml.options().header(
                "=============================================================\n" +
                "  Depresso Self Talk 1 - NPC Event Configuration\n" +
                "=============================================================\n" +
                "\n" +
                "  DEATH BEHAVIOR:\n" +
                "  - If a player dies during this event, they are OUT.\n" +
                "  - They will be teleported to t_hub with no rewards.\n" +
                "  - A 'Game Over' title and sound will be displayed.\n" +
                "\n" +
                "  INVENTORY & ARMOR CLEARING:\n" +
                "  - clear_inventory: true  -> Clears ALL items AND armor.\n" +
                "  - For this event: YES, clear everything.\n" +
                "  - Players start fresh with only Book of Courage.\n" +
                "\n" +
                "============================================================="
            );
            
            // Basic info
            yml.set("id", "depresso_self_talk1");
            yml.set("name", "דיפרסו - דיבור פנימי");
            yml.set("description", "למד על כוחו של הדיבור הפנימי החיובי");
            
            // World
            yml.set("world.name", "depresso");
            
            // Platform
            yml.set("platform.size_x", 20);
            yml.set("platform.size_z", 20);
            yml.set("platform.floor_material", "GRAY_CONCRETE");
            yml.set("platform.wall_material", "BARRIER");
            yml.set("platform.wall_height", 4);
            
            // Player setup - WITH DOCUMENTATION COMMENTS
            // Note: clear_inventory: true will clear BOTH inventory AND armor
            yml.set("player_setup.clear_inventory", true);  // Clears inventory AND armor
            yml.set("player_setup.give_book_of_courage", true);
            yml.set("player_setup.gamemode", "ADVENTURE");
            yml.set("player_setup.allow_pvp", false);
            yml.set("player_setup.allow_build", false);
            yml.set("player_setup.allow_break", false);
            
            // NPC (Zombie) - lighter version for self-talk focus
            yml.set("npc.health", 500);
            yml.set("npc.speed", 0.25);
            yml.set("npc.damage", 4);
            yml.set("npc.totems", 32);
            yml.set("npc.weapon", "AIR");
            yml.set("npc.armor", "LEATHER");
            
            // Sounds
            yml.set("sounds.intro", "minecraft:english_room.undertaker_bell");
            yml.set("sounds.dialogue", "minecraft:block.note_block.bass");
            yml.set("sounds.question", "minecraft:block.note_block.pling");
            yml.set("sounds.success", "minecraft:entity.player.levelup");
            yml.set("sounds.failure", "minecraft:entity.villager.no");
            yml.set("sounds.victory", "minecraft:english_room.trophy_1");
            
            // Phases
            // Phase 1: Intro
            yml.set("phases.1.id", "intro");
            yml.set("phases.1.type", "DIALOGUE");
            yml.set("phases.1.actions.1.type", "TITLE");
            yml.set("phases.1.actions.1.title", "§cדיפרסו");
            yml.set("phases.1.actions.1.subtitle", "§7דיבור פנימי");
            yml.set("phases.1.actions.1.fade_in", 20);
            yml.set("phases.1.actions.1.stay", 60);
            yml.set("phases.1.actions.1.fade_out", 20);
            yml.set("phases.1.actions.2.type", "SOUND");
            yml.set("phases.1.actions.2.sound", "intro");
            yml.set("phases.1.actions.3.type", "SPAWN_NPC");
            yml.set("phases.1.actions.3.delay_ticks", 80);
            
            // Phase 2: NPC Opening Dialogue
            yml.set("phases.2.id", "npc_dialogue_1");
            yml.set("phases.2.type", "DIALOGUE");
            yml.set("phases.2.actions.1.type", "NPC_TITLE");
            yml.set("phases.2.actions.1.lines", Arrays.asList(
                "שלום לכם...",
                "אני דיפרסו",
                "יש לי קול בראש",
                "שאומר לי שאני לא מסוגל",
                "אתם מכירים את הקול הזה?"
            ));
            yml.set("phases.2.actions.1.delay_between_lines", 50);
            
            // Phase 3: Question 1 - About inner voice
            yml.set("phases.3.id", "question_1");
            yml.set("phases.3.type", "QUESTION");
            yml.set("phases.3.question_title", "שאלה ראשונה");
            yml.set("phases.3.question_text", "האם הקול הפנימי תמיד צודק?");
            yml.set("phases.3.countdown_seconds", 7);
            yml.set("phases.3.retry_on_wrong", true);
            yml.set("phases.3.question.correct.zone", "RED_WOOL");
            yml.set("phases.3.question.correct.text", "לא! הקול לפעמים טועה");
            yml.set("phases.3.question.correct.reward_item", "WOODEN_SWORD");
            yml.set("phases.3.question.wrong.zone", "GREEN_WOOL");
            yml.set("phases.3.question.wrong.text", "כן, הקול תמיד צודק");
            yml.set("phases.3.question.wrong.penalty_damage", 3);
            yml.set("phases.3.question.wrong.penalty_message", "§cלא נכון!");
            yml.set("phases.3.success_dialogue", Arrays.asList(
                "נכון מאוד!",
                "הקול הפנימי לא תמיד צודק",
                "אפשר לשנות אותו!"
            ));
            
            // Phase 4: Dialogue about changing inner voice
            yml.set("phases.4.id", "npc_dialogue_2");
            yml.set("phases.4.type", "DIALOGUE");
            yml.set("phases.4.actions.1.type", "NPC_TITLE");
            yml.set("phases.4.actions.1.lines", Arrays.asList(
                "אבל איך משנים את הקול?",
                "איך הופכים מחשבות שליליות",
                "למחשבות חיוביות?",
                "יש טכניקה פשוטה..."
            ));
            yml.set("phases.4.actions.1.delay_between_lines", 50);
            
            // Phase 5: Question 2 - How to change
            yml.set("phases.5.id", "question_2");
            yml.set("phases.5.type", "QUESTION");
            yml.set("phases.5.question_title", "שאלה שנייה");
            yml.set("phases.5.question_text", "מה עוזר לשנות את הקול הפנימי?");
            yml.set("phases.5.countdown_seconds", 7);
            yml.set("phases.5.retry_on_wrong", true);
            yml.set("phases.5.question.correct.zone", "GREEN_WOOL");
            yml.set("phases.5.question.correct.text", "דיבור פנימי חיובי!");
            yml.set("phases.5.question.correct.reward_item", "SHIELD");
            yml.set("phases.5.question.wrong.zone", "RED_WOOL");
            yml.set("phases.5.question.wrong.text", "להתעלם מהמחשבות");
            yml.set("phases.5.question.wrong.penalty_damage", 3);
            yml.set("phases.5.success_dialogue", Arrays.asList(
                "מצוין!",
                "דיבור פנימי חיובי",
                "יכול לשנות הכל!",
                "תגידו: אני מסוגל!"
            ));
            
            // Phase 6: Victory
            yml.set("phases.6.id", "victory");
            yml.set("phases.6.type", "VICTORY");
            yml.set("phases.6.actions.1.type", "SOUND");
            yml.set("phases.6.actions.1.sound", "victory");
            yml.set("phases.6.actions.2.type", "NPC_REMOVE");
            yml.set("phases.6.actions.3.type", "REWARD");
            yml.set("phases.6.actions.3.cc", 20);
            yml.set("phases.6.actions.3.only_survivors", true);
            yml.set("phases.6.actions.4.type", "TITLE");
            yml.set("phases.6.actions.4.title", "§6כל הכבוד!");
            yml.set("phases.6.actions.4.subtitle", "§aלמדתם על דיבור פנימי! +20 מטבעות");
            yml.set("phases.6.actions.5.type", "TELEPORT");
            yml.set("phases.6.actions.5.world", "t_hub");
            yml.set("phases.6.actions.5.delay_ticks", 100);
            
            // Completion
            yml.set("completion.track", true);
            yml.set("completion.one_time_reward", true);
            yml.set("completion.allow_replay", true);
            yml.set("completion.cc_reward", 20);
            yml.set("completion.return_world", "t_hub");
            
            yml.save(eventFile);
            plugin.getLogger().info("Created NPC event file: depresso_self_talk1.yml");
            
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to create depresso_self_talk1 event file: " + e.getMessage());
        }
    }
}

