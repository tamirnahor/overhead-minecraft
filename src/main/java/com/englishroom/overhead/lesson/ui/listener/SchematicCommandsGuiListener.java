package com.englishroom.overhead.lesson.ui.listener;

import com.englishroom.overhead.lesson.model.Batch;
import com.englishroom.overhead.lesson.model.ExternalComms;
import com.englishroom.overhead.lesson.repository.ExternalCommsRepository;
import com.englishroom.overhead.lesson.ui.gui.SchematicCommandsGui;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

public final class SchematicCommandsGuiListener implements Listener {
    private final Plugin plugin;
    private final SchematicCommandsGui gui;
    private final ExternalCommsRepository repository;

    public SchematicCommandsGuiListener(Plugin plugin, SchematicCommandsGui gui, ExternalCommsRepository repository) {
        this.plugin = plugin;
        this.gui = gui;
        this.repository = repository;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player player = (Player)event.getWhoClicked();
        if (!player.hasPermission("lesson.teacher")) {
            return;
        }
        if (event.getView() == null || event.getView().getTitle() == null) {
            return;
        }
        if (!SchematicCommandsGui.TITLE.equals(event.getView().getTitle())) {
            return;
        }
        event.setCancelled(true);
        if (event.getCurrentItem() == null || event.getCurrentItem().getType().isAir() || event.getCurrentItem().getItemMeta() == null) {
            return;
        }
        if (event.getClick() != ClickType.RIGHT) {
            return;
        }
        String batchName = event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(this.gui.getBatchKey(), PersistentDataType.STRING);
        if (batchName == null || batchName.trim().isEmpty()) {
            return;
        }
        if ("back".equals(batchName)) {
            player.closeInventory();
            return;
        }
        ExternalComms externalComms = this.repository.getExternalComms();
        for (Batch batch : externalComms.getBatches()) {
            if (!batch.getName().equals(batchName)) continue;
            this.executeCommands(player, batch);
            break;
        }
    }

    private void executeCommands(Player player, Batch batch) {
        player.sendMessage(ChatColor.GREEN + "בוצעה סדרת פקודות: " + batch.getName());
        if (batch.getCommands() == null || batch.getCommands().isEmpty()) {
            return;
        }

        long delayTicks = 0L;

        for (String raw : batch.getCommands()) {
            if (raw == null) {
                continue;
            }

            String command = raw.trim();
            if (command.isEmpty()) {
                continue;
            }

            if (command.toLowerCase().startsWith("wait")) {
                String numberPart = command.substring(4).trim();
                if (!numberPart.isEmpty()) {
                    try {
                        int seconds = Integer.parseInt(numberPart);
                        if (seconds > 0) {
                            delayTicks += seconds * 20L;
                        }
                    }
                    catch (NumberFormatException ignored) {
                        // ignore invalid wait format and treat as no-op
                    }
                }
                continue;
            }

            String toExecute = command.startsWith("/") ? command.substring(1) : command;
            long finalDelayTicks = delayTicks;

            new BukkitRunnable() {
                @Override
                public void run() {
                    if (!player.isOnline()) {
                        return;
                    }
                    player.performCommand(toExecute);
                }
            }.runTaskLater(this.plugin, finalDelayTicks);
        }
    }
}
