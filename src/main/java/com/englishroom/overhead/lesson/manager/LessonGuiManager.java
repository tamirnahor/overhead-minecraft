package com.englishroom.overhead.lesson.manager;

import com.englishroom.overhead.gui.GUIManager;
import com.englishroom.overhead.lesson.repository.ExternalCommsRepository;
import com.englishroom.overhead.lesson.repository.LessonCommandsRepository;
import com.englishroom.overhead.lesson.repository.MapLocationsRepository;
import com.englishroom.overhead.lesson.repository.SoundboardRepository;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.ui.gui.*;
import com.englishroom.overhead.lesson.ui.listener.*;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.UUID;

public class LessonGuiManager {
    private final Plugin plugin;
    private final LessonService lessonService;
    private GUIManager guiManager;
    private StudentDetailGuiListener studentDetailGuiListener;
    private AutomationsGuiListener automationsGuiListener;
    private QuickCommandsGuiListener quickCommandsGuiListener;
    private ParticipantsGui participantsGui;
    private StudentDetailGui studentDetailGui;
    private AddStudentConfirmGui addStudentConfirmGui;
    private StepGui stepGui;
    private WorldMacroGui worldMacroGui;
    private QuickCommandsGui quickCommandsGui;
    private WeatherGui weatherGui;
    private LessonManagementGui lessonManagementGui;
    private SoundboardGui soundboardGui;
    private SoundboardRepository soundboardRepository;
    private MonstersGui monstersGui;
    private MonstersAmountGui monstersAmountGui;
    private MonstersSizeGui monstersSizeGui;
    private TeleportGui teleportGui;
    private TeachersGui teachersGui;
    private LocationsGui locationsGui;
    private LocationTeleportOptionsGui locationTeleportOptionsGui;
    private ConfettiMenuGui confettiMenuGui;
    private ExternalCommandsGui externalCommandsGui;
    private ExternalCommsRepository externalCommsRepository;
    private ItemCommandsGui itemCommandsGui;
    private ExternalCommsRepository itemCommandsRepository;
    private SchematicCommandsGui schematicCommandsGui;
    private ExternalCommsRepository schematicCommandsRepository;
    private MapLocationsRepository mapLocationsRepository;
    private LessonCommandsGui lessonCommandsGui;
    private LessonCommandsRepository lessonCommandsRepository;
    private AutomationsGui automationsGui;
    private LessonCommandPromptGui lessonCommandPromptGui;
    private TeleportMenuGui teleportMenuGui;
    private NextStudentConfirmGui nextStudentConfirmGui;

    public LessonGuiManager(Plugin plugin, LessonService lessonService) {
        this.plugin = plugin;
        this.lessonService = lessonService;
        this.initializeGuis();
        this.registerListeners();
    }
    
    public void setGuiManager(GUIManager guiManager) {
        this.guiManager = guiManager;
        // Update the StudentDetailGuiListener with the new guiManager reference
        if (this.studentDetailGuiListener != null) {
            this.studentDetailGuiListener.setGuiManager(guiManager);
        }
    }
    
    /**
     * Set the BookInputManager for writable book GUI text input.
     * This enables book-based note input for teachers instead of chat-based.
     */
    public void setBookInputManager(com.englishroom.overhead.bookinput.BookInputManager bookInputManager) {
        // Update QuickCommandsGuiListener to use book input
        if (this.quickCommandsGuiListener != null) {
            this.quickCommandsGuiListener.setBookInputManager(bookInputManager);
        }
        // Update AutomationsGuiListener to use book input (for automation notes)
        if (this.automationsGuiListener != null) {
            this.automationsGuiListener.setBookInputManager(bookInputManager);
        }
    }

