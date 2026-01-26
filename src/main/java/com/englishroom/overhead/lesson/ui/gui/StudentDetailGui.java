package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.lesson.service.CustomGameMode;
import com.englishroom.overhead.lesson.service.LessonService;
import com.englishroom.overhead.lesson.session.AttendanceStatus;
import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.ArrayList;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class StudentDetailGui {
    public static final String TITLE = "כרטיס תלמיד";
    private final NamespacedKey keyStudent;
    private final LessonService lessonService;
    private final Plugin plugin;

    public StudentDetailGui(Plugin plugin, LessonService lessonService) {
        this.plugin = plugin;
        this.keyStudent = new NamespacedKey(plugin, "student-id");
        this.lessonService = lessonService;
    }

    public Inventory build(LessonSession session, UUID studentId) {
        OfflinePlayer offline = Bukkit.getOfflinePlayer((UUID)studentId);
        Inventory inv = Bukkit.createInventory(null, (int)27, (String)TITLE);
        // Layout: Head at top-left (slot 0), Iron bars at second row second slot (slot 10)
        inv.setItem(0, this.headItem(offline, session.getAttendance(studentId), studentId, session.getTeacherId()));
        inv.setItem(8, this.simple(Material.FIREWORK_ROCKET, ChatColor.GOLD + "🏆 " + ChatColor.AQUA + "זיקוקי ניצחון" + ChatColor.GOLD + " 🏆"));
        inv.setItem(9, this.simple(Material.ENDER_EYE, ChatColor.GREEN + "טלפורט אל התלמיד"));
        inv.setItem(10, this.isolationBoxItem(studentId));
        inv.setItem(11, this.simple(Material.WRITABLE_BOOK, ChatColor.GOLD + "שלח פקודה"));
        inv.setItem(12, this.simple(Material.DIAMOND, ChatColor.AQUA + "מטבעות"));
        inv.setItem(13, this.simple(Material.ENDER_PEARL, ChatColor.GREEN + "טלפורט למדריך"));
        inv.setItem(14, this.gamemodeButton(session, studentId));
        inv.setItem(15, this.simple(Material.CHEST, ChatColor.BLUE + "פתיחת אינבנטורי"));
        inv.setItem(22, this.buildKickItem());
        return inv;
    }
    
    private ItemStack isolationBoxItem(UUID studentId) {
        boolean isIsolated = this.lessonService.isStudentInIsolation(studentId);
        ItemStack item = new ItemStack(Material.IRON_BARS);
        ItemMeta meta = item.getItemMeta();
        if (isIsolated) {
            meta.setDisplayName(ChatColor.GREEN + "שחרור מבידוד");
            ArrayList<String> lore = new ArrayList<String>();
            lore.add(ChatColor.GRAY + "לחץ לשחרור התלמיד מהבידוד");
            lore.add(ChatColor.GRAY + "והחזרתו למדריך");
            meta.setLore(lore);
        } else {
            meta.setDisplayName(ChatColor.RED + "בידוד");
            ArrayList<String> lore = new ArrayList<String>();
            lore.add(ChatColor.GRAY + "לחץ לבידוד התלמיד");
            lore.add(ChatColor.GRAY + "מעל המדריך בתוך קופסת מחסומים");
            meta.setLore(lore);
        }
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack simple(Material mat, String name) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack headItem(OfflinePlayer player, AttendanceStatus status, UUID studentId, UUID teacherId) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = head.getItemMeta();
        if (meta instanceof SkullMeta) {
            SkullMeta skull = (SkullMeta)meta;
            skull.setOwningPlayer(player);
            
            // Check if names are hidden
            boolean namesHidden = this.lessonService.isNametagsHidden(teacherId);
            
            // Get overhead name
            String overheadName = null;
            if (this.plugin instanceof OverheadCursorPlugin overheadPlugin) {
                overheadName = overheadPlugin.getStoredText(studentId);
                if (overheadName != null && (overheadName.isEmpty() || overheadName.equals("NEW"))) {
                    overheadName = null;
                }
            }
            
            // Set display name: overhead name if available, or username if names not hidden
            if (overheadName != null) {
                skull.setDisplayName(ChatColor.GOLD + overheadName);
            } else if (!namesHidden) {
                skull.setDisplayName(ChatColor.GOLD + player.getName());
            } else {
                skull.setDisplayName(ChatColor.GOLD + "תלמיד");
            }
            
            ArrayList<String> lore = new ArrayList<String>();
            
            // Show overhead name in lore if it exists
            if (overheadName != null) {
                lore.add(ChatColor.LIGHT_PURPLE + "שם: " + overheadName);
            }
            
            // Show username only if names are not hidden
            if (!namesHidden && player.getName() != null) {
                lore.add(ChatColor.GRAY + "משתמש: " + player.getName());
            }
            
            lore.add(ChatColor.AQUA + "נוכחות: " + status.name());
            Player onlinePlayer = player.getPlayer();
            if (onlinePlayer != null) {
                lore.add(ChatColor.GREEN + "מצב משחק: " + onlinePlayer.getGameMode().name());
                String realName = onlinePlayer.getName();
                String displayName = onlinePlayer.getDisplayName();
                if (!namesHidden && !realName.equals(displayName)) {
                    lore.add(ChatColor.YELLOW + "כינוי: " + displayName);
                }
            }
            skull.setLore(lore);
            skull.getPersistentDataContainer().set(this.keyStudent, PersistentDataType.STRING, studentId.toString());
            head.setItemMeta((ItemMeta)skull);
        }
        return head;
    }

    private ItemStack gamemodeButton(LessonSession session, UUID studentId) {
        ItemStack item = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.LIGHT_PURPLE + "החלפת מצב משחק");
        ArrayList<String> lore = new ArrayList<String>();
        Player student = Bukkit.getPlayer((UUID)studentId);
        if (student != null) {
            CustomGameMode currentGamemode = this.lessonService.getPlayerCustomGamemode(studentId);
            lore.add(ChatColor.GRAY + "נוכחי: " + currentGamemode.getDisplayName());
        } else {
            lore.add(ChatColor.GRAY + "נוכחי: לא ידוע");
        }
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack buildKickItem() {
        ItemStack item = new ItemStack(Material.OAK_DOOR);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.RED + "הוצאת התלמיד מהשיעור");
        ArrayList<String> lore = new ArrayList<String>();
        lore.add(ChatColor.GRAY + "לחץ להוצאת התלמיד");
        lore.add(ChatColor.GRAY + "מרשימת השיעור הנוכחי");
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    public NamespacedKey getStudentKey() {
        return this.keyStudent;
    }
}

