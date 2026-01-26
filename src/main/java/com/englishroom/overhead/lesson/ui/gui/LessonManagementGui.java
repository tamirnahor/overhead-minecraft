package com.englishroom.overhead.lesson.ui.gui;

import com.englishroom.overhead.lesson.session.LessonSession;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class LessonManagementGui {
    public static final String TITLE = "ניהול שיעור";
    private final NamespacedKey actionKey;
    private final Map<String, String> labels = new HashMap<String, String>();

    public LessonManagementGui(Plugin plugin) {
        this.actionKey = new NamespacedKey(plugin, "lesson-action");
        this.labels.put("toggle_collision", ChatColor.GOLD + "ביטול התנגשות");
        this.labels.put("note", ChatColor.WHITE + "הערה");
        this.labels.put("gamemode_group", ChatColor.DARK_AQUA + "שינוי מצב משחק קבוצה");
        this.labels.put("reset_timer", ChatColor.BLUE + "איפוס טיימר");
        this.labels.put("previous_step", ChatColor.YELLOW + "שלב קודם");
        this.labels.put("lesson_array", ChatColor.GREEN + "מערך שיעור");
        this.labels.put("next_step", ChatColor.GREEN + "שלב הבא");
        this.labels.put("emergency_lock", ChatColor.RED + "כליאה - חירום בלבד");
        this.labels.put("toggle_pvp", ChatColor.DARK_RED + "PVP בין תלמידים");
        this.labels.put("create_spawner", ChatColor.AQUA + "יצירת ספאוונר");
        this.labels.put("lesson_commands", ChatColor.LIGHT_PURPLE + "פקודות לשיעור");
        this.labels.put("heal_all", ChatColor.RED + "ריפוי כולם");
        this.labels.put("give_cc_all", ChatColor.AQUA + "מתן מטבע אומץ לכולם");
    }

    public Inventory build(LessonSession session) {
        Inventory inv = Bukkit.createInventory(null, (int)27, (String)TITLE);
        inv.setItem(0, this.collisionAction(session, Material.SLIME_BLOCK, this.labels.get("toggle_collision"), "toggle_collision"));
        inv.setItem(2, this.spawnerAction(session, Material.SPAWNER, this.labels.get("create_spawner"), "create_spawner"));
        inv.setItem(4, this.action(Material.PAPER, this.labels.get("note"), "note"));
        inv.setItem(6, this.pvpAction(session, Material.IRON_SWORD, this.labels.get("toggle_pvp"), "toggle_pvp"));
        inv.setItem(8, this.action(Material.EMERALD, this.labels.get("gamemode_group"), "gamemode_group"));
        inv.setItem(10, this.healAction(this.labels.get("heal_all"), "heal_all")); // Heal potion
        inv.setItem(12, this.ccAction(this.labels.get("give_cc_all"), "give_cc_all")); // Give CC to all
        inv.setItem(18, this.action(Material.CLOCK, this.labels.get("reset_timer"), "reset_timer"));
        inv.setItem(20, this.action(Material.ARROW, this.labels.get("previous_step"), "previous_step"));
        inv.setItem(22, this.action(Material.BOOK, this.labels.get("lesson_array"), "lesson_array"));
        inv.setItem(24, this.action(Material.SPECTRAL_ARROW, this.labels.get("next_step"), "next_step"));
        inv.setItem(26, this.action(Material.IRON_BARS, this.labels.get("emergency_lock"), "emergency_lock"));
        return inv;
    }

    public NamespacedKey getActionKey() {
        return this.actionKey;
    }

    private ItemStack action(Material material, String name, String actionId) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName((String)(name == null ? ChatColor.WHITE + actionId : name));
        meta.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, actionId);
        meta.setLore(Arrays.asList(ChatColor.GRAY + "קליק להפעלה"));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack collisionAction(LessonSession session, Material material, String name, String actionId) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, actionId);
        ArrayList<String> lore = new ArrayList<String>();
        lore.add(ChatColor.GRAY + "קליק לביטול התנגשות בין שחקנים");
        if (session.isCollisionDisabled()) {
            lore.add(ChatColor.GREEN + "התנגשות: כבויה (שחקנים לא ידחפו)");
        } else {
            lore.add(ChatColor.YELLOW + "התנגשות: דלוקה (שחקנים ידחפו)");
        }
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack pvpAction(LessonSession session, Material material, String name, String actionId) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, actionId);
        ArrayList<String> lore = new ArrayList<String>();
        lore.add(ChatColor.GRAY + "קליק להפעלה/ביטול");
        if (session.isPvpEnabled()) {
            lore.add(ChatColor.GREEN + "המצב: דלוק");
        } else {
            lore.add(ChatColor.RED + "המצב: מכובה");
        }
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack spawnerAction(LessonSession session, Material material, String name, String actionId) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, actionId);
        ArrayList<String> lore = new ArrayList<String>();
        lore.add(ChatColor.GRAY + "קליק לעדכון מיקום הספאוונר");
        if (session.hasRespawnLocation() && session.getRespawnLocation() != null && session.getRespawnLocation().getWorld() != null) {
            lore.add(ChatColor.GREEN + "ספאוונר מוגדר");
            lore.add(ChatColor.DARK_GRAY + String.format("%s (%.1f, %.1f, %.1f)",
                    session.getRespawnLocation().getWorld().getName(),
                    session.getRespawnLocation().getX(),
                    session.getRespawnLocation().getY(),
                    session.getRespawnLocation().getZ()));
        } else {
            lore.add(ChatColor.RED + "אין ספאוונר מוגדר");
        }
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack healAction(String name, String actionId) {
        ItemStack item = new ItemStack(Material.SPLASH_POTION);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, actionId);
        ArrayList<String> lore = new ArrayList<String>();
        lore.add(ChatColor.GRAY + "קליק לריפוי כל השחקנים");
        lore.add(ChatColor.GREEN + "מחזיר בריאות ורעב מלא לכולם");
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack ccAction(String name, String actionId) {
        ItemStack item = new ItemStack(Material.DIAMOND);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, actionId);
        ArrayList<String> lore = new ArrayList<String>();
        lore.add(ChatColor.GRAY + "קליק לתת מטבע אומץ לכל התלמידים");
        lore.add(ChatColor.AQUA + "כל תלמיד יקבל +1 CC");
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }
}

