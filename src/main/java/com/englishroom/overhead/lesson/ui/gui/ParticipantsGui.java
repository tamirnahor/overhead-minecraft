package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.lesson.service.CustomGameMode;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.AttendanceStatus;
import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.ArrayList;
import java.util.Collections;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class ParticipantsGui {
    public static final String TITLE = "ניהול משתתפים";
    private static final int PAGE_SIZE = 45;
    private static final int INVENTORY_SIZE = 54;
    private final NamespacedKey keyStudent;
    private final NamespacedKey keyPage;
    private final LessonService lessonService;
    private final Plugin plugin;

    public ParticipantsGui(Plugin plugin, LessonService lessonService) {
        this.plugin = plugin;
        this.keyStudent = new NamespacedKey(plugin, "student-id");
        this.keyPage = new NamespacedKey(plugin, "student-page");
        this.lessonService = lessonService;
    }

    public Inventory build(LessonSession session) {
        return this.build(session, 0);
    }

    public Inventory build(LessonSession session, int page) {
        Inventory inv = Bukkit.createInventory(null, (int)54, (String)TITLE);
        ArrayList<UUID> allParticipants = new ArrayList<UUID>();
        allParticipants.add(session.getTeacherId());
        allParticipants.addAll(session.getStudents());
        int totalStudents = allParticipants.size();
        int totalPages = Math.max(1, (int)Math.ceil((double)totalStudents / 45.0));
        int pageIndex = Math.max(0, Math.min(page, totalPages - 1));
        int start = pageIndex * 45;
        int end = Math.min(start + 45, totalStudents);
        int slot = 0;
        for (int i = start; i < end; ++i) {
            UUID participantId = (UUID)allParticipants.get(i);
            inv.setItem(slot++, this.buildStudentItem(session, participantId));
        }
        inv.setItem(45, this.navItem(pageIndex > 0, ChatColor.YELLOW + "עמוד קודם", pageIndex - 1));
        inv.setItem(53, this.navItem(pageIndex < totalPages - 1, ChatColor.YELLOW + "עמוד הבא", pageIndex + 1));
        return inv;
    }

    public ItemStack buildStudentItem(LessonSession session, UUID studentId) {
        ItemStack head;
        ItemMeta meta;
        AttendanceStatus status = session.getAttendance(studentId);
        if (studentId.equals(session.getTeacherId())) {
            status = AttendanceStatus.PRESENT;
        }
        
        // Check if names are hidden for this session
        boolean namesHidden = this.lessonService.isNametagsHidden(session.getTeacherId());
        boolean isTeacher = studentId.equals(session.getTeacherId());
        
        if ((meta = (head = new ItemStack(Material.PLAYER_HEAD)).getItemMeta()) instanceof SkullMeta) {
            SkullMeta skull = (SkullMeta)meta;
            OfflinePlayer offline = Bukkit.getOfflinePlayer((UUID)studentId);
            skull.setOwningPlayer(offline);
            ChatColor nameColor = status == AttendanceStatus.PRESENT ? ChatColor.GREEN : (status == AttendanceStatus.ABSENT ? ChatColor.RED : ChatColor.YELLOW);
            
            // Get overhead name first
            String overheadName = null;
            int rank = 0;
            long cc = 0;
            OverheadCursorPlugin.RankDefinition rankDef = null;
            
            if (this.plugin instanceof OverheadCursorPlugin overheadPlugin) {
                overheadName = overheadPlugin.getStoredText(studentId);
                if (overheadName != null && (overheadName.isEmpty() || overheadName.equals("NEW"))) {
                    overheadName = null;
                }
                rank = overheadPlugin.getStoredRank(studentId);
                cc = overheadPlugin.getStoredCC(studentId);
                rankDef = overheadPlugin.getRankDefinition(rank);
            }
            
            // Set display name: overhead name first, then username if no overhead name
            String displayNameText;
            if (overheadName != null) {
                displayNameText = overheadName;
            } else if (namesHidden && !isTeacher) {
                int studentIndex = session.getStudents().indexOf(studentId) + 1;
                displayNameText = "תלמיד #" + studentIndex;
            } else {
                displayNameText = offline.getName();
            }
            skull.setDisplayName(nameColor + displayNameText);
            
            ArrayList<String> lore = new ArrayList<String>();
            
            // Show overhead name first in lore
            if (overheadName != null) {
                lore.add(ChatColor.GOLD + "שם: " + overheadName);
            }
            
            // Show username (if not hidden)
            if (!namesHidden || isTeacher) {
                if (offline.getName() != null) {
                    lore.add(ChatColor.GRAY + "משתמש: " + offline.getName());
                }
            }
            
            // Attendance status
            String statusText = status == AttendanceStatus.PRESENT ? "נוכח" : (status == AttendanceStatus.ABSENT ? "חסר" : "מאחר");
            lore.add(ChatColor.AQUA + "נוכחות: " + statusText);
            
            // Gamemode (without "כינוי" which was removed)
            Player player = Bukkit.getPlayer((UUID)studentId);
            if (player != null) {
                CustomGameMode gm = this.lessonService.getPlayerCustomGamemode(studentId);
                lore.add(ChatColor.BLUE + "מצב משחק: " + gm.getDisplayName());
            }
            
            // Show rank and CC from OverheadCursorPlugin (Integration feature)
            // Only show these details if names are not hidden, or it's the teacher
            if (!namesHidden || isTeacher) {
                if (this.plugin instanceof OverheadCursorPlugin) {
                    lore.add("");
                    if (rankDef != null) {
                        lore.add(ChatColor.LIGHT_PURPLE + "דרגה: " + rankDef.name + " (" + rank + ")");
                    }
                    lore.add(ChatColor.GREEN + "מטבעות אומץ: " + ((OverheadCursorPlugin)this.plugin).formatCC(cc) + " ¢¢");
                }
            }
            
            lore.add("");
            lore.add(ChatColor.YELLOW + "קליק שמאלי לשינוי מצב נוכחות");
            lore.add(ChatColor.AQUA + "קליק ימני לפתיחת כרטיס תלמיד");
            if (player != null) {
                lore.add(ChatColor.GREEN + "Shift+קליק ימני לטלפורט אליך");
            }
            skull.setLore(lore);
            skull.getPersistentDataContainer().set(this.keyStudent, PersistentDataType.STRING, studentId.toString());
            skull.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES});
            head.setItemMeta((ItemMeta)skull);
        }
        return head;
    }

    public NamespacedKey getStudentKey() {
        return this.keyStudent;
    }

    public NamespacedKey getPageKey() {
        return this.keyPage;
    }

    private ItemStack navItem(boolean enabled, String name, int targetPage) {
        ItemStack item = new ItemStack(enabled ? Material.ARROW : Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        if (enabled) {
            meta.getPersistentDataContainer().set(this.keyPage, PersistentDataType.INTEGER, targetPage);
            meta.setLore(Collections.singletonList(ChatColor.GRAY + "קליק לדפדוף"));
        }
        item.setItemMeta(meta);
        return item;
    }
}