    private void initializeGuis() {
        this.participantsGui = new ParticipantsGui(this.plugin, this.lessonService);
        this.studentDetailGui = new StudentDetailGui(this.plugin, this.lessonService);
        this.addStudentConfirmGui = new AddStudentConfirmGui(this.plugin);
        this.stepGui = new StepGui(this.plugin);
        this.worldMacroGui = new WorldMacroGui(this.plugin);
        this.quickCommandsGui = new QuickCommandsGui(this.plugin);
        this.weatherGui = new WeatherGui(this.plugin);
        this.lessonManagementGui = new LessonManagementGui(this.plugin);
        this.soundboardRepository = new SoundboardRepository(this.plugin);
        this.soundboardRepository.load();
        this.soundboardGui = new SoundboardGui(this.plugin, this.soundboardRepository);
        this.monstersGui = new MonstersGui(this.plugin);
        this.monstersAmountGui = new MonstersAmountGui(this.plugin);
        this.monstersSizeGui = new MonstersSizeGui(this.plugin);
        this.teleportGui = new TeleportGui(this.plugin);
        this.teachersGui = new TeachersGui(this.plugin);
        this.mapLocationsRepository = new MapLocationsRepository(this.plugin);
        this.locationsGui = new LocationsGui(this.plugin, this.mapLocationsRepository);
        this.locationTeleportOptionsGui = new LocationTeleportOptionsGui(this.plugin);
        this.confettiMenuGui = new ConfettiMenuGui(this.plugin);
        this.externalCommsRepository = new ExternalCommsRepository(this.plugin);
        this.externalCommandsGui = new ExternalCommandsGui(this.plugin, this.externalCommsRepository);
        this.itemCommandsRepository = new ExternalCommsRepository(this.plugin, "lessons/ItemCommands.json");
        this.itemCommandsGui = new ItemCommandsGui(this.plugin, this.itemCommandsRepository);
        this.schematicCommandsRepository = new ExternalCommsRepository(this.plugin, "lessons/SchematicCommands.json");
        this.schematicCommandsGui = new SchematicCommandsGui(this.plugin, this.schematicCommandsRepository);
        this.lessonCommandsRepository = new LessonCommandsRepository(this.plugin);
        this.lessonCommandsRepository.load();
        this.lessonCommandsGui = new LessonCommandsGui(this.plugin, this.lessonCommandsRepository);
        this.automationsGui = new AutomationsGui(this.plugin);
        this.lessonCommandPromptGui = new LessonCommandPromptGui(this.plugin);
        this.teleportMenuGui = new TeleportMenuGui(this.plugin, this.lessonService);
        this.nextStudentConfirmGui = new NextStudentConfirmGui(this.plugin);
    }

    private void registerListeners() {
        // Register all GUI listeners with correct constructors
        Bukkit.getPluginManager().registerEvents(
            new StepGuiListener(this.lessonService, this.stepGui), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new ParticipantsGuiListener(this.lessonService, this.participantsGui, this.studentDetailGui), 
            this.plugin
        );
        
        // Create StudentDetailGuiListener with GUIManager (can be null initially, will be set later via setGuiManager)
        this.studentDetailGuiListener = new StudentDetailGuiListener(this.lessonService, this.studentDetailGui, this.guiManager);
        this.studentDetailGuiListener.setAutomationsGui(this.automationsGui);
        Bukkit.getPluginManager().registerEvents(this.studentDetailGuiListener, this.plugin);
        
        // Register AutomationsGuiListener
        this.automationsGuiListener = new AutomationsGuiListener(this.lessonService, this.automationsGui, this.studentDetailGui, this.plugin);
        Bukkit.getPluginManager().registerEvents(this.automationsGuiListener, this.plugin);
        
        Bukkit.getPluginManager().registerEvents(
            new AddStudentConfirmGuiListener(this.lessonService, this.addStudentConfirmGui), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new WorldMacroGuiListener(
                this.lessonService, this.worldMacroGui, this.weatherGui,
                this.lessonManagementGui, this.soundboardGui, this.monstersGui,
                this.teleportGui, this.participantsGui, this.teachersGui,
                this.locationsGui, this.externalCommandsGui, this.itemCommandsGui,
                this.schematicCommandsGui, this.confettiMenuGui
            ), 
            this.plugin
        );
        this.quickCommandsGuiListener = new QuickCommandsGuiListener(this.lessonService, this.quickCommandsGui, this.participantsGui, this.stepGui);
        Bukkit.getPluginManager().registerEvents(this.quickCommandsGuiListener, this.plugin);
        
        Bukkit.getPluginManager().registerEvents(
            new WeatherGuiListener(this.lessonService, this.weatherGui), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new LessonManagementGuiListener(this.plugin, this.lessonService, this.lessonManagementGui, this.lessonCommandsGui), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new SoundboardGuiListener(this.lessonService, this.soundboardGui), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new MonstersGuiListener(this.lessonService, this.monstersGui, this.lessonManagementGui, this.monstersAmountGui), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new MonstersAmountGuiListener(this.lessonService, this.monstersAmountGui, this.monstersSizeGui), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new MonstersSizeGuiListener(this.lessonService, this.monstersSizeGui), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new TeleportGuiListener(this.lessonService, this.teleportGui, this.lessonManagementGui), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new TeachersGuiListener(this.lessonService, this.teachersGui, this.lessonManagementGui), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new LocationsGuiListener(this.lessonService, this.locationsGui, this.locationTeleportOptionsGui), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new LocationTeleportOptionsGuiListener(this.plugin, this.lessonService, this.locationTeleportOptionsGui, this.mapLocationsRepository), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new ConfettiMenuGuiListener(this.lessonService, this.confettiMenuGui), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new ExternalCommandsGuiListener(this.plugin, this.externalCommandsGui, this.externalCommsRepository), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new ItemCommandsGuiListener(this.plugin, this.itemCommandsGui, this.itemCommandsRepository), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new SchematicCommandsGuiListener(this.plugin, this.schematicCommandsGui, this.schematicCommandsRepository), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new LessonCommandsGuiListener(this.lessonService, this.lessonCommandsGui, this.lessonManagementGui, this.lessonCommandsRepository, this.plugin), 
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new LessonCommandPromptGuiListener(this.lessonService, this.lessonCommandPromptGui, this.lessonCommandsRepository, this.plugin),
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new TeleportMenuGuiListener(this.lessonService, this.teleportMenuGui),
            this.plugin
        );
        Bukkit.getPluginManager().registerEvents(
            new NextStudentConfirmGuiListener(this.lessonService, this.nextStudentConfirmGui),
            this.plugin
        );
    }

