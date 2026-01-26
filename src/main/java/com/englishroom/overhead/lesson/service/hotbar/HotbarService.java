package com.englishroom.overhead.lesson.service.hotbar;

import java.util.HashSet;
import java.util.Set;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public class HotbarService {
    private final NamespacedKey lessonItemKey;

    public HotbarService(Plugin plugin) {
        this.lessonItemKey = new NamespacedKey(plugin, "lesson_item");
    }

    public void removeTeacherHotbar(Player teacher) {
        PlayerInventory inv = teacher.getInventory();
        for (int slot = 0; slot < inv.getSize(); slot++) {
            ItemStack item = inv.getItem(slot);
            if (item == null || !item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) continue;
            
            String name = item.getItemMeta().getDisplayName();
            if (name.contains("ניהול עולם") || name.contains("התלמיד הבא") || name.contains("טלפורט לכולם") 
                || name.contains("קונפטי") || name.contains("שינוי GAMEMODE") 
                || name.contains("פקודת השיעור הבאה") || name.contains("מעגל אבירים")) {
                inv.setItem(slot, null);
            }
        }
    }

    public void giveTeacherHotbar(Player teacher) {
        PlayerInventory inv = teacher.getInventory();
        int[] hotbarSlots = new int[]{0, 1, 2, 3, 4};
        ItemStack[] toolbarItems = new ItemStack[]{
            this.makeItem(Material.REDSTONE, ChatColor.GOLD + "ניהול עולם"),
            this.makeItem(Material.RECOVERY_COMPASS, ChatColor.GOLD + "התלמיד הבא"),
            this.makeItem(Material.ENDER_PEARL, ChatColor.GOLD + "טלפורט לכולם"),
            this.makeItem(Material.EMERALD, ChatColor.DARK_AQUA + "פקודת השיעור הבאה.."),
            this.makeItem(Material.SHIELD, ChatColor.GOLD + "מעגל אבירים")
        };
        
        for (int i = 0; i < hotbarSlots.length; i++) {
            int slot = hotbarSlots[i];
            ItemStack existing = inv.getItem(slot);
            if (existing != null && existing.getType() != Material.AIR && !this.moveToFreeSlot(inv, existing, hotbarSlots)) {
                teacher.getWorld().dropItemNaturally(teacher.getLocation(), existing);
            }
            inv.setItem(slot, toolbarItems[i]);
        }
    }
    
    /**
     * Give co-teacher a limited hotbar (subset of teacher abilities).
     * Co-teachers get: knightlock, TP everyone (independent), next student (independent), world management (without step controls)
     */
    public void giveCoTeacherHotbar(Player coTeacher) {
        PlayerInventory inv = coTeacher.getInventory();
        int[] hotbarSlots = new int[]{0, 1, 2, 3};
        ItemStack[] toolbarItems = new ItemStack[]{
            this.makeItem(Material.REDSTONE, ChatColor.LIGHT_PURPLE + "ניהול עולם (עזר)"), // Light purple to distinguish
            this.makeItem(Material.RECOVERY_COMPASS, ChatColor.LIGHT_PURPLE + "התלמיד הבא (עזר)"),
            this.makeItem(Material.ENDER_PEARL, ChatColor.LIGHT_PURPLE + "טלפורט לכולם (עזר)"),
            this.makeItem(Material.SHIELD, ChatColor.LIGHT_PURPLE + "מעגל אבירים (עזר)")
        };
        
        for (int i = 0; i < hotbarSlots.length; i++) {
            int slot = hotbarSlots[i];
            ItemStack existing = inv.getItem(slot);
            if (existing != null && existing.getType() != Material.AIR && !this.moveToFreeSlot(inv, existing, hotbarSlots)) {
                coTeacher.getWorld().dropItemNaturally(coTeacher.getLocation(), existing);
            }
            inv.setItem(slot, toolbarItems[i]);
        }
    }

    private boolean moveToFreeSlot(Inventory inv, ItemStack stack, int[] hotbarSlots) {
        Set<Integer> protectedSlots = new HashSet<>();
        for (int s : hotbarSlots) {
            protectedSlots.add(s);
        }
        for (int i = 0; i < inv.getSize(); i++) {
            if (protectedSlots.contains(i)) continue;
            ItemStack current = inv.getItem(i);
            if (current == null || current.getType() == Material.AIR) {
                inv.setItem(i, stack);
                return true;
            }
        }
        return false;
    }

    private ItemStack makeItem(Material material, String name) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        meta.getPersistentDataContainer().set(this.lessonItemKey, PersistentDataType.BYTE, (byte) 1);
        stack.setItemMeta(meta);
        return stack;
    }
}

