package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.lesson.service.CustomGameMode;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.AttendanceStatus;
import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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

/**
 * Teleport Menu GUI - opened when teacher right-clicks the ender pearl.
 * Contains "Teleport All" button at top-left, then student heads with pagination.
 */
public final class TeleportMenuGui {
    public static final String TITLE = "תפריט טלפורט";
    private static final int PAGE_SIZE = 45; // Slots 4-44 for students (41 slots)
    private static final int INVENTORY_SIZE = 54;
    private static final int STUDENT_START_SLOT = 4; // Start after teleport-all button and spacing
    private final NamespacedKey keyStudent;
    private final NamespacedKey keyPage;
    private final NamespacedKey keyTeleportAll;
    private final LessonService lessonService;
    private final Plugin plugin;

    public TeleportMenuGui(Plugin plugin, LessonService lessonService) {
        this.plugin = plugin;
        this.keyStudent = new NamespacedKey(plugin, "teleport-student-id");
        this.keyPage = new NamespacedKey(plugin, "teleport-page");
        this.keyTeleportAll = new NamespacedKey(plugin, "teleport-all");
        this.lessonService = lessonService;
    }

    public Inventory build(LessonSession session) {
        return this.build(session, 0);
    }

    public Inventory build(LessonSession session, int page) {
        Inventory inv = Bukkit.createInventory(null, INVENTORY_SIZE, TITLE);
        
        // Slot 0: Teleport All button (ender pearl)
        inv.setItem(0, this.buildTeleportAllItem());
        
        // Slots 1-3: Empty (spacing)
        // Slots 4 onwards: Student heads
        
        List<UUID> students = new ArrayList<>(session.getStudents());
        int totalStudents = students.size();
        int slotsForStudents = INVENTORY_SIZE - STUDENT_START_SLOT - 9; // Reserve last row for nav
        int totalPages = Math.max(1, (int) Math.ceil((double) totalStudents / slotsForStudents));
        int pageIndex = Math.max(0, Math.min(page, totalPages - 1));
        int start = pageIndex * slotsForStudents;
        int end = Math.min(start + slotsForStudents, totalStudents);
        
        int slot = STUDENT_START_SLOT;
        for (int i = start; i < end; i++) {
            UUID studentId = students.get(i);
            inv.setItem(slot++, this.buildStudentItem(session, studentId));
            // Skip to next row if at end of row (before last row)
            if (slot % 9 == 0 && slot >= 45) {
                break;
            }
        }
        
        // Navigation items in last row
        inv.setItem(45, this.navItem(pageIndex > 0, ChatColor.YELLOW + "עמוד קודם", pageIndex - 1));
        inv.setItem(53, this.navItem(pageIndex < totalPages - 1, ChatColor.YELLOW + "עמוד הבא", pageIndex + 1));
        
        return inv;
    }

    private ItemStack buildTeleportAllItem() {
        ItemStack item = new ItemStack(Material.ENDER_PEARL);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.GOLD + "טלפורט לכולם");
        ArrayList<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "לחץ לטלפורט את כל התלמידים אליך");
        meta.setLore(lore);
        meta.getPersistentDataContainer().set(this.keyTeleportAll, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack buildStudentItem(LessonSession session, UUID studentId) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = head.getItemMeta();
        AttendanceStatus status = session.getAttendance(studentId);
        
        // Check if names are hidden for this session
        boolean namesHidden = this.lessonService.isNametagsHidden(session.getTeacherId());
        
        if (meta instanceof SkullMeta skull) {
            OfflinePlayer offline = Bukkit.getOfflinePlayer(studentId);
            skull.setOwningPlayer(offline);
            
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
            
            // Set display name: overhead name first, then username
            ChatColor nameColor = status == AttendanceStatus.PRESENT ? ChatColor.GREEN 
                : (status == AttendanceStatus.ABSENT ? ChatColor.RED : ChatColor.YELLOW);
            
            if (overheadName != null) {
                skull.setDisplayName(nameColor + overheadName);
            } else if (!namesHidden) {
                skull.setDisplayName(nameColor + offline.getName());
            } else {
                int studentIndex = session.getStudents().indexOf(studentId) + 1;
                skull.setDisplayName(nameColor + "תלמיד #" + studentIndex);
            }
            
            ArrayList<String> lore = new ArrayList<>();
            
            // Show overhead name in lore (first priority)
            if (overheadName != null) {
                lore.add(ChatColor.GOLD + "שם: " + overheadName);
            }
            
            // Show username (if names not hidden)
            if (!namesHidden && offline.getName() != null) {
                lore.add(ChatColor.GRAY + "משתמש: " + offline.getName());
            }
            
            // Attendance status
            String statusText = status == AttendanceStatus.PRESENT ? "נוכח" 
                : (status == AttendanceStatus.ABSENT ? "חסר" : "מאחר");
            lore.add(ChatColor.AQUA + "נוכחות: " + statusText);
            
            // Online player info
            Player player = Bukkit.getPlayer(studentId);
            if (player != null) {
                CustomGameMode gm = this.lessonService.getPlayerCustomGamemode(studentId);
                lore.add(ChatColor.BLUE + "מצב משחק: " + gm.getDisplayName());
                // Note: Removed "כינוי" as requested
            }
            
            // Rank and CC info (if names not hidden)
            if (!namesHidden && this.plugin instanceof OverheadCursorPlugin overheadPlugin) {
                lore.add("");
                if (rankDef != null) {
                    lore.add(ChatColor.LIGHT_PURPLE + "דרגה: " + rankDef.name + " (" + rank + ")");
                }
                lore.add(ChatColor.GREEN + "מטבעות אומץ: " + overheadPlugin.formatCC(cc) + " ¢¢");
            }
            
            lore.add("");
            lore.add(ChatColor.YELLOW + "קליק שמאלי - טלפורט התלמיד אליך");
            lore.add(ChatColor.AQUA + "קליק ימני - טלפורט אליו");
            
            skull.setLore(lore);
            skull.getPersistentDataContainer().set(this.keyStudent, PersistentDataType.STRING, studentId.toString());
            skull.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            head.setItemMeta(skull);
        }
        return head;
    }

    public NamespacedKey getStudentKey() {
        return this.keyStudent;
    }

    public NamespacedKey getPageKey() {
        return this.keyPage;
    }

    public NamespacedKey getTeleportAllKey() {
        return this.keyTeleportAll;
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