    public ParticipantsGui getParticipantsGui() {
        return this.participantsGui;
    }

    public StudentDetailGui getStudentDetailGui() {
        return this.studentDetailGui;
    }

    public AddStudentConfirmGui getAddStudentConfirmGui() {
        return this.addStudentConfirmGui;
    }

    public StepGui getStepGui() {
        return this.stepGui;
    }

    public WorldMacroGui getWorldMacroGui() {
        return this.worldMacroGui;
    }

    public QuickCommandsGui getQuickCommandsGui() {
        return this.quickCommandsGui;
    }

    public WeatherGui getWeatherGui() {
        return this.weatherGui;
    }

    public LessonManagementGui getLessonManagementGui() {
        return this.lessonManagementGui;
    }

    public SoundboardGui getSoundboardGui() {
        return this.soundboardGui;
    }

    public SoundboardRepository getSoundboardRepository() {
        return this.soundboardRepository;
    }

    public MonstersGui getMonstersGui() {
        return this.monstersGui;
    }

    public MonstersAmountGui getMonstersAmountGui() {
        return this.monstersAmountGui;
    }

    public MonstersSizeGui getMonstersSizeGui() {
        return this.monstersSizeGui;
    }

    public TeleportGui getTeleportGui() {
        return this.teleportGui;
    }

    public TeachersGui getTeachersGui() {
        return this.teachersGui;
    }

    public LocationsGui getLocationsGui() {
        return this.locationsGui;
    }

    public LocationTeleportOptionsGui getLocationTeleportOptionsGui() {
        return this.locationTeleportOptionsGui;
    }

    public ConfettiMenuGui getConfettiMenuGui() {
        return this.confettiMenuGui;
    }

    public ExternalCommandsGui getExternalCommandsGui() {
        return this.externalCommandsGui;
    }

    public ExternalCommsRepository getExternalCommsRepository() {
        return this.externalCommsRepository;
    }

    public ItemCommandsGui getItemCommandsGui() {
        return this.itemCommandsGui;
    }

    public ExternalCommsRepository getItemCommandsRepository() {
        return this.itemCommandsRepository;
    }

    public SchematicCommandsGui getSchematicCommandsGui() {
        return this.schematicCommandsGui;
    }

    public ExternalCommsRepository getSchematicCommandsRepository() {
        return this.schematicCommandsRepository;
    }

    public MapLocationsRepository getMapLocationsRepository() {
        return this.mapLocationsRepository;
    }

    public LessonCommandsGui getLessonCommandsGui() {
        return this.lessonCommandsGui;
    }

    public LessonCommandsRepository getLessonCommandsRepository() {
        return this.lessonCommandsRepository;
    }

    public AutomationsGui getAutomationsGui() {
        return this.automationsGui;
    }

    public LessonCommandPromptGui getLessonCommandPromptGui() {
        return this.lessonCommandPromptGui;
    }

    public GUIManager getGuiManager() {
        return this.guiManager;
    }
    
    public AutomationsGuiListener getAutomationsGuiListener() {
        return this.automationsGuiListener;
    }
    
    public QuickCommandsGuiListener getQuickCommandsGuiListener() {
        return this.quickCommandsGuiListener;
    }

    public TeleportMenuGui getTeleportMenuGui() {
        return this.teleportMenuGui;
    }

    public NextStudentConfirmGui getNextStudentConfirmGui() {
        return this.nextStudentConfirmGui;
    }
    
    /**
     * Clear all pending chat inputs for a teacher.
     * Used when starting an excellent round to abort any waiting commands.
     */
    public void clearAllPendingChatInputs(UUID teacherId) {
        // Clear GUIManager pending inputs (name change, phone change)
        if (this.guiManager != null) {
            this.guiManager.clearPendingInputs(teacherId);
        }
        
        // Clear automations pending
        if (this.automationsGuiListener != null) {
            this.automationsGuiListener.cancelPendingAutomation(teacherId);
        }
        
        // Clear quick commands pending
        if (this.quickCommandsGuiListener != null) {
            this.quickCommandsGuiListener.clearPendingInputs(teacherId);
        }
        
        // Clear LessonService pending data (note actions, step status changes, etc.)
        this.lessonService.clearPendingNote(teacherId);
    }
}
