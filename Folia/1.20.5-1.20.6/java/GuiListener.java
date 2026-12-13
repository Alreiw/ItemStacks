import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class GuiListener implements Listener {
    private final ItemStacks plugin;

    public GuiListener(ItemStacks plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        if (event.getInventory().getHolder() instanceof AdminGui.MainHolder) {
            event.setCancelled(true);
            int slot = event.getRawSlot();
            if (slot == 26) player.closeInventory();
            else if (slot == 11) plugin.getAdminGui().openSettings(player);
            else if (slot == 15) plugin.getAdminGui().openLanguages(player, true);
        } 
        else if (event.getInventory().getHolder() instanceof AdminGui.SettingsHolder) {
            event.setCancelled(true);
            int slot = event.getRawSlot();
            if (slot == 26) plugin.getAdminGui().openMain(player);
            else if (slot == 10) {
                player.closeInventory();
                plugin.getChatInput().request(player, "chat-prompt-global", input -> {
                    try {
                        int size = Integer.parseInt(input);
                        if (size < 1 || size > 99) throw new NumberFormatException();
                        plugin.setGlobalStackSize(size, new ArrayList<>(plugin.getGlobalExceptions()));
                        player.sendMessage("§a" + plugin.msg("gui-global") + size);
                    } catch (NumberFormatException e) {
                        player.sendMessage(plugin.msg("error-number"));
                    }
                    plugin.getAdminGui().openSettings(player);
                });
            } else if (slot == 12) {
                player.closeInventory();
                plugin.getChatInput().request(player, "chat-prompt-exc", input -> {
                    List<Material> exc = plugin.parseExceptions(input);
                    if (exc == null) player.sendMessage(plugin.msg("error-exceptions"));
                    else {
                        plugin.setGlobalStackSize(plugin.getGlobalStackSize() == null ? 64 : plugin.getGlobalStackSize(), exc);
                        player.sendMessage("§a" + plugin.msg("gui-exceptions") + " updated.");
                    }
                    plugin.getAdminGui().openSettings(player);
                });
            } else if (slot == 15) {
                player.closeInventory();
                plugin.getChatInput().request(player, "chat-confirm-reset-all", input -> {
                    if (input.equalsIgnoreCase("да") || input.equalsIgnoreCase("yes") || input.equalsIgnoreCase("confirm")) {
                        plugin.resetAllSettings();
                        player.sendMessage("§a" + plugin.msg("reset-all-success"));
                    } else {
                        player.sendMessage(plugin.msg("chat-cancel"));
                    }
                    plugin.getAdminGui().openSettings(player);
                });
            } else if (slot >= 19 && slot <= 23) {
                String[] keys = {"update-on-join", "update-on-open", "update-on-close", "update-on-pickup", "update-on-click"};
                String key = keys[slot - 19];
                plugin.getConfig().set(key, !plugin.getConfig().getBoolean(key, true));
                plugin.saveConfig();
                plugin.getAdminGui().openSettings(player);
            } else if (slot == 24) {
                plugin.setMergeDrops(!plugin.isMergeDropsEnabled());
                plugin.getAdminGui().openSettings(player);
            }
        }
        else if (event.getInventory().getHolder() instanceof AdminGui.LangHolder) {
            event.setCancelled(true);
            int slot = event.getRawSlot();
            if (slot == 26) plugin.getAdminGui().openMain(player);
            else if (slot == 18) {
                String prev = plugin.getPreviousLanguages().getOrDefault(player.getUniqueId(), "en");
                plugin.setLanguage(prev);
                player.closeInventory();
                player.sendMessage("§c" + plugin.msg("chat-cancel"));
            } else {
                ItemStack clicked = event.getCurrentItem();
                if (clicked != null && clicked.hasItemMeta()) {
                    String displayName = PlainTextComponentSerializer.plainText().serialize(clicked.getItemMeta().displayName());
                    String lang = displayName.split(" ")[0].replace("§a", "").replace("§7", "").toLowerCase().trim();
                    
                    if (clicked.getType() == Material.PAPER || clicked.getType() == Material.MAP) {
                        if (!new java.io.File(plugin.getDataFolder(), "languages/" + lang + ".json").exists()) {
                            player.closeInventory();
                            plugin.downloadLanguage(player, lang);
                        } else {
                            plugin.setLanguage(lang);
                            plugin.getAdminGui().openLanguages(player, false);
                        }
                    }
                }
            }
        }
    }
}