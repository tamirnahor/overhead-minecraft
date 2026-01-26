package com.englishroom.overhead;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import com.englishroom.overhead.book.BookGUIManager;
import com.englishroom.overhead.book.BookListener;
import com.englishroom.overhead.book.BookOfCourage;
import com.englishroom.overhead.gui.GUIManager;
import com.englishroom.overhead.hud.HUDManager;
import com.englishroom.overhead.lesson.command.LessonCommand;
import com.englishroom.overhead.lesson.config.ConfigManager;
import com.englishroom.overhead.lesson.manager.LessonGuiManager;
import com.englishroom.overhead.lesson.manager.ListenerManager;
import com.englishroom.overhead.lesson.repository.ExternalCommsRepository;
import com.englishroom.overhead.lesson.repository.InitialCommandsRepository;
import com.englishroom.overhead.lesson.repository.LessonCommandsRepository;
import com.englishroom.overhead.lesson.repository.LessonRepository;
import com.englishroom.overhead.lesson.repository.MapLocationsRepository;
import com.englishroom.overhead.lesson.repository.SoundboardRepository;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.quest.QuestDefinition;
import com.englishroom.overhead.quest.QuestManager;
import com.englishroom.overhead.wand.WandListener;
import com.englishroom.overhead.wand.WandManager;
import com.englishroom.overhead.group.GroupManager;
import com.englishroom.overhead.lesson.repository.ExcellenceRepository;
import com.englishroom.overhead.lesson.ui.listener.ExcellentRoundGuiListener;
import com.englishroom.overhead.chatbot.ChatbotManager;
import com.englishroom.overhead.npcevent.NPCEventManager;
import com.englishroom.overhead.npcevent.listener.NPCEventListener;
import com.englishroom.overhead.verification.VerificationManager;
import com.englishroom.overhead.webhook.ExternalQuestManager;
import com.englishroom.overhead.webhook.RewardChestService;
import com.englishroom.overhead.webhook.RewardDeliveryService;
import com.englishroom.overhead.webhook.WebhookConfig;
import com.englishroom.overhead.webhook.WebhookServer;
import com.englishroom.overhead.webhook.functions.CourageQuestCompletedFunction;
import com.englishroom.overhead.webhook.functions.GiveCoinsFunction;
import com.englishroom.overhead.webhook.functions.SendMessageFunction;
import com.englishroom.overhead.webhook.functions.UpdatePlayerFunction;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class OverheadCursorPlugin extends JavaPlugin implements Listener, TabCompleter {

    // Max raytrace distance for detecting players
    private static final double MAX_DISTANCE = 10.0;
    // Raytrace ray size
    private static final double RAY_SIZE = 0.2;
    // Y offset above player's head for the TextDisplay
    private static final double Y_OFFSET = 2.30;
    // Angle threshold for self-view detection (F5 frontal mode)
    private static final double SELF_VIEW_ANGLE_THRESHOLD = 0.7; // cos of ~45 degrees

    // Map of target player UUID -> their TextDisplay entity
    private final Map<UUID, TextDisplay> targetDisplays = new HashMap<>();

    // Map of viewer UUID -> the target UUID they are currently seeing (for hide/show logic)
    private final Map<UUID, UUID> viewerCurrentTarget = new HashMap<>();

    // Storage for overhead text: target UUID -> raw text with & color codes
    private final Map<UUID, String> storedTexts = new HashMap<>();

    // Storage for CC (Courage Coins): target UUID -> CC amount
    private final Map<UUID, Long> storedCC = new HashMap<>();
    
    // Storage for Rank: target UUID -> rank level (0-7)
    private final Map<UUID, Integer> storedRanks = new HashMap<>();
    
    // Storage for completed quests: target UUID -> list of quest instance IDs
    private final Map<UUID, List<String>> storedQuests = new HashMap<>();
    
    // Storage for phone numbers: target UUID -> phone number
    private final Map<UUID, String> storedPhones = new HashMap<>();
    
    // Storage for notes: target UUID -> notes text
    private final Map<UUID, String> storedNotes = new HashMap<>();
    
    // Storage for emails: target UUID -> email address
    private final Map<UUID, String> storedEmails = new HashMap<>();
    
    // Storage for birthdates: target UUID -> birthdate (dd/mm/yyyy format)
    private final Map<UUID, String> storedBirthdates = new HashMap<>();
    
    // Storage for client status: target UUID -> status (lead|client|past-client)
    private final Map<UUID, String> storedClientStatus = new HashMap<>();
    
    // Storage for verification status: target UUID -> verified (default: false)
    private final Map<UUID, Boolean> storedVerified = new HashMap<>();
    
    // ==================== Parent-Configurable Fields ====================
    // These fields can be set by parents via inbound webhook from CRM
    
    // Storage for crucial categories to improve (from 9 categories by Tamir Nahor)
    private final Map<UUID, List<String>> storedCrucialCategories = new HashMap<>();
    
    // Storage for critical anxieties to avoid (e.g., hostile mobs, heights, darkness)
    private final Map<UUID, List<String>> storedCriticalAnxieties = new HashMap<>();
    
    // Storage for favorite stuff (e.g., pets, pvp, build, parkour)
    private final Map<UUID, List<String>> storedFavoriteStuff = new HashMap<>();
    
    // Storage for main difficulties (Hebrew text)
    private final Map<UUID, String> storedMainDifficulties = new HashMap<>();
    
    // Storage for main values to implement (e.g., אומץ, מנהיגות, מסוגלות)
    private final Map<UUID, List<String>> storedMainValues = new HashMap<>();
    
    // Storage for self-talk main sentence (Hebrew text)
    private final Map<UUID, String> storedSelfTalkSentence = new HashMap<>();
    
    // Players whose overhead should be hidden (e.g., during question/options arenas)
    private final Set<UUID> hiddenOverheadPlayers = new HashSet<>();
    
    // Rank definitions loaded from config
    private final List<RankDefinition> rankDefinitions = new ArrayList<>();
    
    // Webhook URL for sending data
    private static final String WEBHOOK_URL = "https://services.leadconnectorhq.com/hooks/fas7MZ5zACCzwgYya1lm/webhook-trigger/040fde29-e335-473b-9a9a-8e4538f29392";
    
    // HTTP client for webhook calls
    private HttpClient httpClient;

    // File for persistence
    private File dataFile;
    private FileConfiguration dataConfig;
    
    // Ranks config file
    private File ranksFile;
    private FileConfiguration ranksConfig;
    
    // Main config file
    private File configFile;
    private FileConfiguration mainConfig;

    // Task reference for cleanup
    private BukkitTask tickTask;
    
    // Wand and GUI managers
    private WandManager wandManager;
    private GUIManager guiManager;
    
    // Group manager
    private GroupManager groupManager;
    
    // Excellence repository and lesson command
    private ExcellenceRepository excellenceRepository;
    private LessonCommand lessonCommand;
    
    // New managers
    private HUDManager hudManager;
    private BookOfCourage bookOfCourage;
    private BookGUIManager bookGUIManager;
    private BookListener bookListener;
    private QuestManager questManager;
    
    // Lesson system components
    private LessonRepository lessonRepository;
    private LessonService lessonService;
    private InitialCommandsRepository initialCommandsRepository;
    private ConfigManager lessonConfigManager;
    private ListenerManager lessonListenerManager;
    
    // GUI Manager (Phase 7) - also manages repositories used by GUIs and commands
    private LessonGuiManager lessonGuiManager;
    
    // Chatbot Manager
    private ChatbotManager chatbotManager;
    
    // NPC Event Manager
    private NPCEventManager npcEventManager;
    
    // Verification Manager
    private VerificationManager verificationManager;
    
    // Shop Manager
    private com.englishroom.overhead.shop.ShopManager shopManager;
    
    // Build World Manager
    private com.englishroom.overhead.build.BuildWorldManager buildWorldManager;
    
    // Email Template Manager
    private com.englishroom.overhead.email.EmailTemplateManager emailTemplateManager;
    
    // Webhook System
    private WebhookConfig webhookConfig;
    private WebhookServer webhookServer;
    private ExternalQuestManager externalQuestManager;
    private RewardChestService rewardChestService;
    private RewardDeliveryService rewardDeliveryService;
    
    /**
     * Represents a rank definition with level, name, and color.
     */
    public static class RankDefinition {
        public final int level;
        public final String name;
        public final String colorCode; // Minecraft color code like &f, &e, &a, &0
        
        public RankDefinition(int level, String name, String colorCode) {
            this.level = level;
            this.name = name;
            this.colorCode = colorCode;
        }
    }

    @Override
    public void onEnable() {
        // Initialize HTTP client for webhooks
        httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
        
        // Load main config first
        loadMainConfig();
        
        // Load ranks config
        loadRanksConfig();
        
        // Load stored texts from file
        loadData();
        
        // Initialize managers
        wandManager = new WandManager(this);
        guiManager = new GUIManager(this);
        groupManager = new GroupManager(this);
        
        // Initialize HUD manager
        hudManager = new HUDManager(this);
        boolean hudEnabled = mainConfig.getBoolean("hud.enabled", true);
        int hudUpdateInterval = mainConfig.getInt("hud.update_interval_ticks", 20);
        String hudTitle = mainConfig.getString("hud.title", "מסע האומץ");
        hudManager.configure(hudEnabled, hudUpdateInterval, hudTitle);
        
        // Initialize Book of Courage
        bookOfCourage = new BookOfCourage(this);
        boolean bookEnabled = mainConfig.getBoolean("book.enabled", true);
        int bookSlot = mainConfig.getInt("book.slot", 8);
        bookOfCourage.configure(bookEnabled, bookSlot);
        
        // Initialize Book GUI manager
        bookGUIManager = new BookGUIManager(this);
        String smpCommand = mainConfig.getString("teleport.smp_command", "mvtp students");
        String spawnCommand = mainConfig.getString("teleport.spawn_command", "mvtp t_hub");
        bookGUIManager.configureTeleport(smpCommand, spawnCommand);
        
        // Initialize Quest manager
        questManager = new QuestManager(this);
        questManager.initialize();
        
        // Link quest manager to book GUI
        bookGUIManager.setQuestManager(questManager);
        
        // Initialize Shop System
        initializeShopSystem();
        
        // Initialize Build World System
        initializeBuildWorldSystem();
        
        // Initialize Webhook System
        initializeWebhookSystem();
        
            // Initialize Lesson System
            initializeLessonSystem();
            
            // Register Lesson Commands
            registerLessonCommands();
            
            // Initialize Chatbot System
            initializeChatbotSystem();
            
            // Initialize NPC Event System
            initializeNPCEventSystem();
            
            // Initialize Verification System
            initializeVerificationSystem();
            
            // Initialize Book listener
        bookListener = new BookListener(this, bookOfCourage, bookGUIManager);

        // Register events
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getPluginManager().registerEvents(new WandListener(this, wandManager, guiManager), this);
        Bukkit.getPluginManager().registerEvents(guiManager, this);
        Bukkit.getPluginManager().registerEvents(bookGUIManager, this);
        Bukkit.getPluginManager().registerEvents(bookListener, this);
        Bukkit.getPluginManager().registerEvents(new ExcellentRoundGuiListener(this), this);
        
        // Initialize HUD manager (registers its own events)
        hudManager.initialize();
        
        // Wire up BookInputManager coordination with Book of Courage system
        // This prevents the Book of Courage ensure task from interfering with book input sessions
        if (chatbotManager != null && chatbotManager.getBookInputManager() != null) {
            // Tell BookInputManager about BookOfCourage so it can suspend/restore it
            chatbotManager.getBookInputManager().setBookOfCourage(bookOfCourage);
            
            // Tell BookListener about BookInputManager so ensure task skips players with active sessions
            bookListener.setBookInputManager(chatbotManager.getBookInputManager());
            
            // Tell GUIManager about BookInputManager for name/phone input
            guiManager.setBookInputManager(chatbotManager.getBookInputManager());
            
            // Tell VerificationManager about BookInputManager for phone/email input
            // And tell BookInputManager about VerificationManager for verification book handling
            if (verificationManager != null) {
                verificationManager.setBookInputManager(chatbotManager.getBookInputManager());
                chatbotManager.getBookInputManager().setVerificationManager(verificationManager);
            }
        }
        
        // Start book ensure task
        bookListener.startEnsureTask();

        // Start the tick task (every tick = 1L delay, 1L period)
        tickTask = Bukkit.getScheduler().runTaskTimer(this, this::onTick, 1L, 1L);

        // Register tab completers for overhead and courage commands
        if (getCommand("overhead") != null) {
            getCommand("overhead").setTabCompleter(this);
        }
        if (getCommand("courage") != null) {
            getCommand("courage").setTabCompleter(this);
        }
        
        getLogger().info("OverheadCursor enabled with HUD, Book of Courage, and Quest system!");
    }

    @Override
    public void onDisable() {
        // Cancel tick task
        if (tickTask != null) {
            tickTask.cancel();
        }
        
        // Shutdown Lesson Service
        if (lessonService != null) {
            lessonService.shutdown();
        }
        
        // Shutdown Chatbot Manager
        if (chatbotManager != null) {
            chatbotManager.shutdown();
        }
        
        // Shutdown NPC Event Manager
        if (npcEventManager != null) {
            npcEventManager.shutdown();
        }
        
        // Shutdown Verification Manager
        if (verificationManager != null) {
            verificationManager.shutdown();
        }
        
        // Shutdown Shop Manager
        if (shopManager != null) {
            shopManager.shutdown();
        }
        
        // Shutdown Build World Manager
        if (buildWorldManager != null) {
            buildWorldManager.shutdown();
        }
        
        // Shutdown Webhook Server
        if (webhookServer != null) {
            webhookServer.stop();
        }
        
        // Shutdown Reward Chest Service
        if (rewardChestService != null) {
            rewardChestService.shutdown();
        }
        
        // Save External Quest data
        if (externalQuestManager != null) {
            externalQuestManager.savePendingRewards();
        }
        
        // Shutdown HUD manager
        if (hudManager != null) {
            hudManager.shutdown();
        }
        
        // Stop book ensure task
        if (bookListener != null) {
            bookListener.stopEnsureTask();
        }

        // Remove all spawned TextDisplays
        for (TextDisplay display : targetDisplays.values()) {
            if (display != null && display.isValid()) {
                display.remove();
            }
        }
        targetDisplays.clear();
        viewerCurrentTarget.clear();
        
        // Clean up all overhead teams (oh_ prefix) from tab list sorting
        cleanupAllOverheadTeams();

        getLogger().info("OverheadCursor disabled!");
    }
    
    /**
     * Clean up all overhead teams used for tab list sorting.
     * Called on plugin disable to prevent orphaned teams.
     */
    private void cleanupAllOverheadTeams() {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        List<Team> teamsToRemove = new ArrayList<>();
        
        for (Team team : scoreboard.getTeams()) {
            if (team.getName().startsWith("oh_")) {
                teamsToRemove.add(team);
            }
        }
        
        for (Team team : teamsToRemove) {
            try {
                team.unregister();
            } catch (Exception ignored) {
                // Team might already be unregistered
            }
        }
        
        if (!teamsToRemove.isEmpty()) {
            getLogger().info("Cleaned up " + teamsToRemove.size() + " overhead teams.");
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        String cmdName = command.getName().toLowerCase();
        
        // Handle /overhead command
        if (cmdName.equals("overhead")) {
            return handleOverheadCommand(sender, args);
        }
        
        // Handle /courage command
        if (cmdName.equals("courage")) {
            return handleCourageCommand(sender, args);
        }
        
        return false;
    }
    
    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        String cmdName = command.getName().toLowerCase();
        
        // Handle /overhead tab completion
        if (cmdName.equals("overhead")) {
            return handleOverheadTabComplete(sender, args);
        }
        
        // Handle /courage tab completion
        if (cmdName.equals("courage")) {
            return handleCourageTabComplete(sender, args);
        }
        
        return Collections.emptyList();
    }
    
    /**
     * Tab completion for /overhead command
     */
    private List<String> handleOverheadTabComplete(CommandSender sender, String[] args) {
        if (!sender.isOp() && !sender.hasPermission("overhead.admin")) {
            return Collections.emptyList();
        }
        
        List<String> completions = new ArrayList<>();
        
        if (args.length == 1) {
            // First argument: subcommand
            List<String> subcommands = Arrays.asList("set", "remove", "cc", "rank", "phone", "player", "send", "wand", "reload", "addgroup", "listgroups", "group", "chatbot", "releasechat", "npc", "search");
            String prefix = args[0].toLowerCase();
            for (String sub : subcommands) {
                if (sub.startsWith(prefix)) {
                    completions.add(sub);
                }
            }
            return completions;
        }
        
        String subcommand = args[0].toLowerCase();
        
        switch (subcommand) {
            case "set", "remove", "phone" -> {
                if (args.length == 2) {
                    // Player name
                    return getOnlinePlayerNames(args[1]);
                }
            }
            case "cc", "rank" -> {
                if (args.length == 2) {
                    // Action: only "add" is supported
                    if ("add".startsWith(args[1].toLowerCase())) {
                        return List.of("add");
                    }
                }
                if (args.length == 3) {
                    // Player name or selector
                    String prefix = args[2].toLowerCase();
                    List<String> suggestions = new ArrayList<>();
                    
                    // Add selector suggestions
                    for (String selector : Arrays.asList("@a", "@p", "@a[distance=..100]", "@a[distance=..50]")) {
                        if (selector.toLowerCase().startsWith(prefix)) {
                            suggestions.add(selector);
                        }
                    }
                    
                    // Add online player names
                    suggestions.addAll(getOnlinePlayerNames(prefix));
                    return suggestions;
                }
                if (args.length == 4) {
                    // Amount suggestions
                    String prefix = args[3].toLowerCase();
                    List<String> amounts = subcommand.equals("cc") 
                        ? Arrays.asList("1", "5", "10", "20", "50", "100", "-10", "-50")
                        : Arrays.asList("1", "2", "-1");
                    return amounts.stream()
                        .filter(a -> a.startsWith(prefix))
                        .collect(Collectors.toList());
                }
            }
            case "send" -> {
                if (args.length == 2) {
                    // Player name
                    return getOnlinePlayerNames(args[1]);
                }
            }
            case "player" -> {
                if (args.length == 2) {
                    // Action: info, set, verify
                    String prefix = args[1].toLowerCase();
                    return Arrays.asList("info", "set", "verify").stream()
                        .filter(a -> a.startsWith(prefix))
                        .collect(Collectors.toList());
                }
                if (args.length == 3) {
                    // Player name
                    return getOnlinePlayerNames(args[2]);
                }
                if (args.length == 4 && args[1].equalsIgnoreCase("set")) {
                    // Field name
                    String prefix = args[3].toLowerCase();
                    return Arrays.asList("email", "birthdate", "client_status", "verified", "phone", "notes").stream()
                        .filter(f -> f.startsWith(prefix))
                        .collect(Collectors.toList());
                }
                if (args.length == 5 && args[1].equalsIgnoreCase("set")) {
                    String field = args[3].toLowerCase();
                    String prefix = args[4].toLowerCase();
                    // Provide value suggestions based on field
                    return switch (field) {
                        case "client_status" -> Arrays.asList("lead", "client", "past-client").stream()
                            .filter(v -> v.startsWith(prefix))
                            .collect(Collectors.toList());
                        case "verified" -> Arrays.asList("true", "false").stream()
                            .filter(v -> v.startsWith(prefix))
                            .collect(Collectors.toList());
                        default -> Collections.emptyList();
                    };
                }
            }
            case "group" -> {
                if (args.length == 2) {
                    // Group ID
                    String prefix = args[1].toLowerCase();
                    return groupManager.getAllGroupIds().stream()
                        .filter(id -> id.toLowerCase().startsWith(prefix))
                        .collect(Collectors.toList());
                }
                if (args.length == 3) {
                    // Action: list, add, remove
                    String prefix = args[2].toLowerCase();
                    return Arrays.asList("list", "add", "remove").stream()
                        .filter(a -> a.startsWith(prefix))
                        .collect(Collectors.toList());
                }
                if (args.length == 4) {
                    String action = args[2].toLowerCase();
                    if (action.equals("add") || action.equals("remove")) {
                        // Player name
                        return getOnlinePlayerNames(args[3]);
                    }
                }
            }
            case "chatbot" -> {
                if (args.length == 2) {
                    // Chat ID
                    String prefix = args[1].toLowerCase();
                    if (chatbotManager != null) {
                        return chatbotManager.getAllChatIds().stream()
                            .filter(id -> id.toLowerCase().startsWith(prefix))
                            .collect(Collectors.toList());
                    }
                }
                if (args.length == 3) {
                    // Player name
                    return getOnlinePlayerNames(args[2]);
                }
            }
            case "releasechat", "releasechattoplayer" -> {
                if (args.length == 2) {
                    // Player name
                    return getOnlinePlayerNames(args[1]);
                }
                if (args.length == 3) {
                    // Chat ID
                    String prefix = args[2].toLowerCase();
                    if (chatbotManager != null) {
                        return chatbotManager.getAllChatIds().stream()
                            .filter(id -> id.toLowerCase().startsWith(prefix))
                            .collect(Collectors.toList());
                    }
                }
            }
            case "npc" -> {
                if (args.length == 2) {
                    // Subcommand: start, stop, list, reload
                    String prefix = args[1].toLowerCase();
                    return Arrays.asList("start", "stop", "list", "reload").stream()
                        .filter(s -> s.startsWith(prefix))
                        .collect(Collectors.toList());
                }
                if (args.length == 3 && args[1].equalsIgnoreCase("start")) {
                    // Event ID
                    String prefix = args[2].toLowerCase();
                    if (npcEventManager != null) {
                        return npcEventManager.getEventIds().stream()
                            .filter(id -> id.toLowerCase().startsWith(prefix))
                            .collect(Collectors.toList());
                    }
                }
                if (args.length >= 4 && args[1].equalsIgnoreCase("start")) {
                    // Player names
                    return getOnlinePlayerNames(args[args.length - 1]);
                }
                if (args.length == 3 && args[1].equalsIgnoreCase("stop")) {
                    // Session ID or player name
                    return getOnlinePlayerNames(args[2]);
                }
            }
            case "search" -> {
                if (args.length == 2) {
                    // Search type: phone
                    String prefix = args[1].toLowerCase();
                    return Arrays.asList("phone").stream()
                        .filter(s -> s.startsWith(prefix))
                        .collect(Collectors.toList());
                }
                // No suggestions for the phone number itself
            }
        }
        
        return completions;
    }
    
    /**
     * Tab completion for /courage command
     */
    private List<String> handleCourageTabComplete(CommandSender sender, String[] args) {
        if (!sender.isOp() && !sender.hasPermission("courage.teacher")) {
            return Collections.emptyList();
        }
        
        List<String> completions = new ArrayList<>();
        
        if (args.length == 1) {
            // First argument: subcommand
            if ("complete".startsWith(args[0].toLowerCase())) {
                return List.of("complete");
            }
            return completions;
        }
        
        String subcommand = args[0].toLowerCase();
        
        if (subcommand.equals("complete")) {
            if (args.length == 2) {
                // Player name
                return getOnlinePlayerNames(args[1]);
            }
            if (args.length == 3) {
                // Quest ID
                String prefix = args[2].toLowerCase();
                return questManager.getAllQuests().stream()
                    .map(q -> q.getId())
                    .filter(id -> id.toLowerCase().startsWith(prefix))
                    .collect(Collectors.toList());
            }
        }
        
        return completions;
    }
    
    /**
     * Get list of online player names starting with prefix
     */
    private List<String> getOnlinePlayerNames(String prefix) {
        String lowerPrefix = prefix.toLowerCase();
        return Bukkit.getOnlinePlayers().stream()
            .map(Player::getName)
            .filter(name -> name.toLowerCase().startsWith(lowerPrefix))
            .collect(Collectors.toList());
    }
    
    /**
     * Handle /overhead command
     */
    private boolean handleOverheadCommand(CommandSender sender, String[] args) {
        // Must be OP or have overhead.admin permission
        if (!sender.isOp() && !sender.hasPermission("overhead.admin")) {
            sender.sendMessage(Component.text("§cYou don't have permission to use this command."));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(Component.text("§eUsage: /overhead <set|remove|cc|rank|phone|player|send|wand|reload|addgroup|listgroups|group>"));
            return true;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "set" -> handleSet(sender, args);
            case "remove" -> handleRemove(sender, args);
            case "cc" -> handleCC(sender, args);
            case "rank" -> handleRank(sender, args);
            case "phone" -> handlePhone(sender, args);
            case "player" -> handlePlayer(sender, args);
            case "playernotes" -> handlePlayerNotes(sender, args);
            case "groupnotes" -> handleGroupNotes(sender, args);
            case "groupphones" -> handleGroupPhones(sender, args);
            case "send" -> handleSend(sender, args);
            case "wand" -> handleWand(sender);
            case "reload" -> handleReload(sender);
            case "addgroup" -> handleAddGroup(sender, args);
            case "listgroups" -> handleListGroups(sender);
            case "group" -> handleGroup(sender, args);
            case "search" -> handleSearch(sender, args);
            case "opengui" -> {
                if (sender instanceof Player player) {
                    handleOpenGUI(player, args);
                } else {
                    sender.sendMessage(Component.text("§cThis command can only be used by players."));
                }
            }
            case "cancelphoneinput" -> {
                if (sender instanceof Player player) {
                    guiManager.cancelPhoneInput(player);
                }
            }
            case "cancelnameinput" -> {
                if (sender instanceof Player player) {
                    guiManager.cancelNameInput(player);
                }
            }
            case "chatbot" -> {
                if (sender instanceof Player player) {
                    handleChatbot(player, args);
                } else {
                    sender.sendMessage(Component.text("§cThis command can only be used by players."));
                }
            }
            case "chatbotcancel" -> {
                if (sender instanceof Player player) {
                    if (chatbotManager != null) {
                        chatbotManager.handleChatbotCancelCommand(player);
                    }
                }
            }
            case "releasechat", "releasechattoplayer" -> {
                if (sender instanceof Player player) {
                    handleReleaseChatToPlayer(player, args);
                } else {
                    sender.sendMessage(Component.text("§cThis command can only be used by players."));
                }
            }
            case "npc" -> handleNPCCommand(sender, args);
            default -> sender.sendMessage(Component.text("§eUsage: /overhead <set|remove|cc|rank|phone|player|playernotes|groupnotes|groupphones|send|wand|reload|addgroup|listgroups|group|chatbot|releasechat|npc>"));
        }

        return true;
    }
    
    /**
     * Handle /courage command
     */
    private boolean handleCourageCommand(CommandSender sender, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(Component.text("§eUsage: /courage complete <player> <quest_id> [answer...]"));
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        if (subCommand.equals("complete")) {
            // Check permission
            if (!sender.isOp() && !sender.hasPermission("courage.teacher")) {
                sender.sendMessage(Component.text("§cYou don't have permission to use this command."));
                return true;
            }
            
            handleCourageComplete(sender, args);
        } else {
            sender.sendMessage(Component.text("§eUsage: /courage complete <player> <quest_id> [answer...]"));
        }
        
        return true;
    }
    
    /**
     * Handle /courage complete <player> <quest_id> [answer...]
     */
    private void handleCourageComplete(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("§eUsage: /courage complete <player> <quest_id> [answer...]"));
            return;
        }
        
        String playerName = args[1];
        String questId = args[2];
        
        // Build answer from remaining args
        String answer = null;
        if (args.length > 3) {
            StringBuilder sb = new StringBuilder();
            for (int i = 3; i < args.length; i++) {
                if (i > 3) sb.append(" ");
                sb.append(args[i]);
            }
            answer = sb.toString();
        }
        
        // Find player
        Player target = Bukkit.getPlayer(playerName);
        if (target == null) {
            sender.sendMessage(Component.text("§cPlayer " + playerName + " is not online."));
            return;
        }
        
        // Check if quest exists
        QuestDefinition quest = questManager.getQuest(questId);
        if (quest == null) {
            sender.sendMessage(Component.text("§cQuest '" + questId + "' not found."));
            sender.sendMessage(Component.text("§7Available quests:"));
            for (QuestDefinition q : questManager.getAllQuests()) {
                sender.sendMessage(Component.text("§7  - " + q.getId() + " (" + q.getName() + ")"));
            }
            return;
        }
        
        // Complete the quest
        boolean success = questManager.completeQuest(target, questId, answer);
        
        if (success) {
            sender.sendMessage(Component.text("§aQuest '" + quest.getName() + "' completed for " + playerName + "!"));
            sender.sendMessage(Component.text("§7+" + quest.getCoins() + " ¢¢ awarded."));
            
            // Update HUD
            hudManager.refreshPlayerHUD(target.getUniqueId());
        } else {
            sender.sendMessage(Component.text("§cFailed to complete quest."));
        }
    }
    
    /**
     * Handle /overhead reload
     */
    private void handleReload(CommandSender sender) {
        sender.sendMessage(Component.text("§eReloading overhead data..."));
        
        // Reload main config
        loadMainConfig();
        
        // Reload ranks
        loadRanksConfig();
        
        // Reload player data
        loadData();
        
        // Reload quests
        questManager.reload();
        
        // Reload groups
        groupManager.loadGroups();
        
        // Reload chatbot configurations
        int chatbotCount = 0;
        if (chatbotManager != null) {
            chatbotManager.reload();
            chatbotCount = chatbotManager.getAllChatIds().size();
        }
        
        // Reload NPC event configurations
        int npcEventCount = 0;
        if (npcEventManager != null) {
            npcEventManager.reload();
            npcEventCount = npcEventManager.getEventIds().size();
        }
        
        // Reload shop system
        int shopItemCount = 0;
        if (shopManager != null) {
            shopManager.reload();
            shopItemCount = shopManager.getItemRepository().getAllItems().size();
        }
        
        // Reconfigure managers
        boolean hudEnabled = mainConfig.getBoolean("hud.enabled", true);
        int hudUpdateInterval = mainConfig.getInt("hud.update_interval_ticks", 20);
        String hudTitle = mainConfig.getString("hud.title", "מסע האומץ");
        hudManager.configure(hudEnabled, hudUpdateInterval, hudTitle);
        
        boolean bookEnabled = mainConfig.getBoolean("book.enabled", true);
        int bookSlot = mainConfig.getInt("book.slot", 8);
        bookOfCourage.configure(bookEnabled, bookSlot);
        
        String smpCommand = mainConfig.getString("teleport.smp_command", "mvtp students");
        String spawnCommand = mainConfig.getString("teleport.spawn_command", "mvtp t_hub");
        bookGUIManager.configureTeleport(smpCommand, spawnCommand);
        
        // Refresh HUDs for all players
        for (Player player : Bukkit.getOnlinePlayers()) {
            hudManager.forceUpdateHUD(player);
        }
        
        // Update tab list
        updateTabListForAll();
        
        sender.sendMessage(Component.text("§aOverhead data reloaded successfully!"));
        sender.sendMessage(Component.text("§7- " + storedTexts.size() + " player entries"));
        sender.sendMessage(Component.text("§7- " + rankDefinitions.size() + " rank definitions"));
        sender.sendMessage(Component.text("§7- " + questManager.getAllQuests().size() + " quest definitions"));
        sender.sendMessage(Component.text("§7- " + groupManager.getAllGroupIds().size() + " groups"));
        sender.sendMessage(Component.text("§7- " + chatbotCount + " chatbot configurations"));
        sender.sendMessage(Component.text("§7- " + npcEventCount + " NPC event configurations"));
        sender.sendMessage(Component.text("§7- " + shopItemCount + " shop items"));
    }

    /**
     * Give the wand item to the player.
     */
    private void handleWand(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("§cThis command can only be used by players."));
            return;
        }

        wandManager.giveWand(player);
        sender.sendMessage(Component.text("§aYou received the Overhead Wand! Right-click a player to manage their overhead."));
    }
    
    /**
     * Handle /overhead addgroup "<group_id>" "<description>"
     */
    private void handleAddGroup(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("§eUsage: /overhead addgroup \"<group_id>\" \"<description>\""));
            sender.sendMessage(Component.text("§7Example: /overhead addgroup \"monday_17_30\" \"קבוצה של תמיר בימי שני בשעה 17:30\""));
            return;
        }

        // Parse the arguments - looking for two quoted strings
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            if (i > 1) sb.append(" ");
            sb.append(args[i]);
        }
        String fullText = sb.toString();

        // Extract two quoted strings
        Pattern pattern = Pattern.compile("\"([^\"]*)\"\\s*\"([^\"]*)\"");
        Matcher matcher = pattern.matcher(fullText);

        String groupId;
        String description;

        if (matcher.find()) {
            groupId = matcher.group(1).trim();
            description = matcher.group(2).trim();
        } else {
            // Try without quotes if only two args
            if (args.length == 3) {
                groupId = args[1].replace("\"", "").trim();
                description = args[2].replace("\"", "").trim();
            } else {
                sender.sendMessage(Component.text("§cInvalid format. Use: /overhead addgroup \"<group_id>\" \"<description>\""));
                return;
            }
        }

        if (groupId.isEmpty()) {
            sender.sendMessage(Component.text("§cGroup ID cannot be empty."));
            return;
        }

        if (groupId.equals("0")) {
            sender.sendMessage(Component.text("§cGroup ID '0' is reserved for empty lessons."));
            return;
        }

        if (groupManager.createGroup(groupId, description)) {
            sender.sendMessage(Component.text("§aGroup '" + groupId + "' created successfully!"));
            sender.sendMessage(Component.text("§7Description: " + description));
        } else {
            sender.sendMessage(Component.text("§cGroup '" + groupId + "' already exists."));
        }
    }

    /**
     * Handle /overhead listgroups
     */
    private void handleListGroups(CommandSender sender) {
        List<GroupManager.GroupData> groups = groupManager.getAllGroups();

        if (groups.isEmpty()) {
            sender.sendMessage(Component.text("§7No groups defined. Use /overhead addgroup to create one."));
            return;
        }

        sender.sendMessage(Component.text("§6═══════════ Groups ═══════════"));
        for (GroupManager.GroupData group : groups) {
            sender.sendMessage(Component.text("§e" + group.getGroupId() + " §7(" + group.getPlayerCount() + " players)"));
            if (!group.getDescription().isEmpty()) {
                sender.sendMessage(Component.text("  §7" + group.getDescription()));
            }
        }
        sender.sendMessage(Component.text("§6════════════════════════════"));
    }

    /**
     * Handle /overhead group <group_id> <list|add|remove> [player]
     */
    private void handleGroup(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("§eUsage: /overhead group <group_id> <list|add|remove> [player]"));
            sender.sendMessage(Component.text("§7  /overhead group my_group list - List all players in group"));
            sender.sendMessage(Component.text("§7  /overhead group my_group add Steve - Add Steve to group"));
            sender.sendMessage(Component.text("§7  /overhead group my_group remove Steve - Remove Steve from group"));
            return;
        }

        String groupId = args[1];
        String action = args[2].toLowerCase();

        if (!groupManager.groupExists(groupId)) {
            sender.sendMessage(Component.text("§cGroup '" + groupId + "' does not exist."));
            sender.sendMessage(Component.text("§7Use /overhead listgroups to see available groups."));
            return;
        }

        switch (action) {
            case "list" -> handleGroupList(sender, groupId);
            case "add" -> {
                if (args.length < 4) {
                    sender.sendMessage(Component.text("§eUsage: /overhead group " + groupId + " add <player>"));
                    return;
                }
                handleGroupAdd(sender, groupId, args[3]);
            }
            case "remove" -> {
                if (args.length < 4) {
                    sender.sendMessage(Component.text("§eUsage: /overhead group " + groupId + " remove <player>"));
                    return;
                }
                handleGroupRemove(sender, groupId, args[3]);
            }
            default -> sender.sendMessage(Component.text("§eUsage: /overhead group <group_id> <list|add|remove> [player]"));
        }
    }

    /**
     * List players in a group
     */
    private void handleGroupList(CommandSender sender, String groupId) {
        GroupManager.GroupData group = groupManager.getGroup(groupId).orElse(null);
        if (group == null) {
            sender.sendMessage(Component.text("§cGroup '" + groupId + "' does not exist."));
            return;
        }

        sender.sendMessage(Component.text("§6═══════ Group: " + groupId + " ═══════"));
        if (!group.getDescription().isEmpty()) {
            sender.sendMessage(Component.text("§7" + group.getDescription()));
        }
        sender.sendMessage(Component.text(""));

        if (group.getPlayers().isEmpty()) {
            sender.sendMessage(Component.text("§7No players in this group."));
        } else {
            sender.sendMessage(Component.text("§eMembers (" + group.getPlayerCount() + "):"));
            for (UUID playerId : group.getPlayers()) {
                OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerId);
                String playerName = offlinePlayer.getName() != null ? offlinePlayer.getName() : playerId.toString().substring(0, 8) + "...";
                String overheadName = storedTexts.getOrDefault(playerId, "NEW");
                boolean online = offlinePlayer.isOnline();
                String status = online ? "§a●" : "§c●";
                sender.sendMessage(Component.text("  " + status + " §f" + playerName + " §7(" + overheadName + ")"));
            }
        }
        sender.sendMessage(Component.text("§6════════════════════════════"));
    }

    /**
     * Add player to a group
     */
    private void handleGroupAdd(CommandSender sender, String groupId, String playerName) {
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        UUID targetUUID = target.getUniqueId();

        // Ensure player has an overhead entry
        if (!storedTexts.containsKey(targetUUID)) {
            storedTexts.put(targetUUID, "NEW");
            storedCC.put(targetUUID, 0L);
            storedRanks.put(targetUUID, 0);
            storedQuests.put(targetUUID, new ArrayList<>());
            saveData();
        }

        if (groupManager.addPlayerToGroup(groupId, targetUUID)) {
            sender.sendMessage(Component.text("§aAdded " + playerName + " to group '" + groupId + "'."));
        } else {
            sender.sendMessage(Component.text("§c" + playerName + " is already in group '" + groupId + "'."));
        }
    }

    /**
     * Remove player from a group
     */
    private void handleGroupRemove(CommandSender sender, String groupId, String playerName) {
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        UUID targetUUID = target.getUniqueId();

        if (groupManager.removePlayerFromGroup(groupId, targetUUID)) {
            sender.sendMessage(Component.text("§aRemoved " + playerName + " from group '" + groupId + "'."));
        } else {
            sender.sendMessage(Component.text("§c" + playerName + " is not in group '" + groupId + "'."));
        }
    }

    /**
     * Set custom text for a target player.
     * Usage: /overhead set <player> "text with spaces"
     */
    private void handleSet(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("§eUsage: /overhead set <player> \"<text>\""));
            return;
        }

        String playerName = args[1];

        // Parse the text (everything after the player name, joined and quotes stripped)
        String rawText = parseQuotedText(args, 2);
        if (rawText == null || rawText.isEmpty()) {
            sender.sendMessage(Component.text("§eUsage: /overhead set <player> \"<text>\""));
            return;
        }

        // Get the target player (online or offline)
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        UUID targetUUID = target.getUniqueId();

        // Store the text
        storedTexts.put(targetUUID, rawText);

        // Initialize CC and rank to 0 if not already set
        if (!storedCC.containsKey(targetUUID)) {
            storedCC.put(targetUUID, 0L);
        }
        if (!storedRanks.containsKey(targetUUID)) {
            storedRanks.put(targetUUID, 0);
        }
        if (!storedQuests.containsKey(targetUUID)) {
            storedQuests.put(targetUUID, new ArrayList<>());
        }

        saveData();

        // Update the display entity if it exists (update the text component)
        TextDisplay display = targetDisplays.get(targetUUID);
        if (display != null && display.isValid()) {
            display.text(buildDisplayComponent(targetUUID, rawText));
        }
        
        // Update HUD
        hudManager.refreshPlayerHUD(targetUUID);

        sender.sendMessage(Component.text("§aOverhead text set for " + playerName + " with " + formatCC(storedCC.get(targetUUID)) + " ¢¢."));
    }

    /**
     * Remove stored text for a target player and remove their display entity.
     */
    private void handleRemove(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("§eUsage: /overhead remove <player>"));
            return;
        }

        String playerName = args[1];
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        UUID targetUUID = target.getUniqueId();

        // Remove stored text, CC, rank, quests, and phone
        boolean hadText = storedTexts.remove(targetUUID) != null;
        boolean hadCC = storedCC.remove(targetUUID) != null;
        boolean hadRank = storedRanks.remove(targetUUID) != null;
        boolean hadQuests = storedQuests.remove(targetUUID) != null;
        boolean hadPhone = storedPhones.remove(targetUUID) != null;
        
        if (hadText || hadCC || hadRank || hadQuests || hadPhone) {
            saveData();
        }

        // Remove the display entity
        TextDisplay display = targetDisplays.remove(targetUUID);
        if (display != null && display.isValid()) {
            display.remove();
        }

        // Clear any viewer -> target mappings for this target
        viewerCurrentTarget.entrySet().removeIf(entry -> entry.getValue().equals(targetUUID));

        sender.sendMessage(Component.text("§aOverhead text, CC, rank, and quests removed for " + playerName + "."));
    }

    /**
     * Handle CC (Courage Coins) subcommand.
     * Usage: /overhead cc add <target> <amount>
     */
    private void handleCC(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(Component.text("§eUsage: /overhead cc add <player|selector> <amount>"));
            sender.sendMessage(Component.text("§7Examples:"));
            sender.sendMessage(Component.text("§7  /overhead cc add Steve 100"));
            sender.sendMessage(Component.text("§7  /overhead cc add Steve -50"));
            sender.sendMessage(Component.text("§7  /overhead cc add @a 10"));
            sender.sendMessage(Component.text("§7  /overhead cc add @a[distance=..100] 20"));
            return;
        }

        String action = args[1].toLowerCase();
        if (!action.equals("add")) {
            sender.sendMessage(Component.text("§eUsage: /overhead cc add <player|selector> <amount>"));
            return;
        }

        String targetSelector = args[2];
        String amountStr = args[3];

        // Parse the amount
        long amount;
        try {
            amount = Long.parseLong(amountStr);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("§cInvalid amount: " + amountStr + ". Must be an integer."));
            return;
        }

        // Try to parse as selector first (supports @a, @p, @a[distance=..100], etc.)
        if (targetSelector.startsWith("@")) {
            handleCCWithSelector(sender, targetSelector, amount);
        } else {
            // Single player name (online or offline)
            handleCCForPlayer(sender, targetSelector, amount);
        }
    }
    
    /**
     * Handle Rank subcommand.
     * Usage: /overhead rank add <target> <amount>
     */
    private void handleRank(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(Component.text("§eUsage: /overhead rank add <player|selector> <amount>"));
            sender.sendMessage(Component.text("§7Examples:"));
            sender.sendMessage(Component.text("§7  /overhead rank add Steve 1"));
            sender.sendMessage(Component.text("§7  /overhead rank add Steve -1"));
            sender.sendMessage(Component.text("§7  /overhead rank add @a 1"));
            sender.sendMessage(Component.text("§7  /overhead rank add @a[distance=..100] 1"));
            return;
        }

        String action = args[1].toLowerCase();
        if (!action.equals("add")) {
            sender.sendMessage(Component.text("§eUsage: /overhead rank add <player|selector> <amount>"));
            return;
        }

        String targetSelector = args[2];
        String amountStr = args[3];

        // Parse the amount
        int amount;
        try {
            amount = Integer.parseInt(amountStr);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("§cInvalid amount: " + amountStr + ". Must be an integer."));
            return;
        }

        // Try to parse as selector first
        if (targetSelector.startsWith("@")) {
            handleRankWithSelector(sender, targetSelector, amount);
        } else {
            // Single player name
            handleRankForPlayer(sender, targetSelector, amount);
        }
    }

    /**
     * Handle CC changes with vanilla-like selector (e.g., @a[distance=..100])
     */
    private void handleCCWithSelector(CommandSender sender, String selector, long amount) {
        try {
            Collection<Entity> entities = Bukkit.selectEntities(sender, selector);
            
            if (entities.isEmpty()) {
                sender.sendMessage(Component.text("§cNo players matched the selector: " + selector));
                return;
            }

            int count = 0;
            for (Entity entity : entities) {
                if (entity instanceof Player player) {
                    addCCToPlayer(player.getUniqueId(), player.getName(), amount, true);
                    hudManager.refreshPlayerHUD(player.getUniqueId());
                    count++;
                }
            }

            if (count > 0) {
                saveData();
                String action = amount >= 0 ? "added" : "removed";
                sender.sendMessage(Component.text("§a" + (amount >= 0 ? "+" : "") + amount + " ¢¢ " + action + " for " + count + " player(s)."));
            } else {
                sender.sendMessage(Component.text("§cNo players matched the selector: " + selector));
            }

        } catch (IllegalArgumentException e) {
            sender.sendMessage(Component.text("§cInvalid selector: " + selector));
            sender.sendMessage(Component.text("§7Error: " + e.getMessage()));
        }
    }
    
    /**
     * Handle Rank changes with vanilla-like selector
     */
    private void handleRankWithSelector(CommandSender sender, String selector, int amount) {
        try {
            Collection<Entity> entities = Bukkit.selectEntities(sender, selector);
            
            if (entities.isEmpty()) {
                sender.sendMessage(Component.text("§cNo players matched the selector: " + selector));
                return;
            }

            int count = 0;
            for (Entity entity : entities) {
                if (entity instanceof Player player) {
                    addRankToPlayer(player.getUniqueId(), player.getName(), amount);
                    hudManager.refreshPlayerHUD(player.getUniqueId());
                    count++;
                }
            }

            if (count > 0) {
                saveData();
                String action = amount >= 0 ? "added" : "removed";
                sender.sendMessage(Component.text("§a" + (amount >= 0 ? "+" : "") + amount + " rank " + action + " for " + count + " player(s)."));
            } else {
                sender.sendMessage(Component.text("§cNo players matched the selector: " + selector));
            }

        } catch (IllegalArgumentException e) {
            sender.sendMessage(Component.text("§cInvalid selector: " + selector));
            sender.sendMessage(Component.text("§7Error: " + e.getMessage()));
        }
    }

    /**
     * Handle CC change for a single player (online or offline)
     */
    private void handleCCForPlayer(CommandSender sender, String playerName, long amount) {
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        UUID targetUUID = target.getUniqueId();

        // Check if player already has a record
        boolean hasRecord = storedTexts.containsKey(targetUUID) || storedCC.containsKey(targetUUID);

        if (!hasRecord) {
            // Edge case: Create new entry with name "NEW" and the CC amount
            storedTexts.put(targetUUID, "NEW");
            storedCC.put(targetUUID, Math.max(0, amount)); // Don't go negative for new players
            storedRanks.put(targetUUID, 0);
            storedQuests.put(targetUUID, new ArrayList<>());
            saveData();
            
            // Show title and play sounds if player is online
            Player onlineTarget = Bukkit.getPlayer(targetUUID);
            if (onlineTarget != null && amount > 0) {
                showCoinReceivedTitle(onlineTarget);
                playCoinSoundToNearby(onlineTarget);
                hudManager.refreshPlayerHUD(targetUUID);
            }
            
            sender.sendMessage(Component.text("§aCreated new overhead for " + playerName + " with name \"NEW\" and " + formatCC(storedCC.get(targetUUID)) + " ¢¢."));
        } else {
            // Existing player - add/subtract CC
            addCCToPlayer(targetUUID, playerName, amount, true);
            saveData();
            long newCC = storedCC.getOrDefault(targetUUID, 0L);
            String action = amount >= 0 ? "Added" : "Removed";
            sender.sendMessage(Component.text("§a" + action + " " + Math.abs(amount) + " ¢¢ for " + playerName + ". New total: " + formatCC(newCC) + " ¢¢."));
            hudManager.refreshPlayerHUD(targetUUID);
        }
    }
    
    /**
     * Handle Rank change for a single player
     */
    private void handleRankForPlayer(CommandSender sender, String playerName, int amount) {
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        UUID targetUUID = target.getUniqueId();

        // Check if player already has a record
        boolean hasRecord = storedTexts.containsKey(targetUUID);

        if (!hasRecord) {
            // Create new entry
            storedTexts.put(targetUUID, "NEW");
            storedCC.put(targetUUID, 0L);
            storedRanks.put(targetUUID, Math.max(0, Math.min(amount, getMaxRank())));
            storedQuests.put(targetUUID, new ArrayList<>());
            saveData();
            
            int newRank = storedRanks.get(targetUUID);
            RankDefinition rankDef = getRankDefinition(newRank);
            sender.sendMessage(Component.text("§aCreated new overhead for " + playerName + " with rank " + newRank + " (" + rankDef.name + ")."));
            hudManager.refreshPlayerHUD(targetUUID);
        } else {
            // Existing player - add/subtract rank
            addRankToPlayer(targetUUID, playerName, amount);
            saveData();
            
            int newRank = storedRanks.getOrDefault(targetUUID, 0);
            RankDefinition rankDef = getRankDefinition(newRank);
            String action = amount >= 0 ? "Added" : "Removed";
            sender.sendMessage(Component.text("§a" + action + " " + Math.abs(amount) + " rank for " + playerName + ". New rank: " + newRank + " (" + rankDef.name + ")."));
            hudManager.refreshPlayerHUD(targetUUID);
        }
    }
    
    /**
     * Handle Phone subcommand.
     * Usage: /overhead phone <player> "<phone_number>"
     */
    private void handlePhone(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("§eUsage: /overhead phone <player> \"<phone_number>\""));
            sender.sendMessage(Component.text("§7Example: /overhead phone Steve \"0501234567\""));
            return;
        }

        String playerName = args[1];
        String phone = parseQuotedText(args, 2);
        
        if (phone == null || phone.isEmpty()) {
            sender.sendMessage(Component.text("§cPhone number cannot be empty."));
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        UUID targetUUID = target.getUniqueId();

        // Check if player has a record
        if (!storedTexts.containsKey(targetUUID)) {
            // Create new entry
            storedTexts.put(targetUUID, "NEW");
            storedCC.put(targetUUID, 0L);
            storedRanks.put(targetUUID, 0);
            storedQuests.put(targetUUID, new ArrayList<>());
        }

        // Store phone number
        storedPhones.put(targetUUID, phone);
        saveData();

        sender.sendMessage(Component.text("§aPhone number set for " + playerName + ": " + phone));
    }
    
    /**
     * Handle Player subcommand.
     * Usage: /overhead player info|set|verify <player> [field] [value]
     */
    private void handlePlayer(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("§eUsage: /overhead player <info|set|verify> <player> [field] [value]"));
            sender.sendMessage(Component.text("§7Examples:"));
            sender.sendMessage(Component.text("§7  /overhead player info Steve"));
            sender.sendMessage(Component.text("§7  /overhead player set Steve email \"parent@email.com\""));
            sender.sendMessage(Component.text("§7  /overhead player verify Steve"));
            return;
        }

        String action = args[1].toLowerCase();
        String playerName = args[2];

        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        UUID targetUUID = target.getUniqueId();

        switch (action) {
            case "info" -> handlePlayerInfo(sender, playerName, targetUUID);
            case "set" -> handlePlayerSet(sender, args, playerName, targetUUID);
            case "verify" -> handlePlayerVerify(sender, playerName, targetUUID);
            default -> sender.sendMessage(Component.text("§eUsage: /overhead player <info|set|verify> <player> [field] [value]"));
        }
    }
    
    /**
     * Display all player info.
     * /overhead player info <player>
     */
    private void handlePlayerInfo(CommandSender sender, String playerName, UUID uuid) {
        // Check if player has a record
        if (!storedTexts.containsKey(uuid)) {
            sender.sendMessage(Component.text("§cPlayer " + playerName + " does not have an overhead entry."));
            return;
        }

        String overheadName = storedTexts.getOrDefault(uuid, "NEW");
        String email = storedEmails.getOrDefault(uuid, "לא מוגדר");
        String phone = storedPhones.getOrDefault(uuid, "לא מוגדר");
        String birthdate = storedBirthdates.getOrDefault(uuid, "לא מוגדר");
        String clientStatus = storedClientStatus.getOrDefault(uuid, "lead");
        boolean verified = storedVerified.getOrDefault(uuid, false);
        long cc = storedCC.getOrDefault(uuid, 0L);
        int rank = storedRanks.getOrDefault(uuid, 0);
        String notes = storedNotes.getOrDefault(uuid, "אין");
        
        // Get parent-configurable fields
        List<String> crucialCategories = getCrucialCategories(uuid);
        List<String> criticalAnxieties = getCriticalAnxieties(uuid);
        List<String> favoriteStuff = getFavoriteStuff(uuid);
        String mainDifficulties = getMainDifficulties(uuid);
        List<String> mainValues = getMainValues(uuid);
        String selfTalkSentence = getSelfTalkSentence(uuid);

        sender.sendMessage(Component.text(""));
        sender.sendMessage(Component.text("§6━━━ מידע על " + playerName + " ━━━"));
        sender.sendMessage(Component.text("§7UUID: §f" + uuid.toString()));
        sender.sendMessage(Component.text("§7שם תצוגה: §f" + overheadName));
        sender.sendMessage(Component.text("§7אימייל: §f" + email));
        sender.sendMessage(Component.text("§7טלפון: §f" + phone));
        sender.sendMessage(Component.text("§7תאריך לידה: §f" + birthdate));
        sender.sendMessage(Component.text("§7סטטוס: §f" + clientStatus));
        sender.sendMessage(Component.text("§7מאומת: §f" + (verified ? "§aכן" : "§cלא")));
        sender.sendMessage(Component.text("§7CC: §f" + formatCC(cc)));
        sender.sendMessage(Component.text("§7דרגה: §f" + rank));
        sender.sendMessage(Component.text("§7הערות: §f" + notes));
        sender.sendMessage(Component.text("§6━━━ נתוני הורה ━━━"));
        sender.sendMessage(Component.text("§7קטגוריות לשיפור: §f" + (crucialCategories.isEmpty() ? "לא מוגדר" : String.join(", ", crucialCategories))));
        sender.sendMessage(Component.text("§7חרדות להימנע: §f" + (criticalAnxieties.isEmpty() ? "לא מוגדר" : String.join(", ", criticalAnxieties))));
        sender.sendMessage(Component.text("§7דברים אהובים: §f" + (favoriteStuff.isEmpty() ? "לא מוגדר" : String.join(", ", favoriteStuff))));
        sender.sendMessage(Component.text("§7קשיים עיקריים: §f" + (mainDifficulties != null ? mainDifficulties : "לא מוגדר")));
        sender.sendMessage(Component.text("§7ערכים ליישום: §f" + (mainValues.isEmpty() ? "לא מוגדר" : String.join(", ", mainValues))));
        sender.sendMessage(Component.text("§7משפט עידוד עצמי: §f" + (selfTalkSentence != null ? selfTalkSentence : "לא מוגדר")));
        sender.sendMessage(Component.text("§6━━━━━━━━━━━━━━━━━━━━━━━━━━"));
    }
    
    /**
     * Set a player field.
     * /overhead player set <player> <field> <value>
     */
    private void handlePlayerSet(CommandSender sender, String[] args, String playerName, UUID uuid) {
        if (args.length < 5) {
            sender.sendMessage(Component.text("§eUsage: /overhead player set <player> <field> <value>"));
            sender.sendMessage(Component.text("§7Basic fields: email, birthdate, client_status, verified, phone, notes"));
            sender.sendMessage(Component.text("§7Parent fields: crucial_categories, anxiety_to_avoid, favorite_stuff, main_difficulties, main_values, self_talk_sentence"));
            sender.sendMessage(Component.text("§7Lists use comma-separated values: \"value1,value2,value3\""));
            return;
        }

        String field = args[3].toLowerCase();
        String value = parseQuotedText(args, 4);

        if (value == null || value.isEmpty()) {
            sender.sendMessage(Component.text("§cValue cannot be empty."));
            return;
        }

        // Check if player has a record, create if not
        if (!storedTexts.containsKey(uuid)) {
            storedTexts.put(uuid, "NEW");
            storedCC.put(uuid, 0L);
            storedRanks.put(uuid, 0);
            storedQuests.put(uuid, new ArrayList<>());
            storedClientStatus.put(uuid, "lead");
            storedVerified.put(uuid, false);
        }

        switch (field) {
            case "email" -> {
                storedEmails.put(uuid, value);
                saveData();
                sender.sendMessage(Component.text("§a✓ עודכן email ל-" + value + " עבור " + playerName));
            }
            case "birthdate" -> {
                storedBirthdates.put(uuid, value);
                saveData();
                sender.sendMessage(Component.text("§a✓ עודכן birthdate ל-" + value + " עבור " + playerName));
            }
            case "client_status" -> {
                // Validate client_status
                if (!value.equals("lead") && !value.equals("client") && !value.equals("past-client")) {
                    sender.sendMessage(Component.text("§cInvalid client_status. Must be: lead, client, or past-client"));
                    return;
                }
                storedClientStatus.put(uuid, value);
                saveData();
                sender.sendMessage(Component.text("§a✓ עודכן client_status ל-" + value + " עבור " + playerName));
            }
            case "verified" -> {
                boolean verifiedValue = value.equalsIgnoreCase("true") || value.equals("1");
                storedVerified.put(uuid, verifiedValue);
                saveData();
                sender.sendMessage(Component.text("§a✓ עודכן verified ל-" + verifiedValue + " עבור " + playerName));
            }
            case "phone" -> {
                storedPhones.put(uuid, value);
                saveData();
                sender.sendMessage(Component.text("§a✓ עודכן phone ל-" + value + " עבור " + playerName));
            }
            case "notes" -> {
                storedNotes.put(uuid, value);
                saveData();
                sender.sendMessage(Component.text("§a✓ עודכנו notes עבור " + playerName));
            }
            // Parent-configurable fields (list fields)
            case "crucial_categories" -> {
                List<String> categories = parseCommaSeparatedList(value);
                setCrucialCategories(uuid, categories);
                sender.sendMessage(Component.text("§a✓ עודכנו קטגוריות לשיפור עבור " + playerName));
            }
            case "anxiety_to_avoid" -> {
                List<String> anxieties = parseCommaSeparatedList(value);
                setCriticalAnxieties(uuid, anxieties);
                sender.sendMessage(Component.text("§a✓ עודכנו חרדות להימנע עבור " + playerName));
            }
            case "favorite_stuff" -> {
                List<String> favorites = parseCommaSeparatedList(value);
                setFavoriteStuff(uuid, favorites);
                sender.sendMessage(Component.text("§a✓ עודכנו דברים אהובים עבור " + playerName));
            }
            case "main_difficulties" -> {
                setMainDifficulties(uuid, value);
                sender.sendMessage(Component.text("§a✓ עודכנו קשיים עיקריים עבור " + playerName));
            }
            case "main_values" -> {
                List<String> values = parseCommaSeparatedList(value);
                setMainValues(uuid, values);
                sender.sendMessage(Component.text("§a✓ עודכנו ערכים ליישום עבור " + playerName));
            }
            case "self_talk_sentence" -> {
                setSelfTalkSentence(uuid, value);
                sender.sendMessage(Component.text("§a✓ עודכן משפט עידוד עצמי עבור " + playerName));
            }
            default -> sender.sendMessage(Component.text("§cUnknown field: " + field + ". Use /overhead player set for field list."));
        }
    }
    
    /**
     * Parse a comma-separated string into a list.
     */
    private List<String> parseCommaSeparatedList(String value) {
        List<String> result = new ArrayList<>();
        if (value != null && !value.isEmpty()) {
            for (String part : value.split(",")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    result.add(trimmed);
                }
            }
        }
        return result;
    }
    
    /**
     * Verify a player (shortcut for setting verified=true).
     * /overhead player verify <player>
     */
    private void handlePlayerVerify(CommandSender sender, String playerName, UUID uuid) {
        // Check if player has a record, create if not
        if (!storedTexts.containsKey(uuid)) {
            storedTexts.put(uuid, "NEW");
            storedCC.put(uuid, 0L);
            storedRanks.put(uuid, 0);
            storedQuests.put(uuid, new ArrayList<>());
            storedClientStatus.put(uuid, "lead");
        }

        // Check if already verified
        if (storedVerified.getOrDefault(uuid, false)) {
            sender.sendMessage(Component.text("§eהשחקן " + playerName + " כבר מאומת."));
            return;
        }

        // Set verified to true
        storedVerified.put(uuid, true);
        saveData();

        // Send success message to admin
        sender.sendMessage(Component.text("§a✓ השחקן " + playerName + " אושר בהצלחה!"));

        // If player is online, complete verification flow (teleport, notify, etc.)
        Player onlinePlayer = Bukkit.getPlayer(uuid);
        if (onlinePlayer != null) {
            if (verificationManager != null) {
                // Use VerificationManager for full verification completion
                verificationManager.completeVerification(onlinePlayer);
            } else {
                // Fallback if VerificationManager is not initialized
                onlinePlayer.sendMessage(Component.text(""));
                onlinePlayer.sendMessage(Component.text("§a━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
                onlinePlayer.sendMessage(Component.text("§a✓ אושרת בהצלחה!"));
                onlinePlayer.sendMessage(Component.text("§fברוך הבא ל-Future Academy, §6" + playerName + "§f!"));
                onlinePlayer.sendMessage(Component.text("§a━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"));
                onlinePlayer.playSound(onlinePlayer.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
            }
        }
    }
    
    /**
     * Handle PlayerNotes subcommand.
     * Usage: /overhead playerNotes <player> set|view "<notes>"
     */
    private void handlePlayerNotes(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("§eUsage: /overhead playerNotes <player> set|view \"<notes>\""));
            sender.sendMessage(Component.text("§7Example: /overhead playerNotes Steve set \"Needs extra attention\""));
            return;
        }

        String playerName = args[1];
        String action = args[2].toLowerCase();

        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        UUID targetUUID = target.getUniqueId();

        // Check if player has a record
        if (!storedTexts.containsKey(targetUUID)) {
            sender.sendMessage(Component.text("§cPlayer " + playerName + " does not have an overhead entry."));
            return;
        }

        String overheadName = storedTexts.getOrDefault(targetUUID, "NEW");

        switch (action) {
            case "view" -> {
                String notes = storedNotes.get(targetUUID);
                sender.sendMessage(Component.text(""));
                sender.sendMessage(Component.text("§e═══════ הערות: " + overheadName + " (" + playerName + ") ═══════"));
                if (notes == null || notes.isEmpty()) {
                    sender.sendMessage(Component.text("§7אין הערות עבור שחקן זה."));
                } else {
                    sender.sendMessage(Component.text("§f" + notes));
                }
                sender.sendMessage(Component.text("§e═══════════════════════════════════════════"));
            }
            case "set" -> {
                if (args.length < 4) {
                    sender.sendMessage(Component.text("§cMissing notes text. Usage: /overhead playerNotes <player> set \"<notes>\""));
                    return;
                }
                String notes = parseQuotedText(args, 3);
                if (notes == null || notes.isEmpty()) {
                    // If empty notes provided, remove the notes entry
                    storedNotes.remove(targetUUID);
                    saveData();
                    sender.sendMessage(Component.text("§aהערות נמחקו עבור " + playerName + "."));
                } else {
                    storedNotes.put(targetUUID, notes);
                    saveData();
                    sender.sendMessage(Component.text("§aהערות עודכנו עבור " + playerName + ": " + notes));
                }
            }
            default -> {
                sender.sendMessage(Component.text("§cInvalid action. Use 'set' or 'view'."));
                sender.sendMessage(Component.text("§eUsage: /overhead playerNotes <player> set|view \"<notes>\""));
            }
        }
    }
    
    /**
     * Handle OpenGUI subcommand.
     * Usage: /overhead opengui <player>
     * Opens the player management GUI for the specified player (works with offline players).
     */
    private void handleOpenGUI(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(Component.text("§eUsage: /overhead opengui <player>"));
            return;
        }
        
        String playerName = args[1];
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        
        // Check if player has ever played
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            player.sendMessage(Component.text("§cPlayer " + playerName + " has never played on this server."));
            return;
        }
        
        UUID targetUUID = target.getUniqueId();
        
        // Check if we have any data for this player
        if (!storedTexts.containsKey(targetUUID) && !storedPhones.containsKey(targetUUID)) {
            player.sendMessage(Component.text("§cNo data found for player " + playerName + "."));
            return;
        }
        
        // Open the GUI using UUID (works for both online and offline players)
        guiManager.openPlayerDetailsGUI(player, targetUUID);
    }
    
    /**
     * Handle Search subcommand.
     * Usage: /overhead search phone "0500000000"
     * Lists all players with matching phone and provides clickable "ניהול" link.
     */
    private void handleSearch(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("§eUsage: /overhead search phone \"<phone_number>\""));
            sender.sendMessage(Component.text("§7Example: /overhead search phone \"0501234567\""));
            return;
        }
        
        String searchType = args[1].toLowerCase();
        
        if (!searchType.equals("phone")) {
            sender.sendMessage(Component.text("§cOnly 'phone' search is supported currently."));
            sender.sendMessage(Component.text("§eUsage: /overhead search phone \"<phone_number>\""));
            return;
        }
        
        // Parse the search value (could be quoted)
        String searchValue = parseQuotedText(args, 2);
        if (searchValue == null || searchValue.isEmpty()) {
            searchValue = args[2];
        }
        
        // Normalize search value - keep only digits
        String normalizedSearch = searchValue.replaceAll("[^0-9]", "");
        
        sender.sendMessage(Component.empty());
        sender.sendMessage(Component.text("§e═══════ חיפוש: טלפון " + searchValue + " ═══════"));
        
        // Search through all stored phones
        List<UUID> matchingPlayers = new ArrayList<>();
        for (Map.Entry<UUID, String> entry : storedPhones.entrySet()) {
            String storedPhone = entry.getValue().replaceAll("[^0-9]", "");
            if (storedPhone.contains(normalizedSearch) || normalizedSearch.contains(storedPhone)) {
                matchingPlayers.add(entry.getKey());
            }
        }
        
        if (matchingPlayers.isEmpty()) {
            sender.sendMessage(Component.text("§7לא נמצאו שחקנים עם הטלפון הזה."));
        } else {
            sender.sendMessage(Component.text("§aנמצאו " + matchingPlayers.size() + " תוצאות:"));
            sender.sendMessage(Component.empty());
            
            for (UUID playerId : matchingPlayers) {
                OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerId);
                String playerName = offlinePlayer.getName() != null ? offlinePlayer.getName() : playerId.toString().substring(0, 8) + "...";
                String overheadName = storedTexts.getOrDefault(playerId, "NEW");
                String phone = storedPhones.get(playerId);
                boolean online = offlinePlayer.isOnline();
                String status = online ? "§a●" : "§c●";
                
                // Build clickable message
                if (sender instanceof Player player) {
                    net.md_5.bungee.api.chat.TextComponent nameComponent = 
                        new net.md_5.bungee.api.chat.TextComponent(status + " " + playerName + " §7(" + overheadName + ") §8| §fטלפון: §a" + phone + " ");
                    
                    net.md_5.bungee.api.chat.TextComponent manageComponent = 
                        new net.md_5.bungee.api.chat.TextComponent("§e[ניהול]");
                    manageComponent.setClickEvent(new net.md_5.bungee.api.chat.ClickEvent(
                        net.md_5.bungee.api.chat.ClickEvent.Action.RUN_COMMAND,
                        "/overhead opengui " + playerName
                    ));
                    manageComponent.setHoverEvent(new net.md_5.bungee.api.chat.HoverEvent(
                        net.md_5.bungee.api.chat.HoverEvent.Action.SHOW_TEXT,
                        new net.md_5.bungee.api.chat.ComponentBuilder("לחץ לפתיחת תפריט ניהול").create()
                    ));
                    
                    player.spigot().sendMessage(nameComponent, manageComponent);
                } else {
                    sender.sendMessage(Component.text(status + " " + playerName + " §7(" + overheadName + ") §8| §fטלפון: §a" + phone));
                }
            }
        }
        
        sender.sendMessage(Component.empty());
        sender.sendMessage(Component.text("§e═══════════════════════════════════════════"));
    }
    
    /**
     * Handle GroupNotes subcommand.
     * Usage: /overhead groupNotes <group_id>
     * Lists all players' overhead names, usernames, and their notes for the group.
     */
    private void handleGroupNotes(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("§eUsage: /overhead groupNotes <group_id>"));
            return;
        }

        String groupId = args[1];
        GroupManager.GroupData group = groupManager.getGroup(groupId).orElse(null);
        
        if (group == null) {
            sender.sendMessage(Component.text("§cGroup not found: " + groupId));
            return;
        }

        sender.sendMessage(Component.text(""));
        sender.sendMessage(Component.text("§e═══════ הערות קבוצה: " + groupId + " ═══════"));
        
        if (group.getPlayers().isEmpty()) {
            sender.sendMessage(Component.text("§7הקבוצה ריקה."));
        } else {
            for (UUID playerId : group.getPlayers()) {
                OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerId);
                String playerName = offlinePlayer.getName() != null ? offlinePlayer.getName() : playerId.toString().substring(0, 8) + "...";
                String overheadName = storedTexts.getOrDefault(playerId, "NEW");
                String notes = storedNotes.getOrDefault(playerId, "");
                boolean online = offlinePlayer.isOnline();
                String status = online ? "§a●" : "§c●";
                
                sender.sendMessage(Component.text(status + " §f" + playerName + " §7(" + overheadName + ")"));
                if (!notes.isEmpty()) {
                    sender.sendMessage(Component.text("  §e הערות: §f" + notes));
                } else {
                    sender.sendMessage(Component.text("  §7אין הערות"));
                }
            }
        }
        
        sender.sendMessage(Component.text("§e═══════════════════════════════════════════"));
    }
    
    /**
     * Handle GroupPhones subcommand.
     * Usage: /overhead groupPhones <group_id>
     * Lists all players' names and phone numbers for the group.
     */
    private void handleGroupPhones(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("§eUsage: /overhead groupPhones <group_id>"));
            return;
        }

        String groupId = args[1];
        GroupManager.GroupData group = groupManager.getGroup(groupId).orElse(null);
        
        if (group == null) {
            sender.sendMessage(Component.text("§cGroup not found: " + groupId));
            return;
        }

        sender.sendMessage(Component.text(""));
        sender.sendMessage(Component.text("§e═══════ טלפונים קבוצה: " + groupId + " ═══════"));
        
        if (group.getPlayers().isEmpty()) {
            sender.sendMessage(Component.text("§7הקבוצה ריקה."));
        } else {
            for (UUID playerId : group.getPlayers()) {
                OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerId);
                String playerName = offlinePlayer.getName() != null ? offlinePlayer.getName() : playerId.toString().substring(0, 8) + "...";
                String overheadName = storedTexts.getOrDefault(playerId, "NEW");
                String phone = storedPhones.getOrDefault(playerId, "");
                boolean online = offlinePlayer.isOnline();
                String status = online ? "§a●" : "§c●";
                
                sender.sendMessage(Component.text(status + " §f" + playerName + " §7(" + overheadName + ")"));
                if (!phone.isEmpty()) {
                    sender.sendMessage(Component.text("  §e טלפון: §f" + phone));
                } else {
                    sender.sendMessage(Component.text("  §7אין טלפון"));
                }
            }
        }
        
        sender.sendMessage(Component.text("§e═══════════════════════════════════════════"));
    }
    
    /**
     * Handle Send subcommand - sends webhook with player data.
     * Supports selectors: @s (executing player), @a (all players), @a[distance=..100] etc.
     * Usage: /overhead send <player|@s|@a[...]> "<function_name>" ["<note>"]
     * Note is optional - defaults to "empty" if not provided.
     */
    private void handleSend(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("§eUsage: /overhead send <player|@s|@a[...]> \"<function_name>\" [\"<note>\"]"));
            sender.sendMessage(Component.text("§7Example: /overhead send @s \"reward\" \"completed quest\""));
            sender.sendMessage(Component.text("§7Example: /overhead send @a \"test\" §7(note defaults to 'empty')"));
            return;
        }

        String targetSelector = args[1];
        
        // Parse function_name and optional note from remaining args
        StringBuilder sb = new StringBuilder();
        for (int i = 2; i < args.length; i++) {
            if (i > 2) sb.append(" ");
            sb.append(args[i]);
        }
        String fullText = sb.toString();
        
        String functionName;
        String note;
        
        // Try to match two quoted strings first (function_name and note)
        Pattern twoQuotesPattern = Pattern.compile("\"([^\"]*)\"\\s*\"([^\"]*)\"");
        Matcher twoQuotesMatcher = twoQuotesPattern.matcher(fullText);
        
        if (twoQuotesMatcher.find()) {
            functionName = twoQuotesMatcher.group(1);
            note = twoQuotesMatcher.group(2);
            // If note is empty string, set to "empty"
            if (note.isEmpty()) {
                note = "empty";
            }
        } else {
            // Try to match single quoted string (function_name only, note defaults to "empty")
            Pattern oneQuotePattern = Pattern.compile("\"([^\"]*)\"");
            Matcher oneQuoteMatcher = oneQuotePattern.matcher(fullText);
            
            if (oneQuoteMatcher.find()) {
                functionName = oneQuoteMatcher.group(1);
                note = "empty"; // Default note
            } else {
                sender.sendMessage(Component.text("§cInvalid format. Use: /overhead send <player|@s|@a[...]> \"<function_name>\" [\"<note>\"]"));
                return;
            }
        }
        
        // Resolve target players from selector or player name
        List<Player> targetPlayers = new ArrayList<>();
        
        if (targetSelector.startsWith("@")) {
            // It's a selector - resolve it
            try {
                List<Entity> entities = Bukkit.selectEntities(sender, targetSelector);
                for (Entity entity : entities) {
                    if (entity instanceof Player player) {
                        targetPlayers.add(player);
                    }
                }
                
                if (targetPlayers.isEmpty()) {
                    sender.sendMessage(Component.text("§cNo players matched selector: " + targetSelector));
                    return;
                }
            } catch (IllegalArgumentException e) {
                sender.sendMessage(Component.text("§cInvalid selector: " + targetSelector));
                sender.sendMessage(Component.text("§7Error: " + e.getMessage()));
                return;
            }
        } else {
            // It's a player name
            Player target = Bukkit.getPlayer(targetSelector);
            if (target == null) {
                // Try offline player for data lookup
                OfflinePlayer offlineTarget = Bukkit.getOfflinePlayer(targetSelector);
                UUID targetUUID = offlineTarget.getUniqueId();
                
                String overheadName = storedTexts.getOrDefault(targetUUID, "NEW");
                String phone = storedPhones.getOrDefault(targetUUID, "");
                
                if (phone.isEmpty()) {
                    sender.sendMessage(Component.text("§cPlayer " + targetSelector + " does not have a phone number set."));
                    sender.sendMessage(Component.text("§7Use: /overhead phone " + targetSelector + " \"<phone_number>\""));
                    return;
                }
                
                // Send webhook for offline player
                sender.sendMessage(Component.text("§7Sending webhook..."));
                sendWebhookForPlayer(sender, targetUUID, targetSelector, overheadName, phone, functionName, note);
                return;
            }
            targetPlayers.add(target);
        }
        
        // Send webhook for each matched player
        int successCount = 0;
        int skipCount = 0;
        
        for (Player target : targetPlayers) {
            UUID targetUUID = target.getUniqueId();
            String playerName = target.getName();
            String overheadName = storedTexts.getOrDefault(targetUUID, "NEW");
            String phone = storedPhones.getOrDefault(targetUUID, "");
            
            if (phone.isEmpty()) {
                skipCount++;
                continue;
            }
            
            sendWebhookForPlayer(sender, targetUUID, playerName, overheadName, phone, functionName, note);
            successCount++;
        }
        
        if (targetPlayers.size() == 1 && successCount == 1) {
            sender.sendMessage(Component.text("§7Sending webhook..."));
        } else if (targetPlayers.size() > 1) {
            sender.sendMessage(Component.text("§7Sending webhooks for " + successCount + " players..." + 
                (skipCount > 0 ? " (skipped " + skipCount + " without phone)" : "")));
        } else if (skipCount > 0 && successCount == 0) {
            sender.sendMessage(Component.text("§cNo players have phone numbers set. Skipped " + skipCount + " players."));
        }
    }
    
    /**
     * Send webhook for a single player (helper method for handleSend).
     */
    private void sendWebhookForPlayer(CommandSender sender, UUID playerUuid, String playerName, 
                                      String overheadName, String phone, 
                                      String functionName, String note) {
        // Get parent-configurable fields
        List<String> crucialCategories = getCrucialCategories(playerUuid);
        List<String> criticalAnxieties = getCriticalAnxieties(playerUuid);
        List<String> favoriteStuff = getFavoriteStuff(playerUuid);
        String mainDifficulties = getMainDifficulties(playerUuid);
        List<String> mainValues = getMainValues(playerUuid);
        String selfTalkSentence = getSelfTalkSentence(playerUuid);
        
        // Build JSON payload with parent-configurable fields
        StringBuilder jsonBuilder = new StringBuilder();
        jsonBuilder.append("{");
        jsonBuilder.append("\"uuid\":\"").append(playerUuid.toString()).append("\",");
        jsonBuilder.append("\"username\":\"").append(escapeJson(playerName)).append("\",");
        jsonBuilder.append("\"overhead_name\":\"").append(escapeJson(overheadName)).append("\",");
        jsonBuilder.append("\"phone\":\"").append(escapeJson(phone)).append("\",");
        jsonBuilder.append("\"function_name\":\"").append(escapeJson(functionName)).append("\",");
        jsonBuilder.append("\"note\":\"").append(escapeJson(note)).append("\",");
        
        // Parent-configurable fields
        jsonBuilder.append("\"crucial_categories\":\"").append(escapeJson(String.join(",", crucialCategories))).append("\",");
        jsonBuilder.append("\"anxiety_to_avoid\":\"").append(escapeJson(String.join(",", criticalAnxieties))).append("\",");
        jsonBuilder.append("\"favorite_stuff\":\"").append(escapeJson(String.join(",", favoriteStuff))).append("\",");
        jsonBuilder.append("\"main_difficulties\":\"").append(escapeJson(mainDifficulties != null ? mainDifficulties : "")).append("\",");
        jsonBuilder.append("\"main_values\":\"").append(escapeJson(String.join(",", mainValues))).append("\",");
        jsonBuilder.append("\"self_talk_sentence\":\"").append(escapeJson(selfTalkSentence != null ? selfTalkSentence : "")).append("\"");
        
        jsonBuilder.append("}");
        String jsonPayload = jsonBuilder.toString();

        // Send async HTTP request
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(WEBHOOK_URL))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
            .timeout(Duration.ofSeconds(10))
            .build();

        // Run async to not block the main thread
        CompletableFuture<HttpResponse<String>> future = httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        
        future.thenAccept(response -> {
            // Schedule response handling on main thread
            Bukkit.getScheduler().runTask(this, () -> {
                if (response.statusCode() == 200) {
                    sender.sendMessage(Component.text("§aהבקשת שרת נשלחה עבור " + playerName + "!"));
                } else {
                    sender.sendMessage(Component.text("§cWebhook failed for " + playerName + " with status: " + response.statusCode()));
                }
            });
        }).exceptionally(ex -> {
            // Schedule error handling on main thread
            Bukkit.getScheduler().runTask(this, () -> {
                sender.sendMessage(Component.text("§cWebhook error for " + playerName + ": " + ex.getMessage()));
            });
            return null;
        });
    }
    
    /**
     * Escape special characters for JSON string.
     */
    private String escapeJson(String str) {
        if (str == null) return "";
        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }

    /**
     * Add CC (Courage Coins) to a player (can be negative to subtract)
     * @param showEffects if true, shows title and plays sound for positive amounts
     */
    public void addCCToPlayer(UUID uuid, String playerName, long amount, boolean showEffects) {
        // If player doesn't have CC record but has text, initialize to 0
        if (!storedCC.containsKey(uuid) && storedTexts.containsKey(uuid)) {
            storedCC.put(uuid, 0L);
        }

        // If player doesn't have any record, create with "NEW" name
        if (!storedTexts.containsKey(uuid)) {
            storedTexts.put(uuid, "NEW");
            storedCC.put(uuid, Math.max(0, amount));
            storedRanks.put(uuid, 0);
            storedQuests.put(uuid, new ArrayList<>());
        } else {
            // Add CC (don't go below 0)
            long currentCC = storedCC.getOrDefault(uuid, 0L);
            long newCC = Math.max(0, currentCC + amount);
            storedCC.put(uuid, newCC);
        }

        // Update display if exists
        updateDisplayText(uuid);
        
        // Show title and play sounds if player is online and amount is positive
        if (showEffects && amount > 0) {
            Player onlineTarget = Bukkit.getPlayer(uuid);
            if (onlineTarget != null) {
                showCoinReceivedTitle(onlineTarget);
                playCoinSoundToNearby(onlineTarget);
            }
        }
        
        // Show title and play bad sound if player is online and amount is negative (spent coins)
        if (showEffects && amount < 0) {
            Player onlineTarget = Bukkit.getPlayer(uuid);
            if (onlineTarget != null) {
                showCoinSpentTitle(onlineTarget);
                playBadSoundToPlayer(onlineTarget);
            }
        }
    }
    
    /**
     * Add Rank to a player (can be negative to subtract)
     */
    public void addRankToPlayer(UUID uuid, String playerName, int amount) {
        // Initialize if needed
        if (!storedRanks.containsKey(uuid)) {
            if (!storedTexts.containsKey(uuid)) {
                storedTexts.put(uuid, "NEW");
                storedCC.put(uuid, 0L);
                storedQuests.put(uuid, new ArrayList<>());
            }
            storedRanks.put(uuid, 0);
        }

        // Add rank (clamp to valid range)
        int currentRank = storedRanks.getOrDefault(uuid, 0);
        int newRank = Math.max(0, Math.min(currentRank + amount, getMaxRank()));
        storedRanks.put(uuid, newRank);

        // Update display if exists
        updateDisplayText(uuid);
    }
    
    /**
     * Add a completed quest instance to a player's list.
     */
    public void addCompletedQuest(UUID uuid, String questInstanceId) {
        if (!storedQuests.containsKey(uuid)) {
            storedQuests.put(uuid, new ArrayList<>());
        }
        storedQuests.get(uuid).add(questInstanceId);
        saveData();
    }
    
    /**
     * Get a player's completed quest instance IDs.
     */
    public List<String> getCompletedQuests(UUID uuid) {
        return storedQuests.getOrDefault(uuid, new ArrayList<>());
    }
    
    /**
     * Update the display text for a player.
     */
    private void updateDisplayText(UUID uuid) {
        TextDisplay display = targetDisplays.get(uuid);
        if (display != null && display.isValid()) {
            String rawText = storedTexts.get(uuid);
            if (rawText != null) {
                display.text(buildDisplayComponent(uuid, rawText));
            }
        }
    }

    /**
     * Format CC (Courage Coins) amount to a readable string.
     * 0-999 as raw numbers
     * 1,000-999,999 as X.X אלף
     * 1,000,000+ as X.X מיליון
     * 1,000,000,000+ as X.X מיליארד
     */
    public String formatCC(long cc) {
        if (cc < 0) {
            return "0";
        } else if (cc < 1000) {
            return String.valueOf(cc);
        } else if (cc < 1_000_000) {
            double k = cc / 1000.0;
            if (k >= 100) {
                return String.format("%.0f אלף", k);
            } else {
                return String.format("%.1f אלף", k);
            }
        } else if (cc < 1_000_000_000) {
            double m = cc / 1_000_000.0;
            if (m >= 100) {
                return String.format("%.0f מיליון", m);
            } else {
                return String.format("%.1f מיליון", m);
            }
        } else {
            double b = cc / 1_000_000_000.0;
            if (b >= 100) {
                return String.format("%.0f מיליארד", b);
            } else {
                return String.format("%.1f מיליארד", b);
            }
        }
    }
    
    /**
     * Show "קיבלת מטבעות!" title to a player when they receive coins.
     */
    private void showCoinReceivedTitle(Player player) {
        Title title = Title.title(
            Component.empty(),
            Component.text("קיבלת מטבעות!").color(NamedTextColor.GREEN),
            Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(500))
        );
        player.showTitle(title);
    }
    
    /**
     * Play coin sound to nearby players when someone receives coins.
     */
    private void playCoinSoundToNearby(Player recipient) {
        Location loc = recipient.getLocation();
        World world = recipient.getWorld();
        
        // Play sound to the recipient
        recipient.playSound(loc, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.5f);
        
        // Play sound to nearby players (within 20 blocks)
        for (Player nearby : world.getPlayers()) {
            if (!nearby.equals(recipient) && nearby.getLocation().distance(loc) <= 20) {
                nearby.playSound(loc, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 1.2f);
            }
        }
    }
    
    /**
     * Show "שילמת נקודות" title to a player when they spend coins.
     */
    private void showCoinSpentTitle(Player player) {
        Title title = Title.title(
            Component.empty(),
            Component.text("שילמת נקודות").color(NamedTextColor.RED),
            Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(500))
        );
        player.showTitle(title);
    }
    
    /**
     * Play bad sound to the player when they spend coins.
     */
    private void playBadSoundToPlayer(Player player) {
        Location loc = player.getLocation();
        // Play a negative/failure sound to indicate points lost
        player.playSound(loc, Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
    }
    
    /**
     * Get the maximum rank level.
     */
    public int getMaxRank() {
        if (rankDefinitions.isEmpty()) {
            return 0;
        }
        return rankDefinitions.get(rankDefinitions.size() - 1).level;
    }
    
    /**
     * Get rank definition by level.
     */
    public RankDefinition getRankDefinition(int level) {
        // Clamp level to valid range
        level = Math.max(0, Math.min(level, getMaxRank()));
        
        for (RankDefinition def : rankDefinitions) {
            if (def.level == level) {
                return def;
            }
        }
        
        // Fallback to first rank
        return rankDefinitions.isEmpty() ? new RankDefinition(0, "New", "&f") : rankDefinitions.get(0);
    }

    /**
     * Build the display component with CC prefix, rank, and name.
     * Format: "&a<CC>¢¢ &f| <rankColor>(<rankLevel>) <rankName> &f| &e&l<name>"
     * - CC in green (&a) with ¢¢ symbol
     * - Separator " | " in white (&f)
     * - Rank with its color
     * - Name in bold yellow (&e&l)
     */
    public Component buildDisplayComponent(UUID uuid, String rawText) {
        long cc = storedCC.getOrDefault(uuid, 0L);
        int rank = storedRanks.getOrDefault(uuid, 0);
        String formattedCC = formatCC(cc);
        
        RankDefinition rankDef = getRankDefinition(rank);
        
        // Build the full display string with color codes
        // &a = green for CC with ¢¢ symbol, &f = white for separator, rank uses its own color, &e&l = bold yellow for name
        String fullText = "&a" + formattedCC + "¢¢ &f| " + 
                          rankDef.colorCode + "(" + rankDef.level + ") " + rankDef.name + 
                          " &f| &e&l" + rawText;
        
        return translateColorCodes(fullText);
    }

    /**
     * Main tick logic: update displays for all players (viewers) looking at targets with overhead data.
     * Also handles self-view when player is in F5 frontal mode.
     */
    private void onTick() {
        // Get all online players as potential viewers
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            UUID viewerUUID = viewer.getUniqueId();
            
            // Check for self-view (F5 frontal mode detection)
            boolean isSelfView = checkSelfView(viewer);
            
            // Raytrace to find the player they're looking at
            Player hitPlayer = raytraceForPlayer(viewer);
            UUID previousTargetUUID = viewerCurrentTarget.get(viewerUUID);
            
            // Determine the target to show
            UUID targetToShow = null;
            Player targetPlayer = null;
            
            if (isSelfView && storedTexts.containsKey(viewerUUID) && !hiddenOverheadPlayers.contains(viewerUUID)) {
                // Self-view mode - show own overhead (unless hidden)
                targetToShow = viewerUUID;
                targetPlayer = viewer;
            } else if (hitPlayer != null && storedTexts.containsKey(hitPlayer.getUniqueId()) && !hiddenOverheadPlayers.contains(hitPlayer.getUniqueId())) {
                // Normal raytrace hit (unless target is hidden)
                targetToShow = hitPlayer.getUniqueId();
                targetPlayer = hitPlayer;
            }

            if (targetToShow != null) {
                // If viewer was looking at a different target before, hide the old one
                if (previousTargetUUID != null && !previousTargetUUID.equals(targetToShow)) {
                    hideDisplayFromViewer(viewer, previousTargetUUID);
                }

                // Get or create the TextDisplay for this target
                TextDisplay display = getOrCreateDisplay(targetPlayer);

                // Update display position
                updateDisplayPosition(display, targetPlayer);

                // Show to viewer if not already showing
                if (!targetToShow.equals(previousTargetUUID)) {
                    viewer.showEntity(this, display);
                    viewerCurrentTarget.put(viewerUUID, targetToShow);
                }
            } else {
                // No target to show, hide any currently shown
                if (previousTargetUUID != null) {
                    hideDisplayFromViewer(viewer, previousTargetUUID);
                    viewerCurrentTarget.remove(viewerUUID);
                }
            }
        }

        // Update positions of all displays for targets that are online
        for (Map.Entry<UUID, TextDisplay> entry : targetDisplays.entrySet()) {
            Player target = Bukkit.getPlayer(entry.getKey());
            TextDisplay display = entry.getValue();
            if (target != null && target.isOnline() && display != null && display.isValid()) {
                updateDisplayPosition(display, target);
            }
        }
    }
    
    /**
     * Check if player is in self-view mode (F5 frontal).
     * This checks if the player is looking roughly at their own overhead position,
     * which happens when in frontal F5 mode.
     */
    private boolean checkSelfView(Player player) {
        Location eyeLoc = player.getEyeLocation();
        Vector lookDir = eyeLoc.getDirection();
        
        // In F5 frontal mode, the camera is in front of the player looking back
        // The player's look direction points forward (away from camera)
        // We detect this by checking if the look direction is pointing towards 
        // roughly where their overhead would be visible from the front
        
        // Calculate vector from eye to overhead position
        Location overheadLoc = player.getLocation().add(0, Y_OFFSET, 0);
        Vector toOverhead = overheadLoc.toVector().subtract(eyeLoc.toVector()).normalize();
        
        // Check if the look direction is roughly opposite to where the overhead is
        // (meaning the camera would be looking back at the player)
        double dot = lookDir.dot(toOverhead);
        
        // In frontal F5, the player looks forward while camera looks back
        // We approximate this by checking if looking slightly up or if the view could see overhead
        // A more reliable check: if the player's pitch suggests they're looking at roughly their own height
        // and could see their overhead in third person
        
        float pitch = player.getLocation().getPitch();
        
        // If player is looking up (negative pitch) between -60 and -10 degrees,
        // and they have an overhead, show it (simulates seeing it in F5 frontal)
        // This is a simplified heuristic since we can't directly detect F5 mode
        return pitch < -10 && pitch > -60;
    }

    /**
     * Raytrace from viewer's eye location in their look direction to find a Player.
     */
    private Player raytraceForPlayer(Player viewer) {
        Location eyeLocation = viewer.getEyeLocation();
        World world = viewer.getWorld();

        RayTraceResult result = world.rayTraceEntities(
                eyeLocation,
                eyeLocation.getDirection(),
                MAX_DISTANCE,
                RAY_SIZE,
                entity -> entity instanceof Player && !entity.equals(viewer)
        );

        if (result != null && result.getHitEntity() instanceof Player hitPlayer) {
            return hitPlayer;
        }
        return null;
    }

    /**
     * Hide the display for the given target from the viewer.
     */
    private void hideDisplayFromViewer(Player viewer, UUID targetUUID) {
        TextDisplay display = targetDisplays.get(targetUUID);
        if (display != null && display.isValid()) {
            viewer.hideEntity(this, display);
        }
    }

    /**
     * Get or create a TextDisplay entity for the target player.
     */
    private TextDisplay getOrCreateDisplay(Player target) {
        UUID targetUUID = target.getUniqueId();
        TextDisplay display = targetDisplays.get(targetUUID);

        // Check if display exists and is valid
        if (display != null && display.isValid()) {
            return display;
        }

        // Create a new TextDisplay
        Location spawnLoc = target.getLocation().add(0, Y_OFFSET, 0);
        display = (TextDisplay) target.getWorld().spawnEntity(spawnLoc, EntityType.TEXT_DISPLAY);

        // Configure the display
        display.setVisibleByDefault(false); // Hidden by default, shown per-viewer
        display.setBillboard(Display.Billboard.CENTER);
        display.setShadowed(true);
        display.setSeeThrough(true);
        display.setDefaultBackground(true);
        display.setLineWidth(200);
        display.setTeleportDuration(0); // Instant teleport updates

        // Set the text with XP prefix
        String rawText = storedTexts.get(targetUUID);
        if (rawText != null) {
            display.text(buildDisplayComponent(targetUUID, rawText));
        }

        targetDisplays.put(targetUUID, display);
        return display;
    }

    /**
     * Update the position of a TextDisplay above the target player.
     */
    private void updateDisplayPosition(TextDisplay display, Player target) {
        Location newLoc = target.getLocation().add(0, Y_OFFSET, 0);
        display.teleport(newLoc);
    }

    /**
     * Translate '&' color codes to Adventure Component.
     */
    public Component translateColorCodes(String text) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }

    /**
     * Parse quoted text from command arguments starting at the given index.
     * Joins all arguments and extracts the text between quotes, or returns joined text if no quotes.
     */
    private String parseQuotedText(String[] args, int startIndex) {
        StringBuilder sb = new StringBuilder();
        for (int i = startIndex; i < args.length; i++) {
            if (i > startIndex) sb.append(" ");
            sb.append(args[i]);
        }
        String joined = sb.toString();

        // Try to extract text between quotes
        Pattern pattern = Pattern.compile("\"(.*)\"");
        Matcher matcher = pattern.matcher(joined);
        if (matcher.find()) {
            return matcher.group(1);
        }

        // If no quotes, return the joined text as-is (strip leading/trailing quotes if partial)
        return joined.replace("\"", "").trim();
    }

    /**
     * Handle new player join event - set "NEW" as overhead if they don't have one.
     */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID playerUUID = player.getUniqueId();

        // Check if this player already has overhead data
        if (!storedTexts.containsKey(playerUUID)) {
            // New player - set "NEW" as their overhead text
            storedTexts.put(playerUUID, "NEW");
            storedCC.put(playerUUID, 0L);
            storedRanks.put(playerUUID, 0);
            storedQuests.put(playerUUID, new ArrayList<>());
            saveData();
            getLogger().info("Set 'NEW' overhead for new player: " + player.getName());
        }
        
        // Update tab list for all players
        updateTabListForAll();
    }

    /**
     * Handle player quit event.
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID playerUUID = player.getUniqueId();

        // If they were a viewer
        viewerCurrentTarget.remove(playerUUID);

        // If they were a target with a display entity:
        // We remove the display entity when the target quits and re-create it when needed.
        TextDisplay display = targetDisplays.remove(playerUUID);
        if (display != null && display.isValid()) {
            // First, remove this target from all viewers' current target maps
            viewerCurrentTarget.entrySet().removeIf(entry -> entry.getValue().equals(playerUUID));
            display.remove();
        }
        
        // Clean up HUD
        hudManager.handlePlayerQuit(playerUUID);
        
        // Remove player from any overhead teams (tab list sorting)
        cleanupPlayerOverheadTeam(player);
        
        // Update tab list for remaining players
        Bukkit.getScheduler().runTaskLater(this, this::updateTabListForAll, 1L);
    }
    
    /**
     * Remove a player from any overhead teams used for tab list sorting.
     */
    private void cleanupPlayerOverheadTeam(Player player) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Team team : scoreboard.getTeams()) {
            if (team.getName().startsWith("oh_") && team.hasEntry(player.getName())) {
                team.removeEntry(player.getName());
                // Optionally unregister empty teams
                if (team.getEntries().isEmpty()) {
                    try {
                        team.unregister();
                    } catch (Exception ignored) {}
                }
            }
        }
    }
    
    /**
     * Update the tab list for all online players.
     * Shows players sorted by CC with their overhead info (name, rank).
     */
    public void updateTabListForAll() {
        // Get all online players and sort by CC (highest first)
        List<Player> sortedPlayers = new ArrayList<>(Bukkit.getOnlinePlayers());
        sortedPlayers.sort((p1, p2) -> {
            long cc1 = storedCC.getOrDefault(p1.getUniqueId(), 0L);
            long cc2 = storedCC.getOrDefault(p2.getUniqueId(), 0L);
            return Long.compare(cc2, cc1); // Descending order
        });
        
        // Update player list names for each player
        for (int i = 0; i < sortedPlayers.size(); i++) {
            Player player = sortedPlayers.get(i);
            UUID uuid = player.getUniqueId();
            
            String overheadName = storedTexts.getOrDefault(uuid, "NEW");
            int rank = storedRanks.getOrDefault(uuid, 0);
            long cc = storedCC.getOrDefault(uuid, 0L);
            RankDefinition rankDef = getRankDefinition(rank);
            
            // Build tab list entry
            // Format: "<rank>(<level>) <rank name> | <name> | <CC>¢¢"
            // CC is green (&a) and uses ¢¢ symbol
            String tabEntry = rankDef.colorCode + "(" + rank + ") " + rankDef.name + 
                              " &f| &e" + overheadName + 
                              " &f| &a" + formatCC(cc) + "¢¢";
            
            Component tabName = translateColorCodes(tabEntry);
            player.playerListName(tabName);
            
            // Set sort order using team prefixes (lower number = higher position)
            setPlayerSortOrder(player, i);
        }
    }
    
    /**
     * Set player sort order in tab list using team sorting.
     */
    private void setPlayerSortOrder(Player player, int order) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        
        // Team name with padded number for proper sorting (000, 001, 002, ...)
        String teamName = String.format("oh_%03d", order);
        
        // Remove player from any existing overhead teams
        for (Team team : scoreboard.getTeams()) {
            if (team.getName().startsWith("oh_") && team.hasEntry(player.getName())) {
                team.removeEntry(player.getName());
            }
        }
        
        // Get or create team
        Team team = scoreboard.getTeam(teamName);
        if (team == null) {
            team = scoreboard.registerNewTeam(teamName);
        }
        
        // Add player to team
        team.addEntry(player.getName());
    }
    
    /**
     * Load main config.yml
     */
    private void loadMainConfig() {
        configFile = new File(getDataFolder(), "config.yml");
        
        if (!configFile.exists()) {
            getDataFolder().mkdirs();
            saveDefaultMainConfig();
        }
        
        mainConfig = YamlConfiguration.loadConfiguration(configFile);
    }
    
    /**
     * Save default main config.
     */
    private void saveDefaultMainConfig() {
        try {
            configFile.createNewFile();
            FileConfiguration config = YamlConfiguration.loadConfiguration(configFile);
            
            // HUD settings
            config.set("hud.enabled", true);
            config.set("hud.update_interval_ticks", 20);
            config.set("hud.title", "מסע האומץ");
            
            // Book settings
            config.set("book.enabled", true);
            config.set("book.slot", 8);
            
            // Teleport settings
            config.set("teleport.smp_command", "mvtp students");
            config.set("teleport.spawn_command", "mvtp t_hub");
            
            // Verification settings
            config.set("verification.enabled", true);
            config.set("verification.world", "verification_world");
            config.set("verification.spawn", "0,64,0,0,0");
            config.set("verification.main_world", "world");
            config.set("verification.main_spawn", "0,64,0,0,0");
            
            // Webhook settings (for Phase 4)
            config.set("webhook.api_key", "change-me-to-a-secret-key");
            config.set("webhook.port", 8765);
            
            config.save(configFile);
            getLogger().info("Created default config.yml");
        } catch (IOException e) {
            getLogger().warning("Could not create config.yml: " + e.getMessage());
        }
    }
    
    /**
     * Load ranks configuration from ranks.yml
     */
    private void loadRanksConfig() {
        ranksFile = new File(getDataFolder(), "ranks.yml");
        
        if (!ranksFile.exists()) {
            // Create default ranks file
            ranksFile.getParentFile().mkdirs();
            saveDefaultRanksConfig();
        }
        
        ranksConfig = YamlConfiguration.loadConfiguration(ranksFile);
        
        // Load rank definitions
        rankDefinitions.clear();
        ConfigurationSection ranksSection = ranksConfig.getConfigurationSection("ranks");
        
        if (ranksSection != null) {
            for (String key : ranksSection.getKeys(false)) {
                try {
                    int level = Integer.parseInt(key);
                    String name = ranksSection.getString(key + ".name", "Unknown");
                    String color = ranksSection.getString(key + ".color", "&f");
                    rankDefinitions.add(new RankDefinition(level, name, color));
                } catch (NumberFormatException e) {
                    getLogger().warning("Invalid rank level in ranks.yml: " + key);
                }
            }
        }
        
        // Sort by level
        rankDefinitions.sort((a, b) -> Integer.compare(a.level, b.level));
        
        getLogger().info("Loaded " + rankDefinitions.size() + " rank definitions.");
    }
    
    /**
     * Save default ranks configuration.
     */
    private void saveDefaultRanksConfig() {
        try {
            ranksFile.createNewFile();
            FileConfiguration config = YamlConfiguration.loadConfiguration(ranksFile);
            
            // White ranks
            config.set("ranks.0.name", "New");
            config.set("ranks.0.color", "&f");
            
            // Yellow ranks
            config.set("ranks.1.name", "Beginner");
            config.set("ranks.1.color", "&e");
            
            config.set("ranks.2.name", "Friendship");
            config.set("ranks.2.color", "&e");
            
            config.set("ranks.3.name", "Respect");
            config.set("ranks.3.color", "&e");
            
            config.set("ranks.4.name", "Courage");
            config.set("ranks.4.color", "&e");
            
            config.set("ranks.5.name", "Assertive");
            config.set("ranks.5.color", "&e");
            
            // Green ranks
            config.set("ranks.6.name", "Leader");
            config.set("ranks.6.color", "&a");
            
            // Black rank (MASTER - full caps, bold)
            config.set("ranks.7.name", "MASTER");
            config.set("ranks.7.color", "&0&l");
            
            config.save(ranksFile);
            getLogger().info("Created default ranks.yml configuration.");
        } catch (IOException e) {
            getLogger().warning("Could not create ranks.yml: " + e.getMessage());
        }
    }

    /**
     * Load stored texts, CC, ranks, and quests from overhead.yml
     */
    private void loadData() {
        dataFile = new File(getDataFolder(), "overhead.yml");
        if (!dataFile.exists()) {
            dataFile.getParentFile().mkdirs();
            try {
                dataFile.createNewFile();
            } catch (IOException e) {
                getLogger().warning("Could not create overhead.yml: " + e.getMessage());
            }
        }

        dataConfig = YamlConfiguration.loadConfiguration(dataFile);

        // Load players section
        if (dataConfig.isConfigurationSection("players")) {
            for (String uuidStr : dataConfig.getConfigurationSection("players").getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    String path = "players." + uuidStr;
                    
                    // Load overhead_name (try new key first, then fall back to old 'text' key)
                    String text = dataConfig.getString(path + ".overhead_name", 
                                  dataConfig.getString(path + ".text"));
                    
                    // Load CC (try 'cc' first, then fall back to old 'xp' key)
                    long cc = dataConfig.getLong(path + ".cc", 
                              dataConfig.getLong(path + ".xp", 0L));
                    
                    // Load rank
                    int rank = dataConfig.getInt(path + ".rank", 0);
                    
                    // Load quests
                    List<String> quests = dataConfig.getStringList(path + ".quests");
                    
                    // Load phone
                    String phone = dataConfig.getString(path + ".phone", "");
                    
                    // Load notes
                    String notes = dataConfig.getString(path + ".notes", "");
                    
                    // Load new fields (email, birthdate, client_status, verified)
                    String email = dataConfig.getString(path + ".email", "");
                    String birthdate = dataConfig.getString(path + ".birthdate", "");
                    // Default client_status to "client" for existing players (migration)
                    String clientStatus = dataConfig.getString(path + ".client_status", "client");
                    // Default verified to true for existing players (migration)
                    boolean verified = dataConfig.getBoolean(path + ".verified", true);
                    
                    // Load parent-configurable fields
                    List<String> crucialCategories = dataConfig.getStringList(path + ".crucial_categories_to_improve");
                    List<String> criticalAnxieties = dataConfig.getStringList(path + ".critical_anxiety_to_avoid");
                    List<String> favoriteStuff = dataConfig.getStringList(path + ".favorite_stuff");
                    String mainDifficulties = dataConfig.getString(path + ".main_difficulties", "");
                    List<String> mainValues = dataConfig.getStringList(path + ".main_values_to_implement");
                    String selfTalkSentence = dataConfig.getString(path + ".self_talk_main_sentence", "");
                    
                    if (text != null && !text.isEmpty()) {
                        storedTexts.put(uuid, text);
                        storedCC.put(uuid, cc);
                        storedRanks.put(uuid, rank);
                        storedQuests.put(uuid, new ArrayList<>(quests));
                        if (!phone.isEmpty()) {
                            storedPhones.put(uuid, phone);
                        }
                        if (!notes.isEmpty()) {
                            storedNotes.put(uuid, notes);
                        }
                        // Store new fields
                        if (!email.isEmpty()) {
                            storedEmails.put(uuid, email);
                        }
                        if (!birthdate.isEmpty()) {
                            storedBirthdates.put(uuid, birthdate);
                        }
                        storedClientStatus.put(uuid, clientStatus);
                        storedVerified.put(uuid, verified);
                        
                        // Store parent-configurable fields
                        if (!crucialCategories.isEmpty()) {
                            storedCrucialCategories.put(uuid, new ArrayList<>(crucialCategories));
                        }
                        if (!criticalAnxieties.isEmpty()) {
                            storedCriticalAnxieties.put(uuid, new ArrayList<>(criticalAnxieties));
                        }
                        if (!favoriteStuff.isEmpty()) {
                            storedFavoriteStuff.put(uuid, new ArrayList<>(favoriteStuff));
                        }
                        if (!mainDifficulties.isEmpty()) {
                            storedMainDifficulties.put(uuid, mainDifficulties);
                        }
                        if (!mainValues.isEmpty()) {
                            storedMainValues.put(uuid, new ArrayList<>(mainValues));
                        }
                        if (!selfTalkSentence.isEmpty()) {
                            storedSelfTalkSentence.put(uuid, selfTalkSentence);
                        }
                    }
                } catch (IllegalArgumentException e) {
                    getLogger().warning("Invalid UUID in overhead.yml: " + uuidStr);
                }
            }
        }

        // Migration: Check for old format (just text, no cc)
        migrateOldFormat();

        getLogger().info("Loaded " + storedTexts.size() + " overhead entries with CC, rank, quest, and phone data.");
    }

    /**
     * Migrate from old data format (single string per player) to new format (text + cc + rank + quests)
     */
    private void migrateOldFormat() {
        boolean migrated = false;
        
        if (dataConfig.isConfigurationSection("players")) {
            for (String uuidStr : dataConfig.getConfigurationSection("players").getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    Object value = dataConfig.get("players." + uuidStr);
                    
                    // Check if it's old format (direct string value instead of section)
                    if (value instanceof String text && !text.isEmpty()) {
                        // Old format detected - store with 0 CC and rank 0
                        if (!storedTexts.containsKey(uuid)) {
                            storedTexts.put(uuid, text);
                            storedCC.put(uuid, 0L);
                            storedRanks.put(uuid, 0);
                            storedQuests.put(uuid, new ArrayList<>());
                            migrated = true;
                            getLogger().info("Migrated old format entry for UUID: " + uuidStr);
                        }
                    }
                } catch (IllegalArgumentException e) {
                    // Invalid UUID, skip
                }
            }
        }
        
        if (migrated) {
            saveData();
            getLogger().info("Data migration complete.");
        }
    }

    /**
     * Save stored texts, CC, ranks, and quests to overhead.yml
     */
    public void saveData() {
        // Create backup before saving
        createDataBackup();
        
        // Clear existing players section
        dataConfig.set("players", null);

        // Write all stored data
        for (Map.Entry<UUID, String> entry : storedTexts.entrySet()) {
            UUID uuid = entry.getKey();
            String uuidStr = uuid.toString();
            String path = "players." + uuidStr;
            
            dataConfig.set(path + ".overhead_name", entry.getValue());
            dataConfig.set(path + ".rank", storedRanks.getOrDefault(uuid, 0));
            dataConfig.set(path + ".cc", storedCC.getOrDefault(uuid, 0L));
            
            // Save quests list
            List<String> quests = storedQuests.getOrDefault(uuid, new ArrayList<>());
            if (!quests.isEmpty()) {
                dataConfig.set(path + ".quests", quests);
            }
            
            // Save phone
            String phone = storedPhones.get(uuid);
            if (phone != null && !phone.isEmpty()) {
                dataConfig.set(path + ".phone", phone);
            }
            
            // Save notes
            String notes = storedNotes.get(uuid);
            if (notes != null && !notes.isEmpty()) {
                dataConfig.set(path + ".notes", notes);
            }
            
            // Save new fields (email, birthdate, client_status, verified)
            String email = storedEmails.get(uuid);
            if (email != null && !email.isEmpty()) {
                dataConfig.set(path + ".email", email);
            }
            
            String birthdate = storedBirthdates.get(uuid);
            if (birthdate != null && !birthdate.isEmpty()) {
                dataConfig.set(path + ".birthdate", birthdate);
            }
            
            // Always save client_status (default to "lead" if not set)
            String clientStatus = storedClientStatus.getOrDefault(uuid, "lead");
            dataConfig.set(path + ".client_status", clientStatus);
            
            // Always save verified status (default to false if not set)
            boolean verified = storedVerified.getOrDefault(uuid, false);
            dataConfig.set(path + ".verified", verified);
            
            // Save parent-configurable fields
            List<String> crucialCategories = storedCrucialCategories.get(uuid);
            if (crucialCategories != null && !crucialCategories.isEmpty()) {
                dataConfig.set(path + ".crucial_categories_to_improve", crucialCategories);
            }
            
            List<String> criticalAnxieties = storedCriticalAnxieties.get(uuid);
            if (criticalAnxieties != null && !criticalAnxieties.isEmpty()) {
                dataConfig.set(path + ".critical_anxiety_to_avoid", criticalAnxieties);
            }
            
            List<String> favoriteStuff = storedFavoriteStuff.get(uuid);
            if (favoriteStuff != null && !favoriteStuff.isEmpty()) {
                dataConfig.set(path + ".favorite_stuff", favoriteStuff);
            }
            
            String mainDifficulties = storedMainDifficulties.get(uuid);
            if (mainDifficulties != null && !mainDifficulties.isEmpty()) {
                dataConfig.set(path + ".main_difficulties", mainDifficulties);
            }
            
            List<String> mainValues = storedMainValues.get(uuid);
            if (mainValues != null && !mainValues.isEmpty()) {
                dataConfig.set(path + ".main_values_to_implement", mainValues);
            }
            
            String selfTalkSentence = storedSelfTalkSentence.get(uuid);
            if (selfTalkSentence != null && !selfTalkSentence.isEmpty()) {
                dataConfig.set(path + ".self_talk_main_sentence", selfTalkSentence);
            }
        }

        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            getLogger().warning("Could not save overhead.yml: " + e.getMessage());
        }
        
        // Update tab list after saving data
        updateTabListForAll();
    }
    
    /**
     * Create a backup of overhead.yml before saving.
     */
    private void createDataBackup() {
        if (dataFile != null && dataFile.exists()) {
            File backupFile = new File(getDataFolder(), "overhead.yml.backup");
            try {
                java.nio.file.Files.copy(
                    dataFile.toPath(), 
                    backupFile.toPath(), 
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING
                );
            } catch (IOException e) {
                getLogger().warning("Could not create backup of overhead.yml: " + e.getMessage());
            }
        }
    }
    
    // ==================== Public API for GUI ====================
    
    /**
     * Get the stored overhead text for a player.
     */
    public String getStoredText(UUID uuid) {
        return storedTexts.get(uuid);
    }
    
    /**
     * Set the stored overhead text for a player.
     */
    public void setStoredText(UUID uuid, String text) {
        storedTexts.put(uuid, text);
        
        // Initialize CC, rank, and quests if not exists
        if (!storedCC.containsKey(uuid)) {
            storedCC.put(uuid, 0L);
        }
        if (!storedRanks.containsKey(uuid)) {
            storedRanks.put(uuid, 0);
        }
        if (!storedQuests.containsKey(uuid)) {
            storedQuests.put(uuid, new ArrayList<>());
        }
        
        // Update display if exists
        updateDisplayText(uuid);
        
        // Update HUD
        hudManager.refreshPlayerHUD(uuid);
        
        saveData();
    }
    
    /**
     * Hide overhead text for a player (used during arenas).
     * When hidden, the overhead hologram won't show when looking at this player.
     */
    public void hideOverheadForPlayer(UUID uuid) {
        hiddenOverheadPlayers.add(uuid);
    }
    
    /**
     * Show overhead text for a player (restore after arena).
     */
    public void showOverheadForPlayer(UUID uuid) {
        hiddenOverheadPlayers.remove(uuid);
    }
    
    /**
     * Check if a player's overhead is currently hidden.
     */
    public boolean isOverheadHidden(UUID uuid) {
        return hiddenOverheadPlayers.contains(uuid);
    }
    
    /**
     * Get the stored CC for a player.
     */
    public long getStoredCC(UUID uuid) {
        return storedCC.getOrDefault(uuid, 0L);
    }
    
    /**
     * Set the stored CC for a player.
     * @param showEffects if true, shows title and plays sound for additions
     */
    public void setStoredCC(UUID uuid, long cc, boolean showEffects) {
        long oldCC = storedCC.getOrDefault(uuid, 0L);
        long newCC = Math.max(0, cc);
        storedCC.put(uuid, newCC);
        
        // Update display if exists
        updateDisplayText(uuid);
        
        // Show effects if CC increased
        if (showEffects && newCC > oldCC) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                showCoinReceivedTitle(player);
                playCoinSoundToNearby(player);
            }
        }
        
        // Update HUD
        hudManager.refreshPlayerHUD(uuid);
        
        saveData();
    }
    
    /**
     * Get the stored rank for a player.
     */
    public int getStoredRank(UUID uuid) {
        return storedRanks.getOrDefault(uuid, 0);
    }
    
    /**
     * Set the stored rank for a player.
     */
    public void setStoredRank(UUID uuid, int rank) {
        storedRanks.put(uuid, Math.max(0, Math.min(rank, getMaxRank())));
        
        // Update display if exists
        updateDisplayText(uuid);
        
        // Update HUD
        hudManager.refreshPlayerHUD(uuid);
        
        saveData();
    }
    
    /**
     * Get all rank definitions.
     */
    public List<RankDefinition> getRankDefinitions() {
        return rankDefinitions;
    }
    
    // ==================== Lesson System ====================
    
    /**
     * Initialize the lesson system components.
     */
    private void initializeLessonSystem() {
        try {
            // Initialize ConfigManager for lesson resources
            lessonConfigManager = new ConfigManager(this);
            
            // Initialize core repositories
            lessonRepository = new LessonRepository(this);
            lessonRepository.load();
            
            initialCommandsRepository = new InitialCommandsRepository(this);
            initialCommandsRepository.load();
            
            // Initialize LessonService
            lessonService = new LessonService(this, initialCommandsRepository);
            
            // Initialize GUI Manager (Phase 7) - this creates all GUIs, repositories, and registers GUI listeners
            lessonGuiManager = new LessonGuiManager(this, lessonService);
            lessonGuiManager.setGuiManager(guiManager);
            
            // Inject BookInputManager for book-based note input (if chatbot system initialized)
            if (chatbotManager != null && chatbotManager.getBookInputManager() != null) {
                lessonGuiManager.setBookInputManager(chatbotManager.getBookInputManager());
            }
            
            // Initialize and register lesson listeners (non-GUI listeners)
            // Must be after LessonGuiManager is created so we can pass GUI references to TeacherItemListener
            java.util.Set<String> lessonWorlds = lessonConfigManager.getLessonWorlds();
            boolean keepInventory = lessonConfigManager.isKeepInventory();
            boolean immediateRespawn = lessonConfigManager.isImmediateRespawn();
            
            lessonListenerManager = new ListenerManager(
                this, lessonService, lessonGuiManager, lessonWorlds, keepInventory, immediateRespawn
            );
            lessonListenerManager.registerAllListeners();
            
            // Inject LessonService into BookListener so book is disabled for students in lessons
            if (bookListener != null) {
                bookListener.setLessonService(lessonService);
            }
            
            // Inject LessonService into BookGUIManager so teleport is disabled during lessons
            if (bookGUIManager != null) {
                bookGUIManager.setLessonService(lessonService);
            }
            
            // Start boss bar timer task
            getServer().getScheduler().runTaskTimer(this, lessonService::tickTimers, 20L, 20L);
            
            getLogger().info("Lesson System initialized successfully!");
            getLogger().info("  - Loaded " + lessonRepository.findAll().size() + " lessons");
            getLogger().info("  - Loaded external comms, item commands, schematic commands");
            getLogger().info("  - Loaded " + lessonGuiManager.getMapLocationsRepository().getLocations().size() + " map locations");
            getLogger().info("  - Registered lesson listeners with GUI integration");
            getLogger().info("  - GUI System initialized with 21 screens");
        } catch (Exception e) {
            getLogger().warning("Failed to initialize Lesson System: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Get the LessonService instance.
     */
    public LessonService getLessonService() {
        return lessonService;
    }
    
    /**
     * Get the LessonRepository instance.
     */
    public LessonRepository getLessonRepository() {
        return lessonRepository;
    }
    
    /**
     * Get the LessonGuiManager instance.
     */
    public LessonGuiManager getLessonGuiManager() {
        return lessonGuiManager;
    }
    
    /**
     * Get the GroupManager instance.
     */
    public GroupManager getGroupManager() {
        return groupManager;
    }
    
    /**
     * Get the LessonCommand instance.
     */
    public LessonCommand getLessonCommand() {
        return lessonCommand;
    }
    
    /**
     * Get the ExcellenceRepository instance.
     */
    public ExcellenceRepository getExcellenceRepository() {
        return excellenceRepository;
    }
    
    /**
     * Get the stored phone for a player.
     */
    public String getStoredPhone(UUID uuid) {
        return storedPhones.get(uuid);
    }
    
    /**
     * Set the stored phone for a player.
     */
    public void setStoredPhone(UUID uuid, String phone) {
        if (phone == null || phone.isEmpty()) {
            storedPhones.remove(uuid);
        } else {
            storedPhones.put(uuid, phone);
        }
        saveData();
    }
    
    // ==================== New Player Data Fields ====================
    
    /**
     * Get the stored email for a player.
     */
    public String getStoredEmail(UUID uuid) {
        return storedEmails.get(uuid);
    }
    
    /**
     * Set the stored email for a player.
     */
    public void setStoredEmail(UUID uuid, String email) {
        if (email == null || email.isEmpty()) {
            storedEmails.remove(uuid);
        } else {
            storedEmails.put(uuid, email);
        }
        saveData();
    }
    
    /**
     * Get the stored birthdate for a player.
     */
    public String getStoredBirthdate(UUID uuid) {
        return storedBirthdates.get(uuid);
    }
    
    /**
     * Set the stored birthdate for a player.
     */
    public void setStoredBirthdate(UUID uuid, String birthdate) {
        if (birthdate == null || birthdate.isEmpty()) {
            storedBirthdates.remove(uuid);
        } else {
            storedBirthdates.put(uuid, birthdate);
        }
        saveData();
    }
    
    /**
     * Get the client status for a player.
     * @return "lead", "client", or "past-client"
     */
    public String getClientStatus(UUID uuid) {
        return storedClientStatus.getOrDefault(uuid, "lead");
    }
    
    /**
     * Set the client status for a player.
     * @param status one of "lead", "client", "past-client"
     */
    public void setClientStatus(UUID uuid, String status) {
        if (status == null || status.isEmpty()) {
            storedClientStatus.put(uuid, "lead");
        } else {
            storedClientStatus.put(uuid, status);
        }
        saveData();
    }
    
    /**
     * Check if a player is verified.
     */
    public boolean isVerified(UUID uuid) {
        return storedVerified.getOrDefault(uuid, false);
    }
    
    /**
     * Set the verification status for a player.
     */
    public void setVerified(UUID uuid, boolean verified) {
        storedVerified.put(uuid, verified);
        saveData();
    }
    
    /**
     * Get the stored notes for a player.
     */
    public String getStoredNotes(UUID uuid) {
        return storedNotes.get(uuid);
    }
    
    /**
     * Set the stored notes for a player.
     */
    public void setStoredNotes(UUID uuid, String notes) {
        if (notes == null || notes.isEmpty()) {
            storedNotes.remove(uuid);
        } else {
            storedNotes.put(uuid, notes);
        }
        saveData();
    }
    
    // ==================== Parent-Configurable Fields ====================
    
    /**
     * Get the crucial categories to improve for a player.
     * @return list of categories or empty list if not set
     */
    public List<String> getCrucialCategories(UUID uuid) {
        return storedCrucialCategories.getOrDefault(uuid, new ArrayList<>());
    }
    
    /**
     * Set the crucial categories to improve for a player.
     */
    public void setCrucialCategories(UUID uuid, List<String> categories) {
        if (categories == null || categories.isEmpty()) {
            storedCrucialCategories.remove(uuid);
        } else {
            storedCrucialCategories.put(uuid, new ArrayList<>(categories));
        }
        saveData();
    }
    
    /**
     * Get the critical anxieties to avoid for a player.
     * @return list of anxieties or empty list if not set
     */
    public List<String> getCriticalAnxieties(UUID uuid) {
        return storedCriticalAnxieties.getOrDefault(uuid, new ArrayList<>());
    }
    
    /**
     * Set the critical anxieties to avoid for a player.
     */
    public void setCriticalAnxieties(UUID uuid, List<String> anxieties) {
        if (anxieties == null || anxieties.isEmpty()) {
            storedCriticalAnxieties.remove(uuid);
        } else {
            storedCriticalAnxieties.put(uuid, new ArrayList<>(anxieties));
        }
        saveData();
    }
    
    /**
     * Get the favorite stuff for a player.
     * @return list of favorites or empty list if not set
     */
    public List<String> getFavoriteStuff(UUID uuid) {
        return storedFavoriteStuff.getOrDefault(uuid, new ArrayList<>());
    }
    
    /**
     * Set the favorite stuff for a player.
     */
    public void setFavoriteStuff(UUID uuid, List<String> favorites) {
        if (favorites == null || favorites.isEmpty()) {
            storedFavoriteStuff.remove(uuid);
        } else {
            storedFavoriteStuff.put(uuid, new ArrayList<>(favorites));
        }
        saveData();
    }
    
    /**
     * Get the main difficulties text for a player.
     * @return difficulties text or null if not set
     */
    public String getMainDifficulties(UUID uuid) {
        return storedMainDifficulties.get(uuid);
    }
    
    /**
     * Set the main difficulties text for a player.
     */
    public void setMainDifficulties(UUID uuid, String difficulties) {
        if (difficulties == null || difficulties.isEmpty()) {
            storedMainDifficulties.remove(uuid);
        } else {
            storedMainDifficulties.put(uuid, difficulties);
        }
        saveData();
    }
    
    /**
     * Get the main values to implement for a player.
     * @return list of values or empty list if not set
     */
    public List<String> getMainValues(UUID uuid) {
        return storedMainValues.getOrDefault(uuid, new ArrayList<>());
    }
    
    /**
     * Set the main values to implement for a player.
     */
    public void setMainValues(UUID uuid, List<String> values) {
        if (values == null || values.isEmpty()) {
            storedMainValues.remove(uuid);
        } else {
            storedMainValues.put(uuid, new ArrayList<>(values));
        }
        saveData();
    }
    
    /**
     * Get the self-talk main sentence for a player.
     * @return self-talk sentence or null if not set
     */
    public String getSelfTalkSentence(UUID uuid) {
        return storedSelfTalkSentence.get(uuid);
    }
    
    /**
     * Set the self-talk main sentence for a player.
     */
    public void setSelfTalkSentence(UUID uuid, String sentence) {
        if (sentence == null || sentence.isEmpty()) {
            storedSelfTalkSentence.remove(uuid);
        } else {
            storedSelfTalkSentence.put(uuid, sentence);
        }
        saveData();
    }
    
    /**
     * Register lesson-related commands.
     */
    private void registerLessonCommands() {
        if (lessonService == null || lessonRepository == null || lessonGuiManager == null) {
            getLogger().warning("Cannot register lesson commands - lesson system not initialized");
            return;
        }
        
        // Initialize excellence repository
        excellenceRepository = new ExcellenceRepository(this);
        
        // Use repositories from LessonGuiManager to avoid duplication
        lessonCommand = new LessonCommand(
            this,
            lessonRepository,
            lessonService,
            lessonGuiManager.getExternalCommsRepository(),
            lessonGuiManager.getItemCommandsRepository(),
            lessonGuiManager.getSchematicCommandsRepository(),
            lessonGuiManager.getMapLocationsRepository(),
            lessonGuiManager.getLessonCommandsRepository(),
            initialCommandsRepository,
            lessonGuiManager.getSoundboardRepository(),
            excellenceRepository
        );
        
        // Inject BookInputManager for excellence notes
        if (chatbotManager != null && chatbotManager.getBookInputManager() != null) {
            lessonCommand.setBookInputManager(chatbotManager.getBookInputManager());
        }
        
        // Inject LessonCommandPromptGui for GUI-based lesson command prompts
        lessonCommand.setLessonCommandPromptGui(lessonGuiManager.getLessonCommandPromptGui());
        
        if (getCommand("lesson") != null) {
            getCommand("lesson").setExecutor(lessonCommand);
            getCommand("lesson").setTabCompleter(lessonCommand);
            getLogger().info("Registered /lesson command");
        }
        
        if (getCommand("gamemode") != null) {
            getCommand("gamemode").setExecutor(lessonCommand);
            getCommand("gamemode").setTabCompleter(lessonCommand);
            getLogger().info("Registered /gamemode command (custom lesson gamemode)");
        }
        
        if (getCommand("setserverspawnpoint") != null) {
            getCommand("setserverspawnpoint").setExecutor(lessonCommand);
            getLogger().info("Registered /setserverspawnpoint command");
        }
    }
    
    /**
     * Initialize the chatbot system.
     */
    private void initializeChatbotSystem() {
        try {
            chatbotManager = new ChatbotManager(this, this);
            chatbotManager.initialize();
            
            // Set lesson service for teacher notifications
            if (lessonService != null) {
                chatbotManager.setLessonService(lessonService);
            }
            
            getLogger().info("Chatbot system initialized");
        } catch (Exception e) {
            getLogger().warning("Failed to initialize chatbot system: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Handle /overhead chatbot <chat_id> <player> command.
     */
    private void handleChatbot(Player sender, String[] args) {
        if (chatbotManager == null) {
            sender.sendMessage(Component.text("§cChatbot system not initialized."));
            return;
        }
        
        if (args.length < 3) {
            sender.sendMessage(Component.text("§eUsage: /overhead chatbot <chat_id> <player>"));
            sender.sendMessage(Component.text("§7Available chatbots: " + String.join(", ", chatbotManager.getAllChatIds())));
            return;
        }
        
        String chatId = args[1];
        String playerName = args[2];
        
        chatbotManager.handleChatbotCommand(sender, chatId, playerName);
    }
    
    /**
     * Handle /overhead releasechat <player> <chat_id> command.
     */
    private void handleReleaseChatToPlayer(Player sender, String[] args) {
        if (chatbotManager == null) {
            sender.sendMessage(Component.text("§cChatbot system not initialized."));
            return;
        }
        
        if (args.length < 3) {
            sender.sendMessage(Component.text("§eUsage: /overhead releasechat <player> <chat_id>"));
            return;
        }
        
        String playerName = args[1];
        String chatId = args[2];
        
        chatbotManager.handleReleaseChatCommand(sender, playerName, chatId);
    }
    
    /**
     * Get the chatbot manager.
     */
    public ChatbotManager getChatbotManager() {
        return chatbotManager;
    }
    
    // ==================== NPC Event System ====================
    
    /**
     * Initialize the NPC Event system.
     */
    private void initializeNPCEventSystem() {
        try {
            npcEventManager = new NPCEventManager(this);
            npcEventManager.initialize();
            
            // Register NPC Event listener
            Bukkit.getPluginManager().registerEvents(new NPCEventListener(npcEventManager), this);
            
            getLogger().info("NPC Event system initialized.");
        } catch (Exception e) {
            getLogger().warning("Failed to initialize NPC Event system: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Initialize the verification system for new players.
     * 
     * Config settings:
     *   verification:
     *     enabled: true
     *     world: "verification"       # World name for unverified players
     *     main_world: "t_hub"          # World to teleport after verification
     */
    private void initializeVerificationSystem() {
        try {
            // Check if verification is enabled
            boolean verificationEnabled = mainConfig.getBoolean("verification.enabled", true);
            if (!verificationEnabled) {
                getLogger().info("Verification system is disabled in config.");
                return;
            }
            
            // Initialize email template manager first
            emailTemplateManager = new com.englishroom.overhead.email.EmailTemplateManager(this);
            emailTemplateManager.loadTemplates();
            
            verificationManager = new VerificationManager(this, emailTemplateManager);
            
            // Configure from config with corrected defaults
            String verificationWorld = mainConfig.getString("verification.world", "verification");
            String verificationSpawn = mainConfig.getString("verification.spawn", "0,64,0,0,0");
            String mainWorld = mainConfig.getString("verification.main_world", "t_hub");
            String mainSpawn = mainConfig.getString("verification.main_spawn", "0,64,0,0,0");
            
            verificationManager.configure(verificationWorld, verificationSpawn, mainWorld, mainSpawn);
            verificationManager.setEnabled(verificationEnabled);
            verificationManager.initialize();
            
            getLogger().info("Verification system initialized (verification_world: " + verificationWorld + ", main_world: " + mainWorld + ")");
        } catch (Exception e) {
            getLogger().warning("Failed to initialize Verification system: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Initialize the shop system.
     */
    private void initializeShopSystem() {
        try {
            shopManager = new com.englishroom.overhead.shop.ShopManager(this);
            shopManager.initialize();
            
            // Link shop manager to book GUI
            bookGUIManager.setShopManager(shopManager);
            
            getLogger().info("Shop system initialized.");
        } catch (Exception e) {
            getLogger().warning("Failed to initialize Shop system: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Get the shop manager.
     */
    public com.englishroom.overhead.shop.ShopManager getShopManager() {
        return shopManager;
    }
    
    /**
     * Initialize the build world system.
     */
    private void initializeBuildWorldSystem() {
        try {
            buildWorldManager = new com.englishroom.overhead.build.BuildWorldManager(this);
            buildWorldManager.initialize();
            
            // Link build world manager to book GUI
            bookGUIManager.setBuildWorldManager(buildWorldManager);
            
            getLogger().info("Build World system initialized.");
        } catch (Exception e) {
            getLogger().warning("Failed to initialize Build World system: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Get the build world manager.
     */
    public com.englishroom.overhead.build.BuildWorldManager getBuildWorldManager() {
        return buildWorldManager;
    }
    
    /**
     * Get the Book GUI manager.
     */
    public BookGUIManager getBookGUIManager() {
        return bookGUIManager;
    }
    
    /**
     * Initialize the incoming webhook system.
     */
    private void initializeWebhookSystem() {
        try {
            // Load webhook configuration
            webhookConfig = new WebhookConfig();
            
            ConfigurationSection webhookSection = mainConfig.getConfigurationSection("webhook");
            if (webhookSection != null) {
                webhookConfig.load(webhookSection);
            } else {
                // Create default config section
                getLogger().info("[Webhook] No webhook config found, creating defaults...");
                webhookConfig.saveDefaults(mainConfig.createSection("webhook"));
                saveMainConfig();
            }
            
            if (!webhookConfig.isEnabled()) {
                getLogger().info("[Webhook] Webhook system is disabled in config.");
                return;
            }
            
            // Initialize External Quest Manager
            externalQuestManager = new ExternalQuestManager(this);
            externalQuestManager.initialize();
            
            // Initialize Reward Chest Service
            rewardChestService = new RewardChestService(this, webhookConfig);
            rewardChestService.initialize();
            
            // Initialize Reward Delivery Service
            rewardDeliveryService = new RewardDeliveryService(this, webhookConfig, rewardChestService);
            rewardDeliveryService.initialize();
            
            // Wire up Book GUI Manager with webhook components
            if (bookGUIManager != null) {
                bookGUIManager.setExternalQuestManager(externalQuestManager);
                bookGUIManager.setRewardDeliveryService(rewardDeliveryService);
            }
            
            // Initialize Webhook Server
            webhookServer = new WebhookServer(this, webhookConfig);
            
            // Register webhook functions
            webhookServer.getFunctionRegistry().register(new CourageQuestCompletedFunction(this, externalQuestManager));
            webhookServer.getFunctionRegistry().register(new GiveCoinsFunction(this));
            webhookServer.getFunctionRegistry().register(new SendMessageFunction(this));
            webhookServer.getFunctionRegistry().register(new UpdatePlayerFunction(this));
            
            // Start the server
            webhookServer.start();
            
            getLogger().info("[Webhook] System initialized on port " + webhookConfig.getPort());
            
        } catch (Exception e) {
            getLogger().warning("[Webhook] Failed to initialize webhook system: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Save the main config file.
     */
    private void saveMainConfig() {
        try {
            mainConfig.save(configFile);
        } catch (IOException e) {
            getLogger().warning("Could not save config.yml: " + e.getMessage());
        }
    }
    
    /**
     * Handle /overhead npc command.
     */
    private void handleNPCCommand(CommandSender sender, String[] args) {
        if (npcEventManager == null) {
            sender.sendMessage(Component.text("§cמערכת אירועי NPC לא מאותחלת."));
            return;
        }
        
        if (args.length < 2) {
            sender.sendMessage(Component.text("§eשימוש: /overhead npc <start|stop|list|reload>"));
            sender.sendMessage(Component.text("§7  start <event_id> <player1> [player2] ... - התחל אירוע"));
            sender.sendMessage(Component.text("§7  stop [session_id] - עצור אירוע"));
            sender.sendMessage(Component.text("§7  list - הצג אירועים פעילים"));
            sender.sendMessage(Component.text("§7  reload - טען מחדש הגדרות אירועים"));
            return;
        }
        
        String subCommand = args[1].toLowerCase();
        
        switch (subCommand) {
            case "start" -> handleNPCStart(sender, args);
            case "stop" -> handleNPCStop(sender, args);
            case "list" -> handleNPCList(sender);
            case "reload" -> handleNPCReload(sender);
            default -> sender.sendMessage(Component.text("§cפקודה לא מוכרת: " + subCommand));
        }
    }
    
    /**
     * Handle /overhead npc start <event_id> <player1> [player2] ...
     */
    private void handleNPCStart(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(Component.text("§cפקודה זו יכולה להתבצע רק על ידי שחקן."));
            return;
        }
        
        if (args.length < 4) {
            sender.sendMessage(Component.text("§eשימוש: /overhead npc start <event_id> <player1> [player2] ..."));
            sender.sendMessage(Component.text("§7אירועים זמינים: " + String.join(", ", npcEventManager.getEventIds())));
            return;
        }
        
        Player initiator = (Player) sender;
        String eventId = args[2];
        
        // Collect players
        List<Player> players = new ArrayList<>();
        for (int i = 3; i < args.length; i++) {
            Player player = Bukkit.getPlayer(args[i]);
            if (player == null) {
                sender.sendMessage(Component.text("§cשחקן לא נמצא: " + args[i]));
                return;
            }
            players.add(player);
        }
        
        // Start the event
        String error = npcEventManager.startEvent(initiator, eventId, players);
        if (error != null) {
            sender.sendMessage(Component.text(error));
        }
    }
    
    /**
     * Handle /overhead npc stop [session_id]
     */
    private void handleNPCStop(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(Component.text("§cפקודה זו יכולה להתבצע רק על ידי שחקן."));
            return;
        }
        
        Player player = (Player) sender;
        String sessionId = args.length > 2 ? args[2] : null;
        
        String error = npcEventManager.stopEvent(player, sessionId);
        if (error != null) {
            sender.sendMessage(Component.text(error));
        } else {
            sender.sendMessage(Component.text("§aהאירוע הופסק."));
        }
    }
    
    /**
     * Handle /overhead npc list
     */
    private void handleNPCList(CommandSender sender) {
        sender.sendMessage(Component.text("§e=== אירועי NPC ==="));
        
        // List available events
        sender.sendMessage(Component.text("§7אירועים זמינים:"));
        for (String eventId : npcEventManager.getEventIds()) {
            var config = npcEventManager.getEventConfig(eventId);
            String name = config.map(c -> c.getName()).orElse(eventId);
            int activeCount = npcEventManager.getActiveSessionCount(eventId);
            sender.sendMessage(Component.text("§f  - " + eventId + " §7(" + name + ") §e[" + activeCount + " פעילים]"));
        }
        
        // List active sessions
        var activeSessions = npcEventManager.getActiveSessions();
        if (!activeSessions.isEmpty()) {
            sender.sendMessage(Component.text("§7\nאירועים פעילים:"));
            for (var session : activeSessions) {
                sender.sendMessage(Component.text("§f  - " + session.getSessionId() + 
                        " §7(" + session.getConfig().getName() + ") §e[" + session.getPlayers().size() + " שחקנים]"));
            }
        }
    }
    
    /**
     * Handle /overhead npc reload
     */
    private void handleNPCReload(CommandSender sender) {
        npcEventManager.reload();
        sender.sendMessage(Component.text("§aהגדרות אירועי NPC נטענו מחדש."));
        sender.sendMessage(Component.text("§7" + npcEventManager.getEventIds().size() + " אירועים נטענו."));
    }
    
    /**
     * Get the NPC Event manager.
     */
    public NPCEventManager getNpcEventManager() {
        return npcEventManager;
    }
    
    /**
     * Get the VerificationManager instance.
     */
    public VerificationManager getVerificationManager() {
        return verificationManager;
    }
    
    /**
     * Get the EmailTemplateManager instance.
     */
    public com.englishroom.overhead.email.EmailTemplateManager getEmailTemplateManager() {
        return emailTemplateManager;
    }
    
    /**
     * Get the Book of Courage instance.
     */
    public BookOfCourage getBookOfCourage() {
        return bookOfCourage;
    }
}
