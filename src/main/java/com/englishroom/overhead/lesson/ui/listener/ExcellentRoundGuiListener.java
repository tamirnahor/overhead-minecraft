package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.lesson.command.LessonCommand;
import com.englishroom.overhead.lesson.service.excellent.ExcellentRoundService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * GUI listener for the Excellent Round feature.
 */
public class ExcellentRoundGuiListener implements Listener {

    private static final String GUI_TITLE_PREFIX = "מצטיין:";
    
    private final OverheadCursorPlugin plugin;

    public ExcellentRoundGuiListener(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        Component titleComponent = event.getView().title();
        String title = getPlainText(titleComponent);

        // Check if this is an excellent round GUI
        if (!title.contains(GUI_TITLE_PREFIX)) {
            return;
        }

        event.setCancelled(true);

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }

        LessonCommand lessonCommand = plugin.getLessonCommand();
        if (lessonCommand == null) {
            return;
        }

        ExcellentRoundService excellentRoundService = lessonCommand.getExcellentRoundService();
        if (excellentRoundService == null) {
            return;
        }

        // Check if this is the skip button
        if (clicked.getType() == Material.BARRIER) {
            excellentRoundService.handleExcellenceClick(player, "Skipped");
            return;
        }

        // Get the label from the item's display name
        ItemMeta meta = clicked.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            String label = getPlainText(meta.displayName());
            if (!label.isBlank()) {
                excellentRoundService.handleExcellenceClick(player, label);
            }
        }
    }

    @EventHandler
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();

        LessonCommand lessonCommand = plugin.getLessonCommand();
        if (lessonCommand == null) {
            return;
        }

        ExcellentRoundService excellentRoundService = lessonCommand.getExcellentRoundService();
        if (excellentRoundService == null) {
            return;
        }

        // Check if this player has a pending excellent note
        if (!excellentRoundService.hasPendingNote(player.getUniqueId())) {
            return;
        }

        // Cancel the chat message
        event.setCancelled(true);

        String message = event.getMessage().trim();

        // Handle on main thread
        org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
            excellentRoundService.handleChatNote(player, message);
        });
    }

    private String getPlainText(Component component) {
        if (component == null) {
            return "";
        }
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}

