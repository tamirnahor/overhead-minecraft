package com.englishroom.overhead.lesson.command;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.group.GroupManager;
import com.englishroom.overhead.lesson.model.Lesson;
import com.englishroom.overhead.lesson.model.LessonGuiCommand;
import com.englishroom.overhead.lesson.model.SoundboardConfig;
import com.englishroom.overhead.lesson.model.SoundboardSound;
import com.englishroom.overhead.lesson.repository.ExternalCommsRepository;
import com.englishroom.overhead.lesson.repository.LessonRepository;
import com.englishroom.overhead.lesson.repository.MapLocationsRepository;
import com.englishroom.overhead.lesson.repository.LessonCommandsRepository;
import com.englishroom.overhead.lesson.repository.InitialCommandsRepository;
import com.englishroom.overhead.lesson.repository.SoundboardRepository;
import com.englishroom.overhead.lesson.ui.gui.LessonCommandPromptGui;
import com.englishroom.overhead.lesson.service.CustomGameMode;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.service.MacroType;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.session.Mode;
import com.englishroom.overhead.lesson.service.macro.MacroService;
import com.englishroom.overhead.lesson.service.excellent.ExcellentRoundService;
import com.englishroom.overhead.lesson.repository.ExcellenceRepository;
import java.util.Set;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

/**
 * Lesson command handler for Phase 4.
 * Basic subcommands: start, book, nextstep, previousstep, completelesson, reload
 * Additional commands will be enabled in later phases.
 */
public final class LessonCommand implements CommandExecutor, TabCompleter {
    private static final int MIN_LESSON_ID = 1;
    private static final int MAX_LESSON_ID = 99999;
    private static final int MAX_PLAYERS_PER_LESSON = 10;
    
    private final Plugin plugin;
    private final LessonRepository lessonRepository;
    private final LessonService lessonService;
    private final InitialCommandsRepository initialCommandsRepository;
    
    // Repositories for later phases (can be null)
    private final ExternalCommsRepository externalCommsRepository;
    private final ExternalCommsRepository itemCommandsRepository;
    private final ExternalCommsRepository schematicCommandsRepository;
    private final MapLocationsRepository mapLocationsRepository;
    private final LessonCommandsRepository lessonCommandsRepository;
    private final SoundboardRepository soundboardRepository;
    private final ExcellentRoundService excellentRoundService;
    private LessonCommandPromptGui lessonCommandPromptGui;

    private static final long FULL_LOBBY_CONFIRM_TIMEOUT_MS = 60000L;
    private final Map<UUID, PendingFullLobbyRequest> pendingFullLobbyRequests = new ConcurrentHashMap<>();

    private static final class PendingFullLobbyRequest {
        private final int lessonId;
        private final long createdAtMs;

        private PendingFullLobbyRequest(int lessonId, long createdAtMs) {
            this.lessonId = lessonId;
            this.createdAtMs = createdAtMs;
        }
    }

    public LessonCommand(Plugin plugin, LessonRepository lessonRepository, LessonService lessonService,
                         ExternalCommsRepository externalCommsRepository,
                         ExternalCommsRepository itemCommandsRepository,
                         ExternalCommsRepository schematicCommandsRepository,
                         MapLocationsRepository mapLocationsRepository,
                         LessonCommandsRepository lessonCommandsRepository,
                         InitialCommandsRepository initialCommandsRepository,
                         SoundboardRepository soundboardRepository,
                         ExcellenceRepository excellenceRepository) {
        this.plugin = plugin;
        this.lessonRepository = lessonRepository;
        this.lessonService = lessonService;
        this.externalCommsRepository = externalCommsRepository;
        this.itemCommandsRepository = itemCommandsRepository;
        this.schematicCommandsRepository = schematicCommandsRepository;
        this.mapLocationsRepository = mapLocationsRepository;
        this.lessonCommandsRepository = lessonCommandsRepository;
        this.initialCommandsRepository = initialCommandsRepository;
        this.soundboardRepository = soundboardRepository;
        this.excellentRoundService = new ExcellentRoundService(plugin, lessonService, excellenceRepository);
    }
    
    /**
     * Set the BookInputManager for writable book GUI text input.
     * This enables book-based note input for excellence notes.
     */
    public void setBookInputManager(com.englishroom.overhead.bookinput.BookInputManager bookInputManager) {
        if (this.excellentRoundService != null) {
            this.excellentRoundService.setBookInputManager(bookInputManager);
        }
    }

