package com.englishroom.overhead.lesson.manager;

import com.englishroom.overhead.lesson.listener.CircleRestrictionListener;
import com.englishroom.overhead.lesson.listener.FireworkDamageListener;
import com.englishroom.overhead.lesson.listener.LessonEffectsPersistenceListener;
import com.englishroom.overhead.lesson.listener.NoteChatListener;
import com.englishroom.overhead.lesson.listener.PvpControlListener;
import com.englishroom.overhead.lesson.listener.StudentConnectionListener;
import com.englishroom.overhead.lesson.listener.StudentDefaultsListener;
import com.englishroom.overhead.lesson.listener.TeacherItemListener;
import com.englishroom.overhead.lesson.listener.TeacherQuitListener;
import com.englishroom.overhead.lesson.service.LessonService;
import java.util.Set;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

/**
 * Manages registration of all lesson-related listeners.
 * Integrates with LessonGuiManager to pass GUI references to TeacherItemListener.
 */
public class ListenerManager {
    private final Plugin plugin;
    private final LessonService lessonService;
    private final LessonGuiManager guiManager;
    private final Set<String> lessonWorlds;
    private final boolean keepInventory;
    private final boolean immediateRespawn;

    public ListenerManager(Plugin plugin, LessonService lessonService, LessonGuiManager guiManager,
                           Set<String> lessonWorlds, boolean keepInventory, boolean immediateRespawn) {
        this.plugin = plugin;
        this.lessonService = lessonService;
        this.guiManager = guiManager;
        this.lessonWorlds = lessonWorlds;
        this.keepInventory = keepInventory;
        this.immediateRespawn = immediateRespawn;
    }

    public void registerAllListeners() {
        this.registerStudentListeners();
        this.registerTeacherListeners();
        this.registerOtherListeners();
    }

    private void registerStudentListeners() {
        this.plugin.getServer().getPluginManager().registerEvents(
            (Listener) new StudentDefaultsListener(this.lessonService, this.lessonWorlds, 
                                                    this.keepInventory, this.immediateRespawn), 
            this.plugin
        );
        this.plugin.getServer().getPluginManager().registerEvents(
            (Listener) new StudentConnectionListener(this.lessonService), 
            this.plugin
        );
    }

    private void registerTeacherListeners() {
        // TeacherItemListener with full GUI references for World Management, Student Detail, etc.
        this.plugin.getServer().getPluginManager().registerEvents(
            (Listener) new TeacherItemListener(
                this.lessonService,
                this.guiManager.getParticipantsGui(),
                this.guiManager.getWorldMacroGui(),
                this.guiManager.getQuickCommandsGui(),
                this.guiManager.getStudentDetailGui(),
                this.guiManager.getAddStudentConfirmGui(),
                this.guiManager.getTeleportMenuGui(),
                this.guiManager.getNextStudentConfirmGui()
            ), 
            this.plugin
        );
        this.plugin.getServer().getPluginManager().registerEvents(
            (Listener) new TeacherQuitListener(this.lessonService), 
            this.plugin
        );
        this.plugin.getServer().getPluginManager().registerEvents(
            (Listener) new NoteChatListener(this.lessonService), 
            this.plugin
        );
    }

    private void registerOtherListeners() {
        this.plugin.getServer().getPluginManager().registerEvents(
            (Listener) new PvpControlListener(this.lessonService), 
            this.plugin
        );
        
        // Circle of Knights restriction listener
        this.plugin.getServer().getPluginManager().registerEvents(
            (Listener) new CircleRestrictionListener(this.lessonService), 
            this.plugin
        );
        
        // Firework damage prevention listener
        this.plugin.getServer().getPluginManager().registerEvents(
            (Listener) new FireworkDamageListener(this.plugin), 
            this.plugin
        );
        
        // Effects persistence listener (preserves potion effects on death)
        this.plugin.getServer().getPluginManager().registerEvents(
            (Listener) new LessonEffectsPersistenceListener(this.lessonService), 
            this.plugin
        );
    }
}
