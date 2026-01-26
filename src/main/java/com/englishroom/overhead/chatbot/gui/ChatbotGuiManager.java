package com.englishroom.overhead.chatbot.gui;

import com.englishroom.overhead.chatbot.model.ChatbotAnswer;
import com.englishroom.overhead.chatbot.model.ChatbotConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * Manages the chatbot GUI display.
 */
public class ChatbotGuiManager {
    
    // GUI size: 3 rows (27 slots)
    private static final int GUI_SIZE = 27;
    
    // Book slot: top-left (slot 0)
    private static final int BOOK_SLOT = 0;
    
    // Cancel button slot: bottom-right (slot 26)
    private static final int CANCEL_SLOT = 26;
    
    // Middle row starts at slot 9, answers centered
    private static final int MIDDLE_ROW_START = 9;

    /**
     * Custom inventory holder to identify chatbot GUIs.
     */
    public static class ChatbotInventoryHolder implements InventoryHolder {
        private final String chatId;
        private Inventory inventory;

        public ChatbotInventoryHolder(String chatId) {
            this.chatId = chatId;
        }

        public String getChatId() {
            return chatId;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }
    }

    /**
     * Open the chatbot GUI for a player.
     */
    public void openChatbotGui(Player player, ChatbotConfig config) {
        ChatbotInventoryHolder holder = new ChatbotInventoryHolder(config.getChatId());
        
        // Create inventory with Hebrew title
        Component title = Component.text(config.getChatLabel())
                .color(NamedTextColor.GOLD)
                .decorate(TextDecoration.BOLD);
        
        Inventory inventory = Bukkit.createInventory(holder, GUI_SIZE, title);
        holder.setInventory(inventory);

        // Add book item (top-left)
        inventory.setItem(BOOK_SLOT, createBookItem(config));

        // Add answer items (middle row, centered)
        addAnswerItems(inventory, config);

        // Add cancel button (bottom-right)
        inventory.setItem(CANCEL_SLOT, createCancelItem());

        // Fill empty slots with glass panes for aesthetics
        fillEmptySlots(inventory);

        player.openInventory(inventory);
    }

    /**
     * Create the book item with instructions.
     */
    private ItemStack createBookItem(ChatbotConfig config) {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        ItemMeta meta = book.getItemMeta();

        if (meta != null) {
            // Title
            meta.displayName(Component.text(config.getChatLabel())
                    .color(NamedTextColor.GOLD)
                    .decorate(TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false));

            // Lore (description)
            List<Component> lore = new ArrayList<>();
            lore.add(Component.empty());
            
            // Word wrap the description
            String description = config.getChatDescription();
            List<String> wrappedLines = wordWrap(description, 35);
            for (String line : wrappedLines) {
                lore.add(Component.text(line)
                        .color(NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));
            }
            
            lore.add(Component.empty());
            lore.add(Component.text("בחרו תשובה מהשורה האמצעית")
                    .color(NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false));

            meta.lore(lore);
            book.setItemMeta(meta);
        }

        return book;
    }

    /**
     * Add answer items to the middle row.
     */
    private void addAnswerItems(Inventory inventory, ChatbotConfig config) {
        List<ChatbotAnswer> answers = config.getAnswers();
        if (answers == null || answers.isEmpty()) {
            return;
        }

        // Calculate starting slot to center the answers
        // Middle row is slots 9-17 (9 slots)
        // For 5 answers max, we want to center them
        int answerCount = Math.min(answers.size(), 5);
        int startSlot = MIDDLE_ROW_START + (9 - answerCount) / 2;

        for (int i = 0; i < answerCount; i++) {
            ChatbotAnswer answer = answers.get(i);
            ItemStack item = createAnswerItem(answer, i);
            inventory.setItem(startSlot + i, item);
        }
    }

    /**
     * Create an answer item.
     */
    private ItemStack createAnswerItem(ChatbotAnswer answer, int index) {
        Material material = answer.getItem() != null ? answer.getItem() : getDefaultMaterial(index);
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            // Display name (the answer label)
            meta.displayName(Component.text(answer.getLabel())
                    .color(NamedTextColor.GREEN)
                    .decorate(TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false));

            // Lore (description)
            List<Component> lore = new ArrayList<>();
            lore.add(Component.empty());

            // Word wrap the description
            String description = answer.getDescription();
            if (description != null && !description.isEmpty()) {
                List<String> wrappedLines = wordWrap(description, 35);
                for (String line : wrappedLines) {
                    lore.add(Component.text(line)
                            .color(NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false));
                }
            }

            lore.add(Component.empty());
            lore.add(Component.text("לחצו לבחירה")
                    .color(NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false));

            meta.lore(lore);
            item.setItemMeta(meta);
        }

        return item;
    }

    /**
     * Create the cancel button.
     */
    private ItemStack createCancelItem() {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.displayName(Component.text("בטל")
                    .color(NamedTextColor.RED)
                    .decorate(TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false));

            List<Component> lore = new ArrayList<>();
            lore.add(Component.empty());
            lore.add(Component.text("לחצו לסגירת התפריט")
                    .color(NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text("(לא יקפיא את השיחה)")
                    .color(NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false));

            meta.lore(lore);
            item.setItemMeta(meta);
        }

        return item;
    }

    /**
     * Fill empty slots with glass panes.
     */
    private void fillEmptySlots(Inventory inventory) {
        ItemStack filler = createFillerItem();
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, filler);
            }
        }
    }

    /**
     * Create a filler item (gray glass pane).
     */
    private ItemStack createFillerItem() {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(" "));
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * Get default material for answer based on index.
     */
    private Material getDefaultMaterial(int index) {
        return switch (index) {
            case 0 -> Material.LIME_WOOL;
            case 1 -> Material.YELLOW_WOOL;
            case 2 -> Material.LIGHT_BLUE_WOOL;
            case 3 -> Material.PINK_WOOL;
            case 4 -> Material.ORANGE_WOOL;
            default -> Material.WHITE_WOOL;
        };
    }

    /**
     * Word wrap text to fit in item lore.
     */
    private List<String> wordWrap(String text, int maxLength) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return lines;
        }

        String[] words = text.split(" ");
        StringBuilder currentLine = new StringBuilder();

        for (String word : words) {
            if (currentLine.length() + word.length() + 1 > maxLength) {
                if (currentLine.length() > 0) {
                    lines.add(currentLine.toString().trim());
                    currentLine = new StringBuilder();
                }
            }
            currentLine.append(word).append(" ");
        }

        if (currentLine.length() > 0) {
            lines.add(currentLine.toString().trim());
        }

        return lines;
    }

    /**
     * Check if an inventory is a chatbot GUI.
     */
    public static boolean isChatbotGui(Inventory inventory) {
        return inventory != null && inventory.getHolder() instanceof ChatbotInventoryHolder;
    }

    /**
     * Get the chat ID from a chatbot GUI.
     */
    public static String getChatIdFromGui(Inventory inventory) {
        if (inventory != null && inventory.getHolder() instanceof ChatbotInventoryHolder holder) {
            return holder.getChatId();
        }
        return null;
    }

    /**
     * Check if a slot is the book slot.
     */
    public static boolean isBookSlot(int slot) {
        return slot == BOOK_SLOT;
    }

    /**
     * Check if a slot is the cancel slot.
     */
    public static boolean isCancelSlot(int slot) {
        return slot == CANCEL_SLOT;
    }

    /**
     * Check if a slot is an answer slot (middle row, not filler).
     */
    public static boolean isAnswerSlot(int slot) {
        return slot >= MIDDLE_ROW_START && slot < MIDDLE_ROW_START + 9;
    }
}