    /**
     * Set the LessonCommandPromptGui for GUI-based lesson command prompts.
     * This replaces the chat-based clickable text with an inventory GUI.
     */
    public void setLessonCommandPromptGui(LessonCommandPromptGui lessonCommandPromptGui) {
        this.lessonCommandPromptGui = lessonCommandPromptGui;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "פקודה זו זמינה רק לשחקנים.");
            return true;
        }

        Player teacher = (Player) sender;
        if (!teacher.hasPermission("englishroom.lesson.admin")) {
            teacher.sendMessage(ChatColor.RED + "אין לך הרשאה להשתמש בפקודה זו.");
            return true;
        }

        // Handle /gamemode command
        if (command.getName().equals("gamemode")) {
            if (args.length < 1 || args.length > 2) {
                teacher.sendMessage(ChatColor.YELLOW + "שימוש: /gamemode <survival|creative|adventure> (שחקן)");
                return true;
            }

            String targetName = teacher.getName();
            String modeStr;

            if (args.length == 1) {
                modeStr = args[0];
                if (!this.isValidCustomGamemodeToken(modeStr)) {
                    teacher.sendMessage(ChatColor.RED + "מצב משחק לא תקין. חייב להיות 'survival', 'creative' או 'adventure'");
                    return true;
                }
            } else {
                String first = args[0];
                String second = args[1];

                boolean firstIsMode = this.isValidCustomGamemodeToken(first);
                boolean secondIsMode = this.isValidCustomGamemodeToken(second);

                if (firstIsMode && !secondIsMode) {
                    modeStr = first;
                    targetName = second;
                } else if (!firstIsMode && secondIsMode) {
                    modeStr = second;
                    targetName = first;
                } else {
                    teacher.sendMessage(ChatColor.YELLOW + "שימוש: /gamemode <survival|creative|adventure> (שחקן)");
                    return true;
                }
            }

            this.handleGamemode(teacher, new String[]{"gamemode", targetName, modeStr});
            return true;
        }

        // Handle /setserverspawnpoint command
        if (command.getName().equals("setserverspawnpoint")) {
            this.handleSetServerSpawnpoint(teacher);
            return true;
        }

        // Handle /lesson command
        if (args.length == 0) {
            showHelp(teacher);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "start" -> this.handleStart(teacher, args);
            case "book" -> this.handleBook(teacher);
            case "nextstep" -> this.handleNextStep(teacher, args);
            case "previousstep" -> this.handlePreviousStep(teacher);
            case "completelesson" -> this.handleCompleteLesson(teacher, args);
            case "reload" -> this.handleReload(teacher);
            
            // Phase 5 commands (stubbed for now)
            case "next" -> this.handleNextStudent(teacher);
            case "startcycle" -> this.handleStartCycle(teacher);
            case "addplayer" -> this.handleAddPlayer(teacher, args);
            case "removeplayer" -> this.handleRemovePlayer(teacher, args);
            case "playercontrol" -> this.handlePlayerControl(teacher, args);
            case "hotbar" -> this.handleHotbar(teacher);
            case "togglepvp" -> this.handleTogglePvp(teacher, args);
            case "setspawner" -> this.handleSetSpawner(teacher);
            case "resettimer" -> this.handleResetTimer(teacher);
            
            // Phase 6 commands (stubbed for now)
            case "function" -> this.handleFunction(teacher, args);
            case "toggle" -> this.handleToggle(teacher, args);
            case "toggleemergencylock" -> this.handleToggleEmergencyLockExplicit(teacher, args);
            case "toggleknightslock" -> this.handleToggleKnightsLockExplicit(teacher, args);
            case "message" -> this.handleMessage(teacher, args);
            case "togglehidenames" -> this.handleToggleHideNames(teacher, args);
            case "stopsound" -> this.handleStopSound(teacher);
            
            // Phase 8 commands (stubbed for now)
            case "fulllobby" -> this.handleFullLobby(teacher, args);
            case "fulllobbyconfirm" -> this.handleFullLobbyConfirm(teacher, args);
            case "lessoncommandprompt" -> this.handleLessonCommandPrompt(teacher);
            case "lessoncommandchoice" -> this.handleLessonCommandChoice(teacher, args);
            case "abortcommand" -> this.handleAbortCommand(teacher);
            case "cancelautomation" -> this.handleCancelAutomation(teacher);
            case "gamemode" -> this.handleGamemode(teacher, args);
            case "releaseisolation" -> this.handleReleaseIsolation(teacher, args);
            case "excellentround" -> this.handleExcellentRound(teacher);
            case "cancelexcellent" -> this.handleCancelExcellent(teacher);
            case "heal" -> this.handleHeal(teacher);
            
            // Question arena commands
            case "question" -> this.handleQuestion(teacher, args);
            case "answerquestion" -> this.handleAnswerQuestion(teacher);
            
            // Options arena commands
            case "options" -> this.handleOptions(teacher, args);
            case "answeroptions" -> this.handleAnswerOptions(teacher);
            
            // Silence mode
            case "silence" -> this.handleSilence(teacher, args);
            
            default -> teacher.sendMessage(ChatColor.YELLOW + "פקודת משנה לא ידועה. הרץ /lesson לעזרה.");
        }

        return true;
    }

    private void showHelp(Player teacher) {
        teacher.sendMessage(ChatColor.YELLOW + "Lesson command help (categories):");

        teacher.sendMessage("");
        teacher.sendMessage(ChatColor.GOLD + "Lesson control:");
        teacher.sendMessage(ChatColor.GRAY + "/lesson start <id> real [players...] - Start a new lesson");
        teacher.sendMessage(ChatColor.GRAY + "/lesson completelesson [note] - Complete the current lesson");
        teacher.sendMessage(ChatColor.GRAY + "/lesson book - Open the lesson book");
        teacher.sendMessage(ChatColor.GRAY + "/lesson nextstep - Move to the next step");
        teacher.sendMessage(ChatColor.GRAY + "/lesson previousstep - Go back to the previous step");
        teacher.sendMessage(ChatColor.GRAY + "/lesson resettimer - Reset the current step timer");

        teacher.sendMessage("");
        teacher.sendMessage(ChatColor.GOLD + "Student management:");
        teacher.sendMessage(ChatColor.GRAY + "/lesson next - Select the next student");
        teacher.sendMessage(ChatColor.GRAY + "/lesson startcycle - Start the next-student cycle");
        teacher.sendMessage(ChatColor.GRAY + "/lesson addplayer <player> [note] - Add a player to the lesson");
        teacher.sendMessage(ChatColor.GRAY + "/lesson removeplayer <player> [note] - Remove a player from the lesson");
        teacher.sendMessage(ChatColor.GRAY + "/lesson playercontrol <player> <note|goal|achievement|feedback|reward> <value> [note] - Log player control data");

        teacher.sendMessage("");
        teacher.sendMessage(ChatColor.GOLD + "Macros & world functions:");
        teacher.sendMessage(ChatColor.GRAY + "/lesson function <macro...> - Run a macro (night, day, rain, etc.)");
        teacher.sendMessage(ChatColor.GRAY + "/lesson function monster <type> <amount> <small|normal|big|huge> - Spawn monsters");
        teacher.sendMessage(ChatColor.GRAY + "/lesson function firework <type> - Spawn firework");
        teacher.sendMessage(ChatColor.GRAY + "/lesson function gamemode <teacher|students|both> <mode> - Set gamemode");
        teacher.sendMessage(ChatColor.GRAY + "/lesson function sounds <sound> - Play a soundboard sound");

        teacher.sendMessage("");
        teacher.sendMessage(ChatColor.GOLD + "Safety & combat:");
        teacher.sendMessage(ChatColor.GRAY + "/lesson togglepvp (true/false) - Toggle PVP between students");
        teacher.sendMessage(ChatColor.GRAY + "/lesson toggle emergency lock <true|false> - Emergency lock");
        teacher.sendMessage(ChatColor.GRAY + "/lesson toggle circle of knights <true|false> - Circle of knights");

        teacher.sendMessage("");
        teacher.sendMessage(ChatColor.GOLD + "Teleport & spawn:");
        teacher.sendMessage(ChatColor.GRAY + "/lesson setspawner - Set the lesson respawn spawner");
        teacher.sendMessage(ChatColor.GRAY + "/setserverspawnpoint - Set the global server spawnpoint");

        teacher.sendMessage("");
        teacher.sendMessage(ChatColor.GOLD + "Question Arena:");
        teacher.sendMessage(ChatColor.GRAY + "/lesson question [פקודות_פרס] \"שאלה\" \"נכון\" \"שגוי\" ... - Start question");
        teacher.sendMessage(ChatColor.GRAY + "  דוגמה: /lesson question [minecraft:give @s golden_apple 1] \"שאלה\" \"נכון\" \"שגוי\"");
        teacher.sendMessage(ChatColor.GRAY + "/lesson answerQuestion - Reveal answers and check who got it right");

        teacher.sendMessage("");
        teacher.sendMessage(ChatColor.GOLD + "Options Arena:");
        teacher.sendMessage(ChatColor.GRAY + "/lesson options \"תווית1\" [פקודה,פקודה], \"תווית2\" [פקודה] ... - Create options");
        teacher.sendMessage(ChatColor.GRAY + "/lesson answerOptions - Execute commands for each student's choice");

        teacher.sendMessage("");
        teacher.sendMessage(ChatColor.GOLD + "Utilities & configuration:");
        teacher.sendMessage(ChatColor.GRAY + "/lesson gamemode <player> <mode> - Set player's custom gamemode");
        teacher.sendMessage(ChatColor.GRAY + "/lesson reload - Reload lessons and JSON configuration files");
        teacher.sendMessage(ChatColor.GRAY + "/lesson hotbar - Reload the teacher's lesson hotbar items");
        teacher.sendMessage(ChatColor.GRAY + "/lesson message <size> <color> <title> - Show a title message");
        teacher.sendMessage(ChatColor.GRAY + "/lesson togglehidenames (true/false) - Hide/show participant names");
        teacher.sendMessage(ChatColor.GRAY + "/lesson stopsound - Stop the current soundboard sound");
    }

    private void handleStart(Player teacher, String[] args) {
        if (this.lessonService.getSession(teacher.getUniqueId()).isPresent()) {
            teacher.sendMessage(ChatColor.RED + "יש כבר שיעור פעיל. סיים אותו קודם עם /lesson completelesson.");
            return;
        }

        if (args.length < 4) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson start <מזהה_שיעור> next <group_id>");
            teacher.sendMessage(ChatColor.GRAY + "  מזהה_שיעור = מספר השיעור");
            teacher.sendMessage(ChatColor.GRAY + "  group_id = מזהה קבוצה או 0 לשיעור ריק");
            return;
        }

        Optional<Integer> lessonIdOpt = this.parseLessonId(args[1]);
        if (lessonIdOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "מזהה שיעור לא תקין. חייב להיות מספר בין 1 ל-99999");
            return;
        }

        int lessonId = lessonIdOpt.get();
        
        if (!"next".equalsIgnoreCase(args[2])) {
            teacher.sendMessage(ChatColor.RED + "מצב לא תקין. חייב להיות 'next'");
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson start <מזהה_שיעור> next <group_id>");
            return;
        }

        String groupIdArg = args[3];
        this.handleStartWithGroup(teacher, lessonId, groupIdArg);
    }
    
    /**
     * Handle start with lesson ID and group: /lesson start <lesson_id> next <group_id>
     */
    private void handleStartWithGroup(Player teacher, int lessonId, String groupIdArg) {
        // Get the group manager from the plugin
        GroupManager groupManager = null;
        if (this.plugin instanceof OverheadCursorPlugin overheadPlugin) {
            groupManager = overheadPlugin.getGroupManager();
        }
        
        if (groupManager == null) {
            teacher.sendMessage(ChatColor.RED + "שגיאה פנימית: לא ניתן לגשת למנהל הקבוצות");
            return;
        }
        
        // Check if it's an empty lesson (group_id = "0")
        boolean isEmptyLesson = groupIdArg.equals("0");
        
        if (!isEmptyLesson && !groupManager.groupExists(groupIdArg)) {
            teacher.sendMessage(ChatColor.RED + "קבוצה '" + groupIdArg + "' לא קיימת.");
            teacher.sendMessage(ChatColor.GRAY + "השתמש ב-/overhead listgroups לראות קבוצות קיימות.");
            teacher.sendMessage(ChatColor.GRAY + "או השתמש ב-0 כדי להתחיל שיעור ריק.");
            return;
        }
        
        Optional<Lesson> lessonOpt = this.lessonRepository.findById(lessonId);
        if (lessonOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "שיעור עם מזהה " + lessonId + " לא נמצא");
            return;
        }
        
        Lesson lesson = lessonOpt.get();
        Mode mode = Mode.REAL;
        
        // Get players from group (or empty list for group "0")
        ArrayList<Player> onlineStudents = new ArrayList<>();
        Set<UUID> groupPlayerIds = isEmptyLesson ? Collections.emptySet() : groupManager.getPlayersInGroup(groupIdArg);
        
        for (UUID playerId : groupPlayerIds) {
            if (playerId.equals(teacher.getUniqueId())) {
                continue; // Don't add teacher as student
            }
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                onlineStudents.add(player);
            }
        }
        
        try {
            // Start the lesson with online students
            this.lessonService.startLesson(teacher, lesson, onlineStudents, mode);
            
            // Store the group ID in the session for auto-joining offline players
            this.lessonService.setLessonGroupId(teacher.getUniqueId(), isEmptyLesson ? null : groupIdArg);
            
            this.lessonService.giveTeacherHotbar(teacher);
            
            // Report to teacher
            int totalInGroup = groupPlayerIds.size();
            int onlineCount = onlineStudents.size();
            int offlineCount = totalInGroup - onlineCount - (groupPlayerIds.contains(teacher.getUniqueId()) ? 1 : 0);
            
            if (isEmptyLesson) {
                teacher.sendMessage(ChatColor.GREEN + "התחיל שיעור ריק: '" + lesson.getName() + "'");
                teacher.sendMessage(ChatColor.GRAY + "הוסף תלמידים עם /lesson addplayer");
            } else {
                teacher.sendMessage(ChatColor.GREEN + "התחיל שיעור '" + lesson.getName() + "' עם קבוצה '" + groupIdArg + "'");
                teacher.sendMessage(ChatColor.GRAY + "מחוברים: " + onlineCount + " | לא מחוברים: " + offlineCount);
                if (offlineCount > 0) {
                    teacher.sendMessage(ChatColor.GRAY + "תלמידים לא מחוברים יצטרפו אוטומטית כשיתחברו.");
                }
            }
        } catch (IllegalStateException e) {
            teacher.sendMessage(ChatColor.RED + "שגיאה: " + e.getMessage());
        } catch (Exception e) {
            this.plugin.getLogger().severe("Unexpected error starting lesson: " + e.getMessage());
            teacher.sendMessage(ChatColor.RED + "שגיאה פנימית. בדוק את לוג השרת");
        }
    }

    private void handleBook(Player teacher) {
        this.lessonService.openLessonBook(teacher);
    }

    private void handleNextStep(Player teacher, String[] args) {
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty() || sessionOpt.get().getLesson() == null) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }

        this.lessonService.nextStep(teacher.getUniqueId(), "");
    }

    private void handlePreviousStep(Player teacher) {
        this.lessonService.previousStep(teacher.getUniqueId());
        teacher.sendMessage(ChatColor.AQUA + "חזרת שלב");
        this.lessonService.getSession(teacher.getUniqueId())
            .ifPresent(session -> this.lessonService.openLessonBook(teacher));
    }

    private void handleCompleteLesson(Player teacher, String[] args) {
        if (this.lessonService.getSession(teacher.getUniqueId()).isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל");
            return;
        }

        StringBuilder noteBuilder = new StringBuilder();
        if (args.length > 1) {
            for (int i = 1; i < args.length; ++i) {
                if (noteBuilder.length() > 0) {
                    noteBuilder.append(" ");
                }
                noteBuilder.append(args[i]);
            }
        }

        String note = noteBuilder.length() > 0 ? noteBuilder.toString() : "";

        this.lessonService.endLesson(teacher.getUniqueId(), true, note);
        if (!note.isEmpty()) {
            teacher.sendMessage(ChatColor.GREEN + "השיעור הושלם עם הערה: " + note);
        } else {
            teacher.sendMessage(ChatColor.GREEN + "השיעור הושלם.");
        }
    }

    private void handleReload(Player teacher) {
        this.plugin.reloadConfig();

        this.lessonRepository.loadAsync().thenAccept(count -> 
            teacher.sendMessage(ChatColor.GREEN + "נטענו מחדש " + count + " שיעורים מ-JSON.")
        ).exceptionally(ex -> {
            teacher.sendMessage(ChatColor.RED + "טעינת שיעורים נכשלה. בדוק את הקובץ ביומן.");
            return null;
        });

        // Reload other repositories if they exist
        if (this.externalCommsRepository != null) this.externalCommsRepository.load();
        if (this.itemCommandsRepository != null) this.itemCommandsRepository.load();
        if (this.schematicCommandsRepository != null) this.schematicCommandsRepository.load();
        if (this.mapLocationsRepository != null) this.mapLocationsRepository.load();
        if (this.lessonCommandsRepository != null) this.lessonCommandsRepository.load();
        if (this.initialCommandsRepository != null) this.initialCommandsRepository.load();
        if (this.soundboardRepository != null) this.soundboardRepository.load();
        
        teacher.sendMessage(ChatColor.GREEN + "נטענו מחדש כל קבצי התצורה");
    }

    // ==================== Phase 5 Commands (Student Management) ====================

    private void handleNextStudent(Player teacher) {
        this.lessonService.nextStudent(teacher.getUniqueId());
    }

    private void handleStartCycle(Player teacher) {
        this.lessonService.nextStudent(teacher.getUniqueId());
        teacher.sendMessage(ChatColor.GREEN + "התחלת סבב התלמיד הבא");
    }

    private void handleAddPlayer(Player teacher, String[] args) {
        if (args.length < 2) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson addplayer <שחקן> [הערה]");
            return;
        }

        Optional<Player> targetOpt = this.findPlayerByName(args[1]);
        if (targetOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "שחקן '" + args[1] + "' לא נמצא או לא מחובר.");
            return;
        }
        Player target = targetOpt.get();

        String note = args.length >= 3 ? String.join(" ", Arrays.copyOfRange(args, 2, args.length)) : "";
        this.lessonService.addPlayer(teacher.getUniqueId(), target.getUniqueId(), note);
        teacher.sendMessage(ChatColor.GREEN + "הוספת שחקן " + target.getName());
    }

    private void handleRemovePlayer(Player teacher, String[] args) {
        if (args.length < 2) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson removeplayer <שחקן> [הערה]");
            return;
        }

        Optional<Player> targetOpt = this.findPlayerByName(args[1]);
        if (targetOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "שחקן '" + args[1] + "' לא נמצא או לא מחובר.");
            return;
        }
        Player target = targetOpt.get();

        String note = args.length >= 3 ? String.join(" ", Arrays.copyOfRange(args, 2, args.length)) : "";
        this.lessonService.removePlayer(teacher.getUniqueId(), target.getUniqueId(), note);
        teacher.sendMessage(ChatColor.GREEN + "הסרת שחקן " + target.getName());
    }

    private void handlePlayerControl(Player teacher, String[] args) {
        if (args.length < 4) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson playercontrol <שחקן> <note|goal|achievement|feedback|reward> <ערך> [הערה]");
            return;
        }

        Optional<Player> targetOpt = this.findPlayerByName(args[1]);
        if (targetOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "שחקן '" + args[1] + "' לא נמצא או לא מחובר.");
            return;
        }
        Player target = targetOpt.get();

        String function = args[2];
        String value = args[3];

        StringBuilder noteBuilder = new StringBuilder();
        if (args.length > 4) {
            for (int i = 4; i < args.length; ++i) {
                if (noteBuilder.length() > 0) {
                    noteBuilder.append(" ");
                }
                noteBuilder.append(args[i]);
            }
        }

        String note = noteBuilder.toString();
        this.lessonService.logPlayerControl(teacher.getUniqueId(), target.getUniqueId(), function, value, note);
        teacher.sendMessage(ChatColor.GREEN + "בקרת שחקן נשמרה עבור " + target.getName() + 
            (!note.isEmpty() ? " עם הערה: " + note : ""));
    }

    private void handleHotbar(Player teacher) {
        if (this.lessonService.getSession(teacher.getUniqueId()).isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }
        this.lessonService.removeTeacherHotbar(teacher);
        this.lessonService.giveTeacherHotbar(teacher);
        teacher.sendMessage(ChatColor.GREEN + "ה-HOTBAR של השיעור נטען מחדש.");
    }

    private void handleTogglePvp(Player teacher, String[] args) {
        if (args.length >= 2) {
            Boolean enabled = this.parseStrictBoolean(args[1]);
            if (enabled == null) {
                teacher.sendMessage(ChatColor.RED + "ערך לא תקין: " + args[1] + " (true|false)");
                return;
            }
            this.lessonService.setPvpEnabled(teacher, enabled);
            return;
        }
        this.lessonService.togglePvp(teacher);
    }

    private void handleSilence(Player teacher, String[] args) {
        if (args.length >= 2) {
            Boolean enabled = this.parseStrictBoolean(args[1]);
            if (enabled == null) {
                teacher.sendMessage(ChatColor.RED + "ערך לא תקין: " + args[1] + " (true|false)");
                return;
            }
            this.lessonService.setSilence(teacher, enabled);
            return;
        }
        this.lessonService.toggleSilence(teacher);
    }

    private void handleSetSpawner(Player teacher) {
        this.lessonService.setLessonSpawner(teacher);
    }

    private void handleResetTimer(Player teacher) {
        this.lessonService.resetCurrentStepTimer(teacher.getUniqueId());
        teacher.sendMessage(ChatColor.GREEN + "טיימר אופס");
    }

    // ==================== Phase 6 Commands (Macros & World Functions) ====================

    private void handleFunction(Player teacher, String[] args) {
        if (args.length < 2) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson function <macro...>");
            teacher.sendMessage(ChatColor.YELLOW + "       /lesson function monster <type> <amount> <small|normal|big|huge>");
            teacher.sendMessage(ChatColor.YELLOW + "       /lesson function firework <type>");
            teacher.sendMessage(ChatColor.YELLOW + "       /lesson function gamemode <teacher|students|both> <mode>");
            teacher.sendMessage(ChatColor.YELLOW + "       /lesson function sounds <sound>");
            teacher.sendMessage(ChatColor.YELLOW + "       /lesson function displayTime <true|false>");
            return;
        }

        String mode = args[1].toLowerCase(Locale.ROOT);
        switch (mode) {
            case "monster" -> handleFunctionMonster(teacher, args);
            case "firework" -> handleFunctionFirework(teacher, args);
            case "gamemode" -> handleFunctionGamemode(teacher, args);
            case "sounds" -> handleFunctionSounds(teacher, args);
            case "displaytime" -> handleFunctionDisplayTime(teacher, args);
            default -> {
                // Try to run as a macro
                String action = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                this.lessonService.runMacro(teacher, action);
            }
        }
    }
    
    private void handleFunctionDisplayTime(Player teacher, String[] args) {
        if (args.length < 3) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson function displayTime <true|false>");
            return;
        }
        
        Boolean enabled = this.parseStrictBoolean(args[2]);
        if (enabled == null) {
            teacher.sendMessage(ChatColor.RED + "ערך לא תקין: " + args[2] + " (true|false)");
            return;
        }
        
        this.lessonService.setTimerDisplay(teacher, enabled);
    }

    private void handleFunctionMonster(Player teacher, String[] args) {
        if (args.length < 5) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson function monster <type> <amount> <small|normal|big|huge>");
            return;
        }

        String typeToken = args[2].toLowerCase(Locale.ROOT);
        String macro = switch (typeToken) {
            case "zombie", "zombies" -> MacroType.ZOMBIE_APOCALYPSE.getCommandString();
            case "cow", "cows" -> MacroType.COW_APOCALYPSE.getCommandString();
            case "chicken", "chickens" -> MacroType.CHICKEN_APOCALYPSE.getCommandString();
            case "skeleton", "skeletons" -> MacroType.SKELETON_APOCALYPSE.getCommandString();
            case "creeper", "creepers" -> MacroType.CREEPER_APOCALYPSE.getCommandString();
            case "pig", "pigs" -> MacroType.PIG_APOCALYPSE.getCommandString();
            case "pillager", "pillagers" -> MacroType.PILLAGER_APOCALYPSE.getCommandString();
            case "silverfish" -> MacroType.SILVERFISH_APOCALYPSE.getCommandString();
            case "villager", "villagers" -> MacroType.VILLAGER_APOCALYPSE.getCommandString();
            case "ghast", "ghasts" -> MacroType.GHAST_APOCALYPSE.getCommandString();
            case "blaze", "blazes" -> MacroType.BLAZE_APOCALYPSE.getCommandString();
            case "enderman", "endermen" -> MacroType.ENDERMAN_APOCALYPSE.getCommandString();
            default -> {
                teacher.sendMessage(ChatColor.RED + "סוג מפלצת לא מוכר: " + args[2]);
                yield null;
            }
        };

        if (macro == null) return;

        int count;
        try {
            count = Integer.parseInt(args[3]);
        } catch (NumberFormatException ex) {
            teacher.sendMessage(ChatColor.RED + "כמות לא תקינה: " + args[3]);
            return;
        }
        if (count <= 0) {
            teacher.sendMessage(ChatColor.RED + "כמות חייבת להיות גדולה מ-0");
            return;
        }

        String sizeToken = args[4].toLowerCase(Locale.ROOT);
        MacroService.MonsterSize size = switch (sizeToken) {
            case "small" -> MacroService.MonsterSize.SMALL;
            case "normal" -> MacroService.MonsterSize.NORMAL;
            case "big" -> MacroService.MonsterSize.BIG;
            case "huge" -> MacroService.MonsterSize.HUGE;
            default -> {
                teacher.sendMessage(ChatColor.RED + "גודל לא מוכר: " + args[4] + " (small|normal|big|huge)");
                yield null;
            }
        };

        if (size != null) {
            this.lessonService.runMonsterMacro(teacher, macro, count, size);
        }
    }

    private void handleFunctionFirework(Player teacher, String[] args) {
        if (args.length < 3) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson function firework <rainbow|star|creeper|burst|large|double|complex|ultra>");
            return;
        }

        String typeToken = args[2].toLowerCase(Locale.ROOT);
        switch (typeToken) {
            case "rainbow" -> {
                this.lessonService.spawnRainbowFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק קשת!");
            }
            case "star" -> {
                this.lessonService.spawnStarFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק כוכב!");
            }
            case "creeper" -> {
                this.lessonService.spawnCreeperFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק קריפר!");
            }
            case "burst" -> {
                this.lessonService.spawnBurstFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק פיצוץ!");
            }
            case "large" -> {
                this.lessonService.spawnLargeFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק גדול!");
            }
            case "double" -> {
                this.lessonService.spawnDoubleFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק כפול!");
            }
            case "complex" -> {
                this.lessonService.spawnComplexFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק מורכב!");
            }
            case "ultra" -> {
                this.lessonService.spawnUltraFirework(teacher);
                teacher.sendMessage(ChatColor.GREEN + "זיקוק על!");
            }
            default -> teacher.sendMessage(ChatColor.RED + "סוג זיקוק לא מוכר: " + args[2]);
        }
    }

    private void handleFunctionGamemode(Player teacher, String[] args) {
        if (args.length < 4) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson function gamemode <teacher|students|both> <survival|creative|adventure>");
            return;
        }

        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }
        LessonSession session = sessionOpt.get();

        String scopeToken = args[2].toLowerCase(Locale.ROOT);
        String gamemodeToken = args[3].toLowerCase(Locale.ROOT);

        if (!scopeToken.equals("teacher") && !scopeToken.equals("students") && !scopeToken.equals("both")) {
            teacher.sendMessage(ChatColor.RED + "ערך לא תקין: " + args[2] + " (teacher|students|both)");
            return;
        }

        if (!this.isValidCustomGamemodeToken(gamemodeToken)) {
            teacher.sendMessage(ChatColor.RED + "מצב משחק לא תקין. חייב להיות 'survival', 'creative' או 'adventure'");
            return;
        }

        CustomGameMode customMode = switch (gamemodeToken) {
            case "survival" -> CustomGameMode.SURVIVAL;
            case "creative" -> CustomGameMode.CREATIVE;
            case "adventure" -> CustomGameMode.ADVENTURE;
            default -> null;
        };

        if (customMode == null) {
            teacher.sendMessage(ChatColor.RED + "מצב משחק לא תקין.");
            return;
        }

        boolean affectTeacher = scopeToken.equals("teacher") || scopeToken.equals("both");
        boolean affectStudents = scopeToken.equals("students") || scopeToken.equals("both");

        if (affectTeacher) {
            teacher.setGameMode(customMode.toBukkitGameMode());
            teacher.sendMessage(ChatColor.GREEN + "מצב המשחק שלך הוגדר ל: " + customMode.getDisplayName());
        }

        if (affectStudents) {
            for (UUID studentId : session.getStudents()) {
                Player student = Bukkit.getPlayer(studentId);
                if (student == null || !student.isOnline()) {
                    continue;
                }
                this.lessonService.setPlayerCustomGamemode(studentId, customMode);
                student.sendMessage(ChatColor.GREEN + "מצב המשחק שלך הוגדר ל: " + customMode.getDisplayName());
            }
            teacher.sendMessage(ChatColor.GREEN + "מצב המשחק של התלמידים הוגדר ל: " + customMode.getDisplayName());
        }
    }

    private void handleFunctionSounds(Player teacher, String[] args) {
        if (args.length < 3) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson function sounds <sound>");
            
            List<String> ids = this.getSoundboardSoundIds();
            if (!ids.isEmpty()) {
                teacher.sendMessage(ChatColor.GRAY + "סאונדים קיימים: " + String.join(", ", ids));
            } else {
                teacher.sendMessage(ChatColor.GRAY + "לא נמצאו סאונדים ב-lessons/Soundboard.json");
            }
            return;
        }

        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }
        LessonSession session = sessionOpt.get();

        String soundIdOrKey = args[2];
        SoundboardSound sound = this.findSoundboardSoundById(soundIdOrKey);

        String soundKey;
        float volume;
        float pitch;
        String display;

        if (sound != null && sound.getSound() != null && !sound.getSound().trim().isEmpty()) {
            soundKey = sound.getSound().trim();
            volume = sound.getVolumeOrDefault(1.0f);
            pitch = sound.getPitchOrDefault(1.0f);
            display = sound.getName() != null && !sound.getName().trim().isEmpty() ? sound.getName().trim() : soundIdOrKey;
        } else {
            soundKey = soundIdOrKey.trim();
            if (soundKey.isEmpty()) {
                teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson function sounds <sound>");
                return;
            }
            volume = 1.0f;
            pitch = 1.0f;
            display = soundKey;
        }

        // Stop any previously-active sound for this lesson
        String previous = this.lessonService.getActiveSoundboardSound(teacher.getUniqueId());
        if (previous != null && !previous.trim().isEmpty() && !previous.equalsIgnoreCase(soundKey)) {
            teacher.stopSound(previous);
            for (UUID sid : session.getStudents()) {
                Player student = teacher.getServer().getPlayer(sid);
                if (student == null || !student.isOnline()) continue;
                student.stopSound(previous);
            }
        }

        teacher.playSound(teacher.getLocation(), soundKey, volume, pitch);
        for (UUID sid : session.getStudents()) {
            Player student = teacher.getServer().getPlayer(sid);
            if (student == null || !student.isOnline()) continue;
            student.playSound(student.getLocation(), soundKey, volume, pitch);
        }

        this.lessonService.setActiveSoundboardSound(teacher.getUniqueId(), soundKey);
        teacher.sendMessage(ChatColor.GREEN + "השמעת סאונד: " + display);
    }

    private void handleToggle(Player teacher, String[] args) {
        if (args.length < 2) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson toggle emergency lock <true|false>");
            teacher.sendMessage(ChatColor.YELLOW + "       /lesson toggle circle of knights <true|false>");
            return;
        }

        if (args.length >= 4 && args[1].equalsIgnoreCase("emergency") && args[2].equalsIgnoreCase("lock")) {
            Boolean enabled = this.parseStrictBoolean(args[3]);
            if (enabled == null) {
                teacher.sendMessage(ChatColor.RED + "ערך לא תקין: " + args[3] + " (true|false)");
                return;
            }
            this.lessonService.setEmergencyLock(teacher, enabled);
            return;
        }

        if (args.length >= 5 && args[1].equalsIgnoreCase("circle") && 
            args[2].equalsIgnoreCase("of") && args[3].equalsIgnoreCase("knights")) {
            Boolean enabled = this.parseStrictBoolean(args[4]);
            if (enabled == null) {
                teacher.sendMessage(ChatColor.RED + "ערך לא תקין: " + args[4] + " (true|false)");
                return;
            }
            this.lessonService.setCircleOfKnights(teacher, enabled);
            return;
        }

        teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson toggle emergency lock <true|false>");
        teacher.sendMessage(ChatColor.YELLOW + "       /lesson toggle circle of knights <true|false>");
    }

    private void handleToggleEmergencyLockExplicit(Player teacher, String[] args) {
        if (args.length != 2) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson toggleemergencylock <true|false>");
            return;
        }
        Boolean enabled = this.parseStrictBoolean(args[1]);
        if (enabled == null) {
            teacher.sendMessage(ChatColor.RED + "ערך לא תקין: " + args[1] + " (true|false)");
            return;
        }
        this.lessonService.setEmergencyLock(teacher, enabled);
    }

    private void handleToggleKnightsLockExplicit(Player teacher, String[] args) {
        if (args.length < 2 || args.length > 3) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson toggleknightslock <true|false> [savePositions]");
            teacher.sendMessage(ChatColor.GRAY + "  true true - הפעל מעגל ושמור מיקומים לפני");
            teacher.sendMessage(ChatColor.GRAY + "  false true - בטל מעגל והחזר למיקומים השמורים");
            teacher.sendMessage(ChatColor.GRAY + "  false false - בטל מעגל וטלפורט למורה");
            return;
        }
        Boolean enabled = this.parseStrictBoolean(args[1]);
        if (enabled == null) {
            teacher.sendMessage(ChatColor.RED + "ערך לא תקין: " + args[1] + " (true|false)");
            return;
        }
        
        // Parse second boolean for savePositions (defaults to false)
        boolean saveOrRestorePositions = false;
        if (args.length >= 3) {
            Boolean saveFlag = this.parseStrictBoolean(args[2]);
            if (saveFlag == null) {
                teacher.sendMessage(ChatColor.RED + "ערך לא תקין: " + args[2] + " (true|false)");
                return;
            }
            saveOrRestorePositions = saveFlag;
        }
        
        this.lessonService.setCircleOfKnightsEx(teacher, enabled, saveOrRestorePositions);
    }

    private void handleMessage(Player teacher, String[] args) {
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל");
            return;
        }

        if (args.length < 4) {
            teacher.sendMessage(ChatColor.YELLOW + "Usage: /lesson message <small | medium | big> <color> <title>");
            return;
        }

        String sizeArg = args[1].toLowerCase(Locale.ROOT);
        if (!sizeArg.equals("small") && !sizeArg.equals("medium") && !sizeArg.equals("big")) {
            teacher.sendMessage(ChatColor.RED + "גודל לא תקין. חייב להיות small, medium או big");
            return;
        }

        String colorArg = args[2];
        ChatColor baseColor;
        try {
            baseColor = ChatColor.valueOf(colorArg.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            teacher.sendMessage(ChatColor.RED + "Available Colors: red, green, blue, yellow, gold, aqua, white");
            return;
        }

        String message = String.join(" ", Arrays.copyOfRange(args, 3, args.length)).trim();
        if (message.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "הודעה לא יכולה להיות ריקה");
            return;
        }

        LessonSession session = sessionOpt.get();

        List<Player> targets = new ArrayList<>();
        targets.add(teacher);
        for (UUID sid : session.getStudents()) {
            Player student = Bukkit.getPlayer(sid);
            if (student != null && student.isOnline() && !targets.contains(student)) {
                targets.add(student);
            }
        }

        int fadeIn = 10;   // 0.5s
        int stay = 100;    // 5s
        int fadeOut = 10;  // 0.5s

        String colored = baseColor + message;

        for (Player target : targets) {
            if (!target.isOnline()) continue;

            switch (sizeArg) {
                case "small" -> target.sendTitle("", colored, fadeIn, stay, fadeOut);
                case "medium" -> target.sendTitle(colored, "", fadeIn, stay, fadeOut);
                case "big" -> target.sendTitle(baseColor + "" + ChatColor.BOLD + message, "", fadeIn, stay, fadeOut);
            }
        }
    }

    private void handleToggleHideNames(Player teacher, String[] args) {
        if (args.length >= 2) {
            Boolean hidden = this.parseStrictBoolean(args[1]);
            if (hidden == null) {
                teacher.sendMessage(ChatColor.RED + "ערך לא תקין: " + args[1] + " (true|false)");
                return;
            }
            this.lessonService.setNametagsHidden(teacher, hidden);
            return;
        }
        this.lessonService.toggleNametags(teacher);
    }

    private void handleStopSound(Player teacher) {
        String active = this.lessonService.getActiveSoundboardSound(teacher.getUniqueId());
        if (active == null || active.trim().isEmpty()) {
            teacher.sendMessage(ChatColor.YELLOW + "אין סאונד פעיל.");
            return;
        }

        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        teacher.stopSound(active);

        if (sessionOpt.isPresent()) {
            LessonSession session = sessionOpt.get();
            for (UUID sid : session.getStudents()) {
                Player student = teacher.getServer().getPlayer(sid);
                if (student == null || !student.isOnline()) continue;
                student.stopSound(active);
            }
        }

        this.lessonService.setActiveSoundboardSound(teacher.getUniqueId(), null);
        teacher.sendMessage(ChatColor.GREEN + "נעצר הסאונד.");
    }

    // ==================== Phase 8 Commands (Full Lobby & Command Prompts) ====================

    private void handleFullLobby(Player teacher, String[] args) {
        if (this.lessonService.hasAnyActiveFullLobbyLesson()) {
            teacher.sendMessage(ChatColor.YELLOW + "כבר קיים שיעור FULLLOBBY פעיל כרגע.");
            return;
        }

        if (args.length < 2) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson fulllobby <id>");
            return;
        }

        Optional<Integer> lessonIdOpt = this.parseLessonId(args[1]);
        if (lessonIdOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "מזהה שיעור לא תקין. חייב להיות מספר בין 1 ל-99999");
            return;
        }

        int lessonId = lessonIdOpt.get();
        if (this.lessonRepository.findById(lessonId).isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "שיעור עם מזהה " + lessonId + " לא נמצא");
            return;
        }

        this.pendingFullLobbyRequests.put(teacher.getUniqueId(), 
            new PendingFullLobbyRequest(lessonId, System.currentTimeMillis()));

        TextComponent base = new TextComponent("האם אתה בטוח שאתה רוצה לעשות שיעור עם כל השחקנים בשרת? - ");
        base.setColor(net.md_5.bungee.api.ChatColor.WHITE);

        TextComponent yes = new TextComponent("כן");
        yes.setColor(net.md_5.bungee.api.ChatColor.GREEN);
        yes.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lesson fulllobbyconfirm yes"));

        TextComponent sep = new TextComponent(" | ");
        sep.setColor(net.md_5.bungee.api.ChatColor.GRAY);

        TextComponent no = new TextComponent("לא");
        no.setColor(net.md_5.bungee.api.ChatColor.RED);
        no.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lesson fulllobbyconfirm no"));

        teacher.spigot().sendMessage(base, yes, sep, no);
    }

    private void handleFullLobbyConfirm(Player teacher, String[] args) {
        if (args.length < 2) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson fulllobbyconfirm <yes|no>");
            return;
        }

        PendingFullLobbyRequest pending = this.pendingFullLobbyRequests.get(teacher.getUniqueId());
        if (pending == null) {
            teacher.sendMessage(ChatColor.YELLOW + "אין בקשת אישור פעילה.");
            return;
        }

        long age = System.currentTimeMillis() - pending.createdAtMs;
        if (age > FULL_LOBBY_CONFIRM_TIMEOUT_MS) {
            this.pendingFullLobbyRequests.remove(teacher.getUniqueId());
            teacher.sendMessage(ChatColor.YELLOW + "האישור פג תוקף. הרץ שוב /lesson fulllobby <id>.");
            return;
        }

        String choice = args[1].toLowerCase(Locale.ROOT);
        if (choice.equals("no")) {
            this.pendingFullLobbyRequests.remove(teacher.getUniqueId());
            teacher.sendMessage(ChatColor.RED + "בוטל.");
            return;
        }

        if (!choice.equals("yes")) {
            teacher.sendMessage(ChatColor.RED + "ערך לא תקין: " + args[1] + " (yes|no)");
            return;
        }

        this.pendingFullLobbyRequests.remove(teacher.getUniqueId());
        this.executeFullLobby(teacher, pending.lessonId);
    }

    private void executeFullLobby(Player teacher, int lessonId) {
        LinkedHashSet<UUID> teacherIdsToEnd = new LinkedHashSet<>();

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (this.lessonService.getSession(p.getUniqueId()).isPresent()) {
                teacherIdsToEnd.add(p.getUniqueId());
            }

            Optional<UUID> teacherForStudentOpt = this.lessonService.findTeacherForStudent(p.getUniqueId());
            if (teacherForStudentOpt.isPresent()) {
                teacherIdsToEnd.add(teacherForStudentOpt.get());
            }
        }

        String note = "Ended via /lesson fulllobby by " + teacher.getName();
        for (UUID tid : teacherIdsToEnd) {
            try {
                this.lessonService.endLesson(tid, true, note);
            } catch (Exception ignored) {}
        }

        Optional<Lesson> lessonOpt = this.lessonRepository.findById(lessonId);
        if (lessonOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "שיעור עם מזהה " + lessonId + " לא נמצא");
            return;
        }
        Lesson lesson = lessonOpt.get();

        ArrayList<Player> students = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            students.add(p);
        }

        try {
            this.lessonService.startLesson(teacher, lesson, students, Mode.REAL);
            this.lessonService.giveTeacherHotbar(teacher);
            this.lessonService.setFullLobbyLesson(teacher.getUniqueId(), true);
        } catch (IllegalStateException e) {
            teacher.sendMessage(ChatColor.RED + e.getMessage());
            return;
        } catch (Exception e) {
            teacher.sendMessage(ChatColor.RED + "שגיאה בהתחלת השיעור עם כל השחקנים.");
            return;
        }

        teacher.sendMessage(ChatColor.GREEN + "התחיל שיעור עם כל השחקנים בשרת: '" + lesson.getName() + "'");
    }

    private void handleLessonCommandPrompt(Player teacher) {
        if (this.lessonService.getSession(teacher.getUniqueId()).isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }

        if (this.lessonCommandsRepository == null || this.lessonCommandsRepository.getConfig() == null) {
            teacher.sendMessage(ChatColor.RED + "לא נטענו פקודות לשיעור (lessongui.json).");
            return;
        }

        Optional<LessonGuiCommand> nextOpt;
        if (this.lessonService.hasPendingLessonCommandPrompt(teacher.getUniqueId())) {
            nextOpt = this.lessonService.peekPendingLessonCommand(teacher.getUniqueId(), this.lessonCommandsRepository.getConfig());
        } else {
            nextOpt = this.lessonService.beginNextLessonCommandPrompt(teacher.getUniqueId(), this.lessonCommandsRepository.getConfig());
        }
        if (nextOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.YELLOW + "אין עוד פקודות לשיעור הזה.");
            return;
        }

        // Open GUI instead of chat-based clickable text
        if (this.lessonCommandPromptGui != null) {
            teacher.openInventory(this.lessonCommandPromptGui.build(nextOpt.get()));
        } else {
            // Fallback to chat-based if GUI not set
            TextComponent base = new TextComponent("איך עבר השלב? - ");
            base.setColor(net.md_5.bungee.api.ChatColor.WHITE);

            TextComponent cancel = new TextComponent("בטל");
            cancel.setColor(net.md_5.bungee.api.ChatColor.RED);
            cancel.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lesson lessoncommandchoice cancel"));

            TextComponent sep1 = new TextComponent(" | ");
            sep1.setColor(net.md_5.bungee.api.ChatColor.GRAY);

            TextComponent bad = new TextComponent("לא טוב");
            bad.setColor(net.md_5.bungee.api.ChatColor.GOLD);
            bad.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lesson lessoncommandchoice bad"));

            TextComponent sep2 = new TextComponent(" | ");
            sep2.setColor(net.md_5.bungee.api.ChatColor.GRAY);

            TextComponent good = new TextComponent("טוב");
            good.setColor(net.md_5.bungee.api.ChatColor.GREEN);
            good.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lesson lessoncommandchoice good"));

            teacher.spigot().sendMessage(base, cancel, sep1, bad, sep2, good);
        }
    }

    private void handleLessonCommandChoice(Player teacher, String[] args) {
        if (args.length < 2) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson lessoncommandchoice <cancel|bad|good>");
            return;
        }

        if (this.lessonCommandsRepository == null || this.lessonCommandsRepository.getConfig() == null) {
            teacher.sendMessage(ChatColor.RED + "לא נטענו פקודות לשיעור (lessongui.json).");
            return;
        }

        String choice = args[1].toLowerCase(Locale.ROOT);
        boolean isCancel = choice.equals("cancel");
        boolean isBad = choice.equals("bad");
        boolean isGood = choice.equals("good");
        if (!isCancel && !isBad && !isGood) {
            teacher.sendMessage(ChatColor.RED + "ערך לא תקין: " + args[1] + " (cancel|bad|good)");
            return;
        }

        if (isCancel) {
            Optional<LessonGuiCommand> entryOpt = this.lessonService.cancelPendingLessonCommand(teacher.getUniqueId(), this.lessonCommandsRepository.getConfig());
            if (entryOpt.isEmpty()) {
                teacher.sendMessage(ChatColor.YELLOW + "אין פקודת שיעור בהמתנה.");
                return;
            }
            LessonGuiCommand entry = entryOpt.get();
            teacher.sendMessage(ChatColor.RED + "בוטל: " + entry.getName());
            return;
        }

        Optional<LessonGuiCommand> entryOpt = this.lessonService.consumePendingLessonCommand(teacher.getUniqueId(), this.lessonCommandsRepository.getConfig());
        if (entryOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.YELLOW + "אין פקודת שיעור בהמתנה.");
            return;
        }

        LessonGuiCommand entry = entryOpt.get();
        this.runLessonGuiCommandEntry(teacher, entry);
    }

    private void runLessonGuiCommandEntry(Player teacher, LessonGuiCommand entry) {
        List<String> commands = entry.getCommands();
        if (commands == null || commands.isEmpty()) {
            return;
        }

        teacher.sendMessage(ChatColor.GREEN + "בוצעה פקודת שיעור: " + entry.getName());

        long delayTicks = 0L;
        for (String raw : commands) {
            if (raw == null) {
                continue;
            }

            String command = raw.trim();
            if (command.isEmpty()) {
                continue;
            }

            if (command.toLowerCase(Locale.ROOT).startsWith("wait")) {
                String numberPart = command.substring(4).trim();
                if (!numberPart.isEmpty()) {
                    try {
                        int seconds = Integer.parseInt(numberPart);
                        if (seconds > 0) {
                            delayTicks += seconds * 20L;
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
                continue;
            }

            String toExecute = command.startsWith("/") ? command.substring(1) : command;
            long finalDelayTicks = delayTicks;

            BukkitTask task = new BukkitRunnable() {
                @Override
                public void run() {
                    if (!teacher.isOnline()) {
                        return;
                    }
                    teacher.performCommand(toExecute);
                }
            }.runTaskLater(this.plugin, finalDelayTicks);

            this.lessonService.registerLessonCommandScheduledTask(teacher.getUniqueId(), task);
        }
    }

    private void handleAbortCommand(Player teacher) {
        boolean aborted = this.lessonService.abortLessonCommandSequence(teacher);
        if (!aborted) {
            teacher.sendMessage(ChatColor.YELLOW + "אין רצף פקודות פעיל לביטול.");
        }
    }
    
    private void handleCancelAutomation(Player teacher) {
        teacher.sendMessage(ChatColor.RED + "האוטומציה בוטלה.");
    }
    
    private void handleReleaseIsolation(Player teacher, String[] args) {
        if (args.length < 2) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson releaseisolation <studentId>");
            return;
        }
        
        UUID studentId;
        try {
            studentId = UUID.fromString(args[1]);
        } catch (IllegalArgumentException e) {
            teacher.sendMessage(ChatColor.RED + "מזהה תלמיד לא תקין.");
            return;
        }
        
        this.lessonService.releaseIsolation(teacher, studentId);
    }

    // ==================== Excellent Round Command ====================

    private void handleExcellentRound(Player teacher) {
        if (this.lessonService.getSession(teacher.getUniqueId()).isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל. התחל שיעור קודם.");
            return;
        }
        
        this.excellentRoundService.startExcellentRound(teacher);
    }

    private void handleCancelExcellent(Player teacher) {
        this.excellentRoundService.cancelExcellentSelection(teacher);
    }

    // ==================== Heal Command ====================

    private void handleHeal(Player teacher) {
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }

        LessonSession session = sessionOpt.get();
        int healedCount = 0;

        // Heal the teacher
        teacher.setHealth(teacher.getMaxHealth());
        teacher.setFoodLevel(20);
        teacher.setSaturation(20.0f);
        healedCount++;

        // Heal all students
        for (UUID studentId : session.getStudents()) {
            Player student = Bukkit.getPlayer(studentId);
            if (student != null && student.isOnline()) {
                student.setHealth(student.getMaxHealth());
                student.setFoodLevel(20);
                student.setSaturation(20.0f);
                healedCount++;
            }
        }

        teacher.sendMessage(ChatColor.GREEN + "ריפוי הושלם! " + healedCount + " שחקנים קיבלו בריאות ואוכל מלא.");
    }

    /**
     * Get the ExcellentRoundService for external access (e.g., GUI listeners).
     */
    public ExcellentRoundService getExcellentRoundService() {
        return this.excellentRoundService;
    }

    // ==================== Gamemode Command ====================

    private void handleGamemode(Player teacher, String[] args) {
        if (args.length != 3) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson gamemode <שחקן> <survival | creative | adventure>");
            return;
        }

        Optional<Player> targetOpt = this.findPlayerByName(args[1]);
        if (targetOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "שחקן '" + args[1] + "' לא נמצא או לא מחובר");
            return;
        }
        Player target = targetOpt.get();

        String gamemodeStr = args[2].toLowerCase();
        CustomGameMode gamemode = switch (gamemodeStr) {
            case "survival" -> CustomGameMode.SURVIVAL;
            case "creative" -> CustomGameMode.CREATIVE;
            case "adventure" -> CustomGameMode.ADVENTURE;
            default -> {
                teacher.sendMessage(ChatColor.RED + "מצב משחק לא תקין. חייב להיות 'survival', 'creative' או 'adventure'");
                yield null;
            }
        };

        if (gamemode == null) return;

        this.lessonService.setPlayerCustomGamemode(target.getUniqueId(), gamemode);
        teacher.sendMessage(ChatColor.GREEN + "הגדרת מצב משחק של " + target.getName() + " ל: " + gamemode.getDisplayName());
        target.sendMessage(ChatColor.GREEN + "מצב המשחק שלך הוגדר ל: " + gamemode.getDisplayName());
    }

    private void handleSetServerSpawnpoint(Player teacher) {
        Location location = teacher.getLocation();
        this.plugin.getConfig().set("serverSpawnpoint.world", location.getWorld().getName());
        this.plugin.getConfig().set("serverSpawnpoint.x", location.getX());
        this.plugin.getConfig().set("serverSpawnpoint.y", location.getY());
        this.plugin.getConfig().set("serverSpawnpoint.z", location.getZ());
        this.plugin.getConfig().set("serverSpawnpoint.yaw", location.getYaw());
        this.plugin.getConfig().set("serverSpawnpoint.pitch", location.getPitch());
        this.plugin.saveConfig();
        teacher.sendMessage(ChatColor.GREEN + "נקודת ההתחלה של השרת נקבעה למיקומך הנוכחי!");
    }

    // ==================== Question Arena ====================

    /**
     * Handle /lesson question [reward_commands] "question" "correct" "wrong1" "wrong2" ...
     * Parses optional bracket commands (rewards for correct answers) and quoted strings.
     */
    private void handleQuestion(Player teacher, String[] args) {
        // Check if there's an active lesson
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל. התחל שיעור קודם.");
            return;
        }

        // Check if there's already an active question arena
        if (this.lessonService.hasActiveQuestionArena(teacher.getUniqueId())) {
            teacher.sendMessage(ChatColor.RED + "יש כבר זירת שאלה פעילה. השתמש ב-/lesson answerQuestion כדי לסיים אותה.");
            return;
        }

        // Check if there's an active options arena (can't have both)
        if (this.lessonService.hasActiveOptionsArena(teacher.getUniqueId())) {
            teacher.sendMessage(ChatColor.RED + "יש זירת אפשרויות פעילה. סיים אותה קודם עם /lesson answerOptions.");
            return;
        }

        // Parse reward commands (in brackets) and quoted strings
        QuestionParseResult parsed = parseQuestionWithRewards(args);
        List<String> rewardCommands = parsed.rewardCommands;
        List<String> quotedStrings = parsed.quotedStrings;
        
        if (quotedStrings.size() < 3) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson question [פקודות_פרס] \"שאלה\" \"תשובה נכונה\" \"תשובה שגויה 1\" ...");
            teacher.sendMessage(ChatColor.GRAY + "חייב לספק לפחות שאלה, תשובה נכונה ותשובה שגויה אחת.");
            teacher.sendMessage(ChatColor.GRAY + "דוגמה: /lesson question [minecraft:give @s golden_apple 1] \"מה הצבע?\" \"אדום\" \"כחול\" \"ירוק\"");
            return;
        }

        String questionText = quotedStrings.get(0);
        String correctAnswer = quotedStrings.get(1);
        List<String> wrongAnswers = new ArrayList<>();
        for (int i = 2; i < quotedStrings.size(); i++) {
            wrongAnswers.add(quotedStrings.get(i));
        }

        // Limit number of options (max 10 due to wool colors)
        if (wrongAnswers.size() > 9) {
            teacher.sendMessage(ChatColor.RED + "מקסימום 9 תשובות שגויות (10 אפשרויות סה\"כ).");
            return;
        }

        LessonSession session = sessionOpt.get();

        // Check if there are students
        if (session.getStudents().isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין תלמידים בשיעור.");
            return;
        }

        // Start the question arena with reward commands
        var questionArenaService = this.lessonService.getQuestionArenaService();
        var state = questionArenaService.startQuestion(session, teacher, questionText, correctAnswer, wrongAnswers, rewardCommands);

        if (state != null) {
            this.lessonService.setQuestionArenaState(teacher.getUniqueId(), state);
            teacher.sendMessage(ChatColor.GREEN + "זירת שאלה נוצרה! כשתהיה מוכן, הקלד /lesson answerQuestion לגלות את התשובות.");
            teacher.sendMessage(ChatColor.GRAY + "שאלה: " + questionText);
            teacher.sendMessage(ChatColor.GRAY + "תשובות: " + (wrongAnswers.size() + 1) + " אפשרויות (תשובה נכונה אקראית)");
            if (!rewardCommands.isEmpty()) {
                teacher.sendMessage(ChatColor.GRAY + "פקודות פרס: " + rewardCommands.size() + " פקודות יופעלו לתלמידים שיענו נכון");
            }
        } else {
            teacher.sendMessage(ChatColor.RED + "שגיאה ביצירת זירת השאלה.");
        }
    }
    
    /**
     * Result of parsing a question command with optional reward commands.
     */
    private static class QuestionParseResult {
        List<String> rewardCommands = new ArrayList<>();
        List<String> quotedStrings = new ArrayList<>();
    }
    
    /**
     * Parse question command arguments.
     * Format: /lesson question [cmd1,cmd2] "question" "correct" "wrong1" "wrong2" ...
     * The bracket part is optional.
     */
    private QuestionParseResult parseQuestionWithRewards(String[] args) {
        QuestionParseResult result = new QuestionParseResult();
        
        // Join all args starting from index 1 (skip "question")
        StringBuilder joined = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            if (i > 1) joined.append(" ");
            joined.append(args[i]);
        }
        
        String input = joined.toString();
        
        // First, check for bracket commands at the beginning
        boolean inBrackets = false;
        boolean inQuotes = false;
        StringBuilder bracketContent = new StringBuilder();
        StringBuilder current = new StringBuilder();
        int startIdx = 0;
        
        // Find and parse the bracket section first
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            
            if (c == '[' && !inQuotes && !inBrackets) {
                inBrackets = true;
            } else if (c == ']' && !inQuotes && inBrackets) {
                // End of bracket section - parse commands
                String cmdString = bracketContent.toString().trim();
                if (!cmdString.isEmpty()) {
                    String[] cmds = cmdString.split(",");
                    for (String cmd : cmds) {
                        String trimmed = cmd.trim();
                        if (!trimmed.isEmpty()) {
                            result.rewardCommands.add(trimmed);
                        }
                    }
                }
                inBrackets = false;
                startIdx = i + 1;
                break;
            } else if (inBrackets) {
                bracketContent.append(c);
            } else if (c == '"' && !inBrackets) {
                // Found a quote before any bracket - no reward commands
                startIdx = 0;
                break;
            } else if (!Character.isWhitespace(c) && !inBrackets) {
                // Non-whitespace character that's not [ or " - no reward commands
                startIdx = 0;
                break;
            }
        }
        
        // Now parse quoted strings from startIdx onwards
        String quotePart = input.substring(startIdx);
        inQuotes = false;
        current = new StringBuilder();
        
        for (int i = 0; i < quotePart.length(); i++) {
            char c = quotePart.charAt(i);
            
            if (c == '"') {
                if (inQuotes) {
                    // End of quoted string
                    result.quotedStrings.add(current.toString());
                    current = new StringBuilder();
                    inQuotes = false;
                } else {
                    // Start of quoted string
                    inQuotes = true;
                }
            } else if (inQuotes) {
                current.append(c);
            }
        }
        
        // Handle unclosed quote
        if (inQuotes && current.length() > 0) {
            result.quotedStrings.add(current.toString());
        }
        
        return result;
    }

    /**
     * Handle /lesson answerQuestion - reveals answers and checks who got it right.
     */
    private void handleAnswerQuestion(Player teacher) {
        // Check if there's an active question arena
        var state = this.lessonService.getQuestionArenaState(teacher.getUniqueId());
        if (state == null) {
            teacher.sendMessage(ChatColor.RED + "אין זירת שאלה פעילה. השתמש ב-/lesson question קודם.");
            return;
        }

        // Check for active session
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }

        // Reveal answers
        var questionArenaService = this.lessonService.getQuestionArenaService();
        questionArenaService.revealAnswers(sessionOpt.get(), teacher, state);
        
        teacher.sendMessage(ChatColor.GREEN + "מתחיל ספירה לאחור לחשיפת התשובות...");
    }

    /**
     * Parse quoted strings from command arguments.
     * Handles: /lesson question "hello world" "answer 1" "answer 2"
     * Returns list of strings without quotes.
     */
    private List<String> parseQuotedStrings(String[] args) {
        List<String> result = new ArrayList<>();
        
        // Join all args starting from index 1 (skip "question")
        StringBuilder joined = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            if (i > 1) joined.append(" ");
            joined.append(args[i]);
        }
        
        String input = joined.toString();
        boolean inQuotes = false;
        StringBuilder current = new StringBuilder();
        
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            
            if (c == '"') {
                if (inQuotes) {
                    // End of quoted string
                    result.add(current.toString());
                    current = new StringBuilder();
                    inQuotes = false;
                } else {
                    // Start of quoted string
                    inQuotes = true;
                }
            } else if (inQuotes) {
                current.append(c);
            }
            // Ignore characters outside quotes
        }
        
        // Handle unclosed quote
        if (inQuotes && current.length() > 0) {
            result.add(current.toString());
        }
        
        return result;
    }

    // ==================== Options Arena ====================

    /**
     * Handle /lesson options "label1" [cmd,cmd], "label2" [cmd,cmd] ...
     * Parses labels and command lists, creates an options arena.
     */
    private void handleOptions(Player teacher, String[] args) {
        // Check if there's an active lesson
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל. התחל שיעור קודם.");
            return;
        }

        // Check if there's already an active options arena
        if (this.lessonService.hasActiveOptionsArena(teacher.getUniqueId())) {
            teacher.sendMessage(ChatColor.RED + "יש כבר זירת אפשרויות פעילה. השתמש ב-/lesson answerOptions כדי לסיים אותה.");
            return;
        }

        // Check if there's an active question arena (can't have both)
        if (this.lessonService.hasActiveQuestionArena(teacher.getUniqueId())) {
            teacher.sendMessage(ChatColor.RED + "יש זירת שאלה פעילה. סיים אותה קודם עם /lesson answerQuestion.");
            return;
        }

        // Parse options from args
        var parsedOptions = parseOptionsWithCommands(args);
        List<String> labels = parsedOptions.labels;
        List<List<String>> commands = parsedOptions.commands;
        
        if (labels.size() < 2) {
            teacher.sendMessage(ChatColor.YELLOW + "שימוש: /lesson options \"תווית1\" [פקודה,פקודה], \"תווית2\" [פקודה] ...");
            teacher.sendMessage(ChatColor.GRAY + "חייב לספק לפחות 2 אפשרויות.");
            teacher.sendMessage(ChatColor.GRAY + "דוגמה: /lesson options \"חרב עץ\" [minecraft:give @s wooden_sword], \"5 תרנגולות\" [minecraft:summon ~ ~ ~ chicken]");
            return;
        }

        LessonSession session = sessionOpt.get();

        // Check if there are students
        if (session.getStudents().isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין תלמידים בשיעור.");
            return;
        }

        // Start the options arena
        var optionsArenaService = this.lessonService.getOptionsArenaService();
        var state = optionsArenaService.startOptions(session, teacher, labels, commands);

        if (state != null) {
            this.lessonService.setOptionsArenaState(teacher.getUniqueId(), state);
            teacher.sendMessage(ChatColor.GREEN + "זירת אפשרויות נוצרה! כשתהיה מוכן, הקלד /lesson answerOptions להפעלת הפקודות.");
            teacher.sendMessage(ChatColor.GRAY + "אפשרויות: " + labels.size());
            for (int i = 0; i < labels.size(); i++) {
                teacher.sendMessage(ChatColor.GRAY + "  " + (i + 1) + ". " + labels.get(i) + " (" + commands.get(i).size() + " פקודות)");
                // Log parsed commands to console for debugging
                plugin.getLogger().info("[Options] Option " + i + " (" + labels.get(i) + ") commands:");
                for (String cmd : commands.get(i)) {
                    plugin.getLogger().info("[Options]   -> " + cmd);
                }
            }
        } else {
            teacher.sendMessage(ChatColor.RED + "שגיאה ביצירת זירת האפשרויות.");
        }
    }

    /**
     * Handle /lesson answerOptions - executes commands for each student based on choice.
     */
    private void handleAnswerOptions(Player teacher) {
        // Check if there's an active options arena
        var state = this.lessonService.getOptionsArenaState(teacher.getUniqueId());
        if (state == null) {
            teacher.sendMessage(ChatColor.RED + "אין זירת אפשרויות פעילה. השתמש ב-/lesson options קודם.");
            return;
        }

        // Check for active session
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }

        // Execute options immediately (no countdown)
        var optionsArenaService = this.lessonService.getOptionsArenaService();
        optionsArenaService.executeOptions(sessionOpt.get(), teacher, state);
        
        teacher.sendMessage(ChatColor.GREEN + "מפעיל פקודות לכל התלמידים...");
    }

    /**
     * Parse options with commands from command arguments.
     * Format: "label1" [cmd1,cmd2], "label2" [cmd3,cmd4] ...
     */
    private OptionsParseResult parseOptionsWithCommands(String[] args) {
        List<String> labels = new ArrayList<>();
        List<List<String>> commands = new ArrayList<>();
        
        // Join all args starting from index 1 (skip "options")
        StringBuilder joined = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            if (i > 1) joined.append(" ");
            joined.append(args[i]);
        }
        
        String input = joined.toString();
        
        // State machine to parse "label" [cmd,cmd], "label2" [cmd,cmd]
        StringBuilder currentLabel = new StringBuilder();
        StringBuilder currentCommands = new StringBuilder();
        boolean inQuotes = false;
        boolean inBrackets = false;
        
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            
            if (c == '"' && !inBrackets) {
                if (inQuotes) {
                    // End of label
                    String label = currentLabel.toString().trim();
                    if (!label.isEmpty()) {
                        labels.add(label);
                    }
                    currentLabel.setLength(0);
                    inQuotes = false;
                } else {
                    // Start of label
                    inQuotes = true;
                }
            } else if (c == '[' && !inQuotes) {
                // Start of commands
                inBrackets = true;
            } else if (c == ']' && !inQuotes) {
                // End of commands
                String cmdString = currentCommands.toString().trim();
                List<String> cmdList = new ArrayList<>();
                if (!cmdString.isEmpty()) {
                    // Split by comma, but preserve commas inside command arguments
                    // Simple split works for most minecraft commands
                    String[] cmds = cmdString.split(",");
                    for (String cmd : cmds) {
                        String trimmed = cmd.trim();
                        if (!trimmed.isEmpty()) {
                            cmdList.add(trimmed);
                        }
                    }
                }
                commands.add(cmdList);
                currentCommands.setLength(0);
                inBrackets = false;
            } else if (inQuotes) {
                currentLabel.append(c);
            } else if (inBrackets) {
                currentCommands.append(c);
            }
            // Ignore characters outside quotes and brackets (like commas between options)
        }
        
        // Handle case where labels count doesn't match commands count
        // If we have more labels than commands, add empty command lists
        while (commands.size() < labels.size()) {
            commands.add(new ArrayList<>());
        }
        // If we have more commands than labels (shouldn't happen), remove extras
        while (commands.size() > labels.size() && !commands.isEmpty()) {
            commands.remove(commands.size() - 1);
        }
        
        return new OptionsParseResult(labels, commands);
    }

    /**
     * Result of parsing options with commands.
     */
    private static class OptionsParseResult {
        final List<String> labels;
        final List<List<String>> commands;
        
        OptionsParseResult(List<String> labels, List<List<String>> commands) {
            this.labels = labels;
            this.commands = commands;
        }
    }

    // ==================== Tab Completion ====================

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        ArrayList<String> completions = new ArrayList<>();
        
        // Handle /gamemode tab completion
        if (command.getName().equals("gamemode")) {
            return completeGamemodeCommand(sender, args);
        }
        
        // Handle /setserverspawnpoint - no arguments
        if (command.getName().equals("setserverspawnpoint")) {
            return Collections.emptyList();
        }
        
        // Handle /lesson tab completion
        return completeLessonCommand(sender, args);
    }
    
    private List<String> completeGamemodeCommand(CommandSender sender, String[] args) {
        if (!(sender instanceof Player) || !sender.hasPermission("englishroom.lesson.admin")) {
            return Collections.emptyList();
        }
        
        List<String> gamemodes = Arrays.asList("survival", "creative", "adventure");
        
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            // Could be gamemode or player name
            List<String> completions = new ArrayList<>();
            for (String gm : gamemodes) {
                if (gm.startsWith(prefix)) completions.add(gm);
            }
            // Also suggest player names
            completions.addAll(getOnlinePlayerNames(prefix));
            return completions;
        }

        if (args.length == 2) {
            String prefix = args[1].toLowerCase();
            // Could be gamemode or player name depending on first arg
            boolean firstIsGamemode = gamemodes.contains(args[0].toLowerCase());
            
            if (firstIsGamemode) {
                // Second arg should be player name
                return getOnlinePlayerNames(prefix);
            } else {
                // First arg was player, second should be gamemode
                List<String> completions = new ArrayList<>();
                for (String gm : gamemodes) {
                    if (gm.startsWith(prefix)) completions.add(gm);
                }
                return completions;
            }
        }

        return Collections.emptyList();
    }
    
    private List<String> completeLessonCommand(CommandSender sender, String[] args) {
        ArrayList<String> completions = new ArrayList<>();
        
        // All subcommands
        if (args.length == 1) {
            List<String> subcommands = Arrays.asList(
                // Lesson control
                "start", "fulllobby", "fulllobbyconfirm", "book", "nextstep", "previousstep", 
                "completelesson", "reload",
                // Student management
                "next", "startcycle", "addplayer", "removeplayer", "playercontrol",
                // Macros & functions
                "function", "stopsound",
                // Toggles
                "toggle", "toggleemergencylock", "toggleknightslock", "togglepvp", "togglehidenames",
                // Other
                "hotbar", "setspawner", "resettimer", "message", "gamemode", "heal",
                // Command prompts
                "lessoncommandprompt", "lessoncommandchoice", "abortcommand", "cancelautomation",
                // Excellent round
                "excellentround", "cancelexcellent",
                // Question arena
                "question", "answerquestion",
                // Options arena
                "options", "answeroptions"
            );

            String prefix = args[0].toLowerCase();
            for (String subcommand : subcommands) {
                if (subcommand.startsWith(prefix)) completions.add(subcommand);
            }
            return completions;
        }

        String sub = args[0].toLowerCase();
        
        // /lesson start <id> next <group_id>
        if (sub.equals("start")) {
            if (args.length == 2) {
                return this.lessonRepository.findAll().stream()
                    .map(l -> Integer.toString(l.getId()))
                    .filter(id -> id.startsWith(args[1]))
                    .collect(Collectors.toList());
            }
            if (args.length == 3) {
                if ("next".startsWith(args[2].toLowerCase())) {
                    return List.of("next");
                }
                return Collections.emptyList();
            }
            if (args.length == 4) {
                // Group ID suggestions
                String prefix = args[3].toLowerCase();
                List<String> suggestions = new ArrayList<>();
                suggestions.add("0"); // Empty lesson option
                
                // Get group IDs from plugin
                if (this.plugin instanceof OverheadCursorPlugin overheadPlugin) {
                    GroupManager groupManager = overheadPlugin.getGroupManager();
                    if (groupManager != null) {
                        suggestions.addAll(groupManager.getAllGroupIds());
                    }
                }
                
                return suggestions.stream()
                    .filter(id -> id.toLowerCase().startsWith(prefix))
                    .collect(Collectors.toList());
            }
        }
        
        // /lesson fulllobby <id>
        if (sub.equals("fulllobby")) {
            if (args.length == 2) {
                return this.lessonRepository.findAll().stream()
                    .map(l -> Integer.toString(l.getId()))
                    .filter(id -> id.startsWith(args[1]))
                    .collect(Collectors.toList());
            }
        }
        
        // /lesson fulllobbyconfirm <yes|no>
        if (sub.equals("fulllobbyconfirm")) {
            if (args.length == 2) {
                return filterStartsWith(Arrays.asList("yes", "no"), args[1]);
            }
        }
        
        // /lesson addplayer <player> [note]
        // /lesson removeplayer <player> [note]
        if (sub.equals("addplayer") || sub.equals("removeplayer")) {
            if (args.length == 2) {
                return getOnlinePlayerNames(args[1]);
            }
        }
        
        // /lesson playercontrol <player> <type> <value> [note]
        if (sub.equals("playercontrol")) {
            if (args.length == 2) {
                return getOnlinePlayerNames(args[1]);
            }
            if (args.length == 3) {
                return filterStartsWith(Arrays.asList("note", "goal", "achievement", "feedback", "reward"), args[2]);
            }
        }
        
        // /lesson gamemode <player> <mode>
        if (sub.equals("gamemode")) {
            if (args.length == 2) {
                return getOnlinePlayerNames(args[1]);
            }
            if (args.length == 3) {
                return filterStartsWith(Arrays.asList("survival", "creative", "adventure"), args[2]);
            }
        }
        
        // /lesson function <subfunction|macro>
        if (sub.equals("function")) {
            return completeFunctionSubcommand(args);
        }
        
        // /lesson toggle emergency lock <true|false>
        // /lesson toggle circle of knights <true|false>
        if (sub.equals("toggle")) {
            return completeToggleSubcommand(args);
        }
        
        // /lesson toggleemergencylock <true|false>
        if (sub.equals("toggleemergencylock")) {
            if (args.length == 2) {
                return filterStartsWith(Arrays.asList("true", "false"), args[1]);
            }
        }
        
        // /lesson toggleknightslock <true|false> [savePositions]
        if (sub.equals("toggleknightslock")) {
            if (args.length == 2) {
                return filterStartsWith(Arrays.asList("true", "false"), args[1]);
            }
            if (args.length == 3) {
                return filterStartsWith(Arrays.asList("true", "false"), args[2]);
            }
        }
        
        // /lesson togglepvp [true|false]
        // /lesson togglehidenames [true|false]
        if (sub.equals("togglepvp") || sub.equals("togglehidenames")) {
            if (args.length == 2) {
                return filterStartsWith(Arrays.asList("true", "false"), args[1]);
            }
        }
        
        // /lesson message <size> <color> <title>
        if (sub.equals("message")) {
            if (args.length == 2) {
                return filterStartsWith(Arrays.asList("small", "medium", "big"), args[1]);
            }
            if (args.length == 3) {
                return filterStartsWith(Arrays.asList("red", "green", "blue", "yellow", "gold", "aqua", "white", "gray", "dark_red", "dark_green", "dark_blue"), args[2]);
            }
        }
        
        // /lesson lessoncommandchoice <cancel|bad|good>
        if (sub.equals("lessoncommandchoice")) {
            if (args.length == 2) {
                return filterStartsWith(Arrays.asList("cancel", "bad", "good"), args[1]);
            }
        }

        return Collections.emptyList();
    }
    
    private List<String> completeFunctionSubcommand(String[] args) {
        // /lesson function <subfunction>
        if (args.length == 2) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            List<String> completions = new ArrayList<>();
            
            // Sub-function keywords
            for (String keyword : Arrays.asList("monster", "firework", "gamemode", "sounds", "displayTime")) {
                if (keyword.toLowerCase().startsWith(prefix)) {
                    completions.add(keyword);
                }
            }
            
            // Also add macro completions (multi-word macros)
            for (String macro : MacroType.getAllCommands()) {
                // Get first word of macro
                String firstWord = macro.split(" ")[0];
                if (firstWord.toLowerCase().startsWith(prefix)) {
                    completions.add(firstWord);
                }
            }
            
            return new ArrayList<>(new LinkedHashSet<>(completions));
        }
        
        // /lesson function monster <type> <amount> <size>
        if (args.length >= 3 && args[1].equalsIgnoreCase("monster")) {
            if (args.length == 3) {
                return filterStartsWith(Arrays.asList("zombie", "cow", "chicken", "skeleton", "creeper", "pig", "pillager", "silverfish", "villager", "ghast", "blaze", "enderman"), args[2]);
            }
            if (args.length == 4) {
                return filterStartsWith(Arrays.asList("1", "3", "5", "10", "20", "50"), args[3]);
            }
            if (args.length == 5) {
                return filterStartsWith(Arrays.asList("small", "normal", "big", "huge"), args[4]);
            }
        }
        
        // /lesson function firework <type>
        if (args.length == 3 && args[1].equalsIgnoreCase("firework")) {
            return filterStartsWith(Arrays.asList("rainbow", "star", "creeper", "burst", "large", "double", "complex", "ultra"), args[2]);
        }
        
        // /lesson function gamemode <scope> <mode>
        if (args.length >= 3 && args[1].equalsIgnoreCase("gamemode")) {
            if (args.length == 3) {
                return filterStartsWith(Arrays.asList("teacher", "students", "both"), args[2]);
            }
            if (args.length == 4) {
                return filterStartsWith(Arrays.asList("survival", "creative", "adventure"), args[3]);
            }
        }
        
        // /lesson function sounds <sound>
        if (args.length == 3 && args[1].equalsIgnoreCase("sounds")) {
            String prefix = args[2].toLowerCase();
            List<String> soundIds = this.getSoundboardSoundIds();
            return soundIds.stream()
                .filter(id -> id.toLowerCase().startsWith(prefix))
                .collect(Collectors.toList());
        }
        
        // /lesson function displayTime <true|false>
        if (args.length == 3 && args[1].equalsIgnoreCase("displayTime")) {
            return filterStartsWith(Arrays.asList("true", "false"), args[2]);
        }
        
        // Multi-word macro completion (e.g., "zombie apocalypse", "circle of knights")
        if (args.length >= 3) {
            // Build the partial macro string from args[1] onwards
            StringBuilder macroBuilder = new StringBuilder();
            for (int i = 1; i < args.length - 1; i++) {
                if (macroBuilder.length() > 0) macroBuilder.append(" ");
                macroBuilder.append(args[i]);
            }
            String partialMacro = macroBuilder.toString().toLowerCase();
            String lastWord = args[args.length - 1].toLowerCase();
            
            List<String> completions = new ArrayList<>();
            for (String macro : MacroType.getAllCommands()) {
                String lowerMacro = macro.toLowerCase();
                // Check if this macro starts with what we've typed so far
                if (lowerMacro.startsWith(partialMacro + " " + lastWord) || 
                    (partialMacro.isEmpty() && lowerMacro.startsWith(lastWord))) {
                    // Extract the next word to suggest
                    String remaining = lowerMacro.substring(partialMacro.isEmpty() ? 0 : partialMacro.length() + 1);
                    if (remaining.startsWith(lastWord)) {
                        String[] words = remaining.split(" ");
                        if (words.length > 0 && !words[0].isEmpty()) {
                            completions.add(words[0]);
                        }
                    }
                }
            }
            
            return new ArrayList<>(new LinkedHashSet<>(completions));
        }
        
        return Collections.emptyList();
    }
    
    private List<String> completeToggleSubcommand(String[] args) {
        // /lesson toggle <type>
        if (args.length == 2) {
            return filterStartsWith(Arrays.asList("emergency", "circle"), args[1]);
        }
        
        // /lesson toggle emergency lock <true|false>
        if (args.length == 3 && args[1].equalsIgnoreCase("emergency")) {
            return filterStartsWith(List.of("lock"), args[2]);
        }
        if (args.length == 4 && args[1].equalsIgnoreCase("emergency") && args[2].equalsIgnoreCase("lock")) {
            return filterStartsWith(Arrays.asList("true", "false"), args[3]);
        }
        
        // /lesson toggle circle of knights <true|false>
        if (args.length == 3 && args[1].equalsIgnoreCase("circle")) {
            return filterStartsWith(List.of("of"), args[2]);
        }
        if (args.length == 4 && args[1].equalsIgnoreCase("circle") && args[2].equalsIgnoreCase("of")) {
            return filterStartsWith(List.of("knights"), args[3]);
        }
        if (args.length == 5 && args[1].equalsIgnoreCase("circle") && args[2].equalsIgnoreCase("of") && args[3].equalsIgnoreCase("knights")) {
            return filterStartsWith(Arrays.asList("true", "false"), args[4]);
        }
        
        return Collections.emptyList();
    }
    
    private List<String> filterStartsWith(List<String> options, String prefix) {
        String lowerPrefix = prefix.toLowerCase(Locale.ROOT);
        return options.stream()
            .filter(opt -> opt.toLowerCase(Locale.ROOT).startsWith(lowerPrefix))
            .collect(Collectors.toList());
    }
    
    private List<String> getOnlinePlayerNames(String prefix) {
        String lowerPrefix = prefix.toLowerCase();
        return Bukkit.getOnlinePlayers().stream()
            .map(Player::getName)
            .filter(name -> name.toLowerCase().startsWith(lowerPrefix))
            .collect(Collectors.toList());
    }

    // ==================== Utility Methods ====================

    private Boolean parseStrictBoolean(String token) {
        if (token == null) return null;
        String lower = token.toLowerCase(Locale.ROOT);
        if (lower.equals("true")) return true;
        if (lower.equals("false")) return false;
        return null;
    }

    private Optional<Integer> parseLessonId(String input) {
        try {
            int id = Integer.parseInt(input.trim());
            return id >= MIN_LESSON_ID && id <= MAX_LESSON_ID ? Optional.of(id) : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private boolean isValidCustomGamemodeToken(String token) {
        if (token == null) return false;
        String lower = token.toLowerCase(Locale.ROOT);
        return lower.equals("survival") || lower.equals("creative") || 
               lower.equals("adventure");
    }

    private Optional<Player> findPlayerByName(String name) {
        if (name == null || name.trim().isEmpty()) return Optional.empty();
        Player exact = Bukkit.getPlayerExact(name);
        if (exact != null) return Optional.of(exact);
        String lowerName = name.toLowerCase();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().toLowerCase().equals(lowerName)) return Optional.of(player);
        }
        return Optional.empty();
    }

    private SoundboardSound findSoundboardSoundById(String id) {
        if (id == null || id.trim().isEmpty() || this.soundboardRepository == null) return null;
        SoundboardConfig config = this.soundboardRepository.getConfig();
        if (config == null || config.getSounds() == null) return null;
        for (SoundboardSound s : config.getSounds()) {
            if (s != null && s.getId() != null && s.getId().equalsIgnoreCase(id)) return s;
        }
        return null;
    }

    private List<String> getSoundboardSoundIds() {
        if (this.soundboardRepository == null) return Collections.emptyList();
        SoundboardConfig config = this.soundboardRepository.getConfig();
        if (config == null || config.getSounds() == null) return Collections.emptyList();
        List<String> ids = new ArrayList<>();
        for (SoundboardSound s : config.getSounds()) {
            if (s == null || s.getId() == null || s.getId().trim().isEmpty()) continue;
            ids.add(s.getId().trim());
        }
        return ids;
    }
}

