import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

public final class GuiListener implements Listener {
    private final ItemStacks plugin;

    public GuiListener(ItemStacks plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getInventory().getHolder() instanceof AdminGui.MainHolder) {
            event.setCancelled(true);
            if (event.getRawSlot() == 11) plugin.getAdminGui().openSettings(player);
            else if (event.getRawSlot() == 15) plugin.getAdminGui().openLanguages(player, true);
            else if (event.getRawSlot() == 26) player.closeInventory();
            return;
        }
        if (event.getInventory().getHolder() instanceof AdminGui.SettingsHolder) {
            event.setCancelled(true);
            int slot = event.getRawSlot();
            if (slot == 26) {
                plugin.getAdminGui().openMain(player);
            } else if (slot == 10) {
                plugin.getChatInput().request(player, "chat-prompt-global", input -> {
                    if (input.equalsIgnoreCase("off") || input.equalsIgnoreCase("none")) {
                        plugin.setGlobalSettings(null, new ArrayList<>(plugin.getGlobalExceptions()));
                        plugin.updateStacks();
                    } else {
                        Integer size = plugin.parseStackSizeInput(input);
                        if (size == null) player.sendMessage(plugin.msg("error-number"));
                        else {
                            plugin.setGlobalSettings(size, new ArrayList<>(plugin.getGlobalExceptions()));
                            plugin.updateStacks();
                        }
                    }
                    plugin.getAdminGui().openSettings(player);
                });
            } else if (slot == 12) {
                plugin.getChatInput().request(player, "chat-prompt-exc", input -> {
                    List<Material> exceptions = plugin.parseExceptions(input);
                    if (exceptions == null) player.sendMessage(plugin.msg("error-exceptions"));
                    else {
                        plugin.setGlobalSettings(plugin.getGlobalStackSize(), exceptions);
                        plugin.updateStacks();
                    }
                    plugin.getAdminGui().openSettings(player);
                });
            } else if (slot == 15) {
                plugin.getChatInput().request(player, "chat-confirm-reset-all", input -> {
                    if (isConfirmation(input)) {
                        if (plugin.resetAllSettings()) player.sendMessage("§a" + plugin.msg("reset-all-success"));
                        else player.sendMessage(plugin.msg("save-failed"));
                    } else {
                        player.sendMessage(plugin.msg("chat-cancel"));
                    }
                    plugin.getAdminGui().openSettings(player);
                });
            } else if (slot >= 19 && slot <= 23) {
                String[] keys = {"update-on-join", "update-on-open", "update-on-close", "update-on-pickup", "update-on-click"};
                plugin.toggleConfig(keys[slot - 19]);
                plugin.getAdminGui().openSettings(player);
            } else if (slot == 24) {
                plugin.setMergeDrops(!plugin.isMergeDropsEnabled());
                plugin.getAdminGui().openSettings(player);
            }
            return;
        }
        if (event.getInventory().getHolder() instanceof AdminGui.LangHolder holder) {
            event.setCancelled(true);
            int slot = event.getRawSlot();
            if (slot == 26) {
                plugin.getAdminGui().openMain(player);
            } else if (slot == 18) {
                String previous = plugin.getPreviousLanguages().remove(player.getUniqueId());
                if (previous != null) plugin.setLanguage(previous);
                player.closeInventory();
                player.sendMessage(plugin.msg("chat-cancel"));
            } else {
                String language = holder.getLanguage(slot);
                if (language == null) return;
                if (hasLanguageFile(language)) {
                    plugin.setLanguage(language);
                    plugin.getAdminGui().openLanguages(player, false);
                } else {
                    plugin.downloadLanguage(player, language);
                }
            }
        }
    }

    private boolean hasLanguageFile(String language) {
        String fileName = switch (language.toLowerCase()) {
            case "en", "us_en" -> "US_en";
            case "ru", "ru_ru" -> "RU_ru";
            default -> language;
        };
        return new java.io.File(plugin.getDataFolder(), "languages/" + fileName + ".json").isFile();
    }

    private boolean isConfirmation(String input) {
        return input.equalsIgnoreCase("yes") || input.equalsIgnoreCase("да") || input.equalsIgnoreCase("confirm");
    }
}
