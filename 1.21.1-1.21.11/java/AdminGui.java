import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public final class AdminGui {
    private static final int[] LANGUAGE_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
    private final ItemStacks plugin;

    public AdminGui(ItemStacks plugin) {
        this.plugin = plugin;
    }

    public void openMain(Player player) {
        Inventory inventory = Bukkit.createInventory(new MainHolder(), 27, plugin.msg("gui-title"));
        inventory.setItem(11, createItem(Material.COMPARATOR, "§6" + plugin.msg("gui-settings"), "§7" + plugin.msg("gui-lore")));
        inventory.setItem(15, createItem(Material.WRITABLE_BOOK, "§e" + plugin.msg("gui-lang-menu"), "§7" + plugin.msg("gui-lore")));
        inventory.setItem(26, createItem(Material.BARRIER, "§c" + plugin.msg("gui-close")));
        player.openInventory(inventory);
    }

    public void openSettings(Player player) {
        Inventory inventory = Bukkit.createInventory(new SettingsHolder(), 27, plugin.msg("gui-settings"));
        String globalSize = plugin.getGlobalStackSize() == null ? plugin.msg("gui-off") : plugin.getGlobalStackSize().toString();
        inventory.setItem(10, createItem(Material.PAPER, "§6" + plugin.msg("gui-global") + globalSize, "§7" + plugin.msg("gui-lore")));
        List<String> exceptionLore = new ArrayList<>();
        if (plugin.getGlobalExceptions().isEmpty()) exceptionLore.add("§7" + plugin.msg("gui-none"));
        else for (Material material : plugin.getGlobalExceptions()) exceptionLore.add("§e- " + material.name().toLowerCase());
        exceptionLore.add("§8" + plugin.msg("gui-lore"));
        inventory.setItem(12, createItem(Material.BARRIER, "§c" + plugin.msg("gui-exceptions"), exceptionLore.toArray(new String[0])));
        inventory.setItem(15, createItem(Material.TNT, "§4" + plugin.msg("gui-reset-all"), "§c" + plugin.msg("gui-reset-all-warning")));
        inventory.setItem(19, createToggle("update-on-join", plugin.msg("gui-toggle-join")));
        inventory.setItem(20, createToggle("update-on-open", plugin.msg("gui-toggle-open")));
        inventory.setItem(21, createToggle("update-on-close", plugin.msg("gui-toggle-close")));
        inventory.setItem(22, createToggle("update-on-pickup", plugin.msg("gui-toggle-pickup")));
        inventory.setItem(23, createToggle("update-on-click", plugin.msg("gui-toggle-click")));
        inventory.setItem(24, createToggle(plugin.isMergeDropsEnabled(), plugin.msg("gui-merge")));
        inventory.setItem(26, createItem(Material.ARROW, "§f" + plugin.msg("gui-back")));
        player.openInventory(inventory);
    }

    public void openLanguages(Player player, boolean savePrevious) {
        if (savePrevious) plugin.getPreviousLanguages().put(player.getUniqueId(), plugin.getLanguage());
        LangHolder holder = new LangHolder();
        Inventory inventory = Bukkit.createInventory(holder, 27, plugin.msg("gui-lang-title"));
        List<String> languages = getLanguages();
        for (int index = 0; index < languages.size() && index < LANGUAGE_SLOTS.length; index++) {
            String language = languages.get(index);
            boolean available = languageFile(language).isFile();
            int slot = LANGUAGE_SLOTS[index];
            holder.languages.put(slot, language);
            inventory.setItem(slot, createItem(available ? Material.PAPER : Material.MAP,
                    (language.equalsIgnoreCase(plugin.getLanguage()) ? "§a" : "§7") + language.toUpperCase()
                            + (available ? "" : " §c[" + plugin.msg("gui-download") + "]")));
        }
        inventory.setItem(18, createItem(Material.BARRIER, "§c" + plugin.msg("gui-cancel")));
        inventory.setItem(26, createItem(Material.ARROW, "§f" + plugin.msg("gui-back")));
        player.openInventory(inventory);
    }

    private List<String> getLanguages() {
        LinkedHashSet<String> languages = new LinkedHashSet<>(List.of("en", "ru", "de", "jp", "zh"));
        File directory = new File(plugin.getDataFolder(), "languages");
        File[] files = directory.listFiles((dir, name) -> name.toLowerCase().endsWith(".json"));
        if (files != null) {
            Arrays.stream(files).map(file -> file.getName().substring(0, file.getName().length() - 5))
                    .map(this::normalizeLanguage).forEach(languages::add);
        }
        return new ArrayList<>(languages);
    }

    private String normalizeLanguage(String language) {
        if (language.equalsIgnoreCase("US_en")) return "en";
        if (language.equalsIgnoreCase("RU_ru")) return "ru";
        return language.toLowerCase();
    }

    private File languageFile(String language) {
        String fileName = switch (language.toLowerCase()) {
            case "en", "us_en" -> "US_en";
            case "ru", "ru_ru" -> "RU_ru";
            default -> language;
        };
        return new File(plugin.getDataFolder(), "languages/" + fileName + ".json");
    }

    private ItemStack createToggle(String key, String name) {
        return createToggle(plugin.getConfig().getBoolean(key, true), name);
    }

    private ItemStack createToggle(boolean enabled, String name) {
        Material material = enabled ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
        return createItem(material, (enabled ? "§a" : "§c") + name + ": " + (enabled ? plugin.msg("gui-on") : plugin.msg("gui-off")));
    }

    private ItemStack createItem(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore.length > 0) meta.setLore(Arrays.asList(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    public static final class MainHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    public static final class SettingsHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    public static final class LangHolder implements InventoryHolder {
        private final Map<Integer, String> languages = new java.util.HashMap<>();

        @Override
        public Inventory getInventory() {
            return null;
        }

        public String getLanguage(int slot) {
            return languages.get(slot);
        }
    }
}
