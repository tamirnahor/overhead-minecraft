package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.ui.gui.ConfettiMenuGui;
import com.englishroom.overhead.lesson.ui.gui.ExternalCommandsGui;
import com.englishroom.overhead.lesson.ui.gui.ItemCommandsGui;
import com.englishroom.overhead.lesson.ui.gui.LessonManagementGui;
import com.englishroom.overhead.lesson.ui.gui.LocationsGui;
import com.englishroom.overhead.lesson.ui.gui.MonstersGui;
import com.englishroom.overhead.lesson.ui.gui.ParticipantsGui;
import com.englishroom.overhead.lesson.ui.gui.SchematicCommandsGui;
import com.englishroom.overhead.lesson.ui.gui.SoundboardGui;
import com.englishroom.overhead.lesson.ui.gui.TeachersGui;
import com.englishroom.overhead.lesson.ui.gui.TeleportGui;
import com.englishroom.overhead.lesson.ui.gui.WeatherGui;
import com.englishroom.overhead.lesson.ui.gui.WorldMacroGui;
import java.util.Optional;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.persistence.PersistentDataType;

public final class WorldMacroGuiListener
implements Listener {
    private final LessonService lessonService;
    private final WorldMacroGui gui;
    private final WeatherGui weatherGui;
    private final LessonManagementGui lessonManagementGui;
    private final SoundboardGui soundboardGui;
    private final MonstersGui monstersGui;
    private final TeleportGui teleportGui;
    private final ParticipantsGui participantsGui;
    private final TeachersGui teachersGui;
    private final LocationsGui locationsGui;
    private final ExternalCommandsGui externalCommandsGui;
    private final ItemCommandsGui itemCommandsGui;
    private final SchematicCommandsGui schematicCommandsGui;
    private final ConfettiMenuGui confettiMenuGui;

    public WorldMacroGuiListener(LessonService lessonService, WorldMacroGui gui, WeatherGui weatherGui, LessonManagementGui lessonManagementGui, SoundboardGui soundboardGui, MonstersGui monstersGui, TeleportGui teleportGui, ParticipantsGui participantsGui, TeachersGui teachersGui, LocationsGui locationsGui, ExternalCommandsGui externalCommandsGui, ItemCommandsGui itemCommandsGui, SchematicCommandsGui schematicCommandsGui, ConfettiMenuGui confettiMenuGui) {
        this.lessonService = lessonService;
        this.gui = gui;
        this.weatherGui = weatherGui;
        this.lessonManagementGui = lessonManagementGui;
        this.soundboardGui = soundboardGui;
        this.monstersGui = monstersGui;
        this.teleportGui = teleportGui;
        this.participantsGui = participantsGui;
        this.teachersGui = teachersGui;
        this.locationsGui = locationsGui;
        this.externalCommandsGui = externalCommandsGui;
        this.itemCommandsGui = itemCommandsGui;
        this.schematicCommandsGui = schematicCommandsGui;
        this.confettiMenuGui = confettiMenuGui;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player teacher = (Player)event.getWhoClicked();
        if (!teacher.isOnline()) {
            return;
        }
        if (!teacher.hasPermission("lesson.teacher")) {
            return;
        }
        if (event.getView() == null || event.getView().getTitle() == null) {
            return;
        }
        if (!"ניהול עולם".equals(event.getView().getTitle())) {
            return;
        }
        event.setCancelled(true);
        Optional<LessonSession> sessionOpt = this.lessonService.getSession(teacher.getUniqueId());
        if (!sessionOpt.isPresent()) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל." + ChatColor.GRAY + " הפעלת מאקרו מחייבת שיעור פעיל.");
            return;
        }
        LessonSession session = sessionOpt.get();
        if (!session.getTeacherId().equals(teacher.getUniqueId())) {
            teacher.closeInventory();
            teacher.sendMessage(ChatColor.RED + "אין לך הרשאה לבצע פעולה זו.");
            return;
        }
        if (event.getCurrentItem() == null || event.getCurrentItem().getType().isAir() || event.getCurrentItem().getItemMeta() == null) {
            return;
        }
        if (event.getClick() != ClickType.RIGHT) {
            return;
        }
        String action = (String)event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(this.gui.getActionKey(), PersistentDataType.STRING);
        if (action == null || action.trim().isEmpty()) {
            return;
        }
        switch (action) {
            case "lesson": {
                teacher.openInventory(this.lessonManagementGui.build(session));
                break;
            }
            case "weather": {
                teacher.openInventory(this.weatherGui.build());
                break;
            }
            case "participants": {
                teacher.openInventory(this.participantsGui.build(session));
                break;
            }
            case "teachers": {
                teacher.openInventory(this.teachersGui.build(teacher));
                break;
            }
            case "soundboard": {
                boolean showStop = this.lessonService.getActiveSoundboardSound(teacher.getUniqueId()) != null;
                teacher.openInventory(this.soundboardGui.build(0, showStop));
                break;
            }
            case "monsters": {
                teacher.openInventory(this.monstersGui.build());
                break;
            }
            case "locations": {
                teacher.openInventory(this.locationsGui.build(teacher, this.lessonService));
                break;
            }
            case "item-commands": {
                teacher.openInventory(this.itemCommandsGui.build());
                break;
            }
            case "external-commands": {
                teacher.openInventory(this.externalCommandsGui.build());
                break;
            }
            case "schematic-commands": {
                teacher.openInventory(this.schematicCommandsGui.build());
                break;
            }
            case "confetti": {
                teacher.openInventory(this.confettiMenuGui.build(teacher, this.lessonService));
                break;
            }
            case "back": {
                teacher.closeInventory();
                break;
            }
            default: {
                teacher.sendMessage(ChatColor.YELLOW + "פעולה לא מוכרת: " + action);
            }
        }
    }
}

