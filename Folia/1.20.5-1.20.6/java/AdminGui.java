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

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AdminGui {
    private final ItemStacks plugin;

    public AdminGui(ItemStacks plugin) {
        this.plugin = plugin;
    }

    public void openMain(Player player) {
        Inventory gui = Bukkit.createInventory(new MainHolder(), 27, Component.text(plugin.msg("gui-title")).decoration(TextDecoration.ITALIC, false));

        ItemStack settings = new ItemStack(Material.COMPARATOR);
        ItemMeta sm = settings.getItemMeta();
        sm.displayName(Component.text(plugin.msg("gui-settings")).color(NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        sm.lore(Arrays.asList(Component.text(plugin.msg("gui-lore")).color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        settings.setItemMeta(sm);
        gui.setItem(11, settings);

        ItemStack lang = new ItemStack(Material.WRITABLE_BOOK);
        ItemMeta lm = lang.getItemMeta();
        lm.displayName(Component.text(plugin.msg("gui-lang-menu")).color(NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false));
        lm.lore(Arrays.asList(Component.text(plugin.msg("gui-lore")).color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        lang.setItemMeta(lm);
        gui.setItem(15, lang);

        ItemStack close = new ItemStack(Material.BARRIER);
        ItemMeta cm = close.getItemMeta();
        cm.displayName(Component.text(plugin.msg("gui-close")).color(NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
        close.setItemMeta(cm);
        gui.setItem(26, close);

        player.openInventory(gui);
    }

    public void openSettings(Player player) {
        Inventory gui = Bukkit.createInventory(new SettingsHolder(), 27, Component.text(plugin.msg("gui-settings")).decoration(TextDecoration.ITALIC, false));

        ItemStack global = new ItemStack(Material.PAPER);
        ItemMeta gm = global.getItemMeta();
        gm.displayName(Component.text(plugin.msg("gui-global") + (plugin.getGlobalStackSize() == null ? "None" : plugin.getGlobalStackSize())).color(NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        gm.lore(Arrays.asList(Component.text(plugin.msg("gui-lore")).color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        global.setItemMeta(gm);
        gui.setItem(10, global);

        ItemStack exc = new ItemStack(Material.BARRIER);
        ItemMeta em = exc.getItemMeta();
        em.displayName(Component.text(plugin.msg("gui-exceptions")).color(NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        if (plugin.getGlobalExceptions().isEmpty()) lore.add(Component.text("None").color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        else for (Material m : plugin.getGlobalExceptions()) lore.add(Component.text("- " + m.name().toLowerCase()).color(NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text(plugin.msg("gui-lore")).color(NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false));
        em.lore(lore);
        exc.setItemMeta(em);
        gui.setItem(12, exc);

        ItemStack resetAll = new ItemStack(Material.TNT);
        ItemMeta rm = resetAll.getItemMeta();
        rm.displayName(Component.text(plugin.msg("gui-reset-all")).color(NamedTextColor.DARK_RED).decoration(TextDecoration.ITALIC, false));
        List<Component> resetLore = new ArrayList<>();
        resetLore.add(Component.text(plugin.msg("gui-reset-all-warning")).color(NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
        resetLore.add(Component.text(plugin.msg("gui-lore")).color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        rm.lore(resetLore);
        resetAll.setItemMeta(rm);
        gui.setItem(15, resetAll);

        gui.setItem(19, createToggle("update-on-join", plugin.msg("gui-toggle-join")));
        gui.setItem(20, createToggle("update-on-open", plugin.msg("gui-toggle-open")));
        gui.setItem(21, createToggle("update-on-close", plugin.msg("gui-toggle-close")));
        gui.setItem(22, createToggle("update-on-pickup", plugin.msg("gui-toggle-pickup")));
        gui.setItem(23, createToggle("update-on-click", plugin.msg("gui-toggle-click")));
        
        ItemStack merge = new ItemStack(plugin.isMergeDropsEnabled() ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE);
        ItemMeta mm = merge.getItemMeta();
        mm.displayName(Component.text(plugin.msg("gui-merge") + (plugin.isMergeDropsEnabled() ? plugin.msg("gui-on") : plugin.msg("gui-off"))).color(plugin.isMergeDropsEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
        merge.setItemMeta(mm);
        gui.setItem(24, merge);

        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta bm = back.getItemMeta();
        bm.displayName(Component.text(plugin.msg("gui-back")).color(NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
        back.setItemMeta(bm);
        gui.setItem(26, back);

        player.openInventory(gui);
    }

    private ItemStack createToggle(String configKey, String name) {
        boolean enabled = plugin.getConfig().getBoolean(configKey, true);
        ItemStack item = new ItemStack(enabled ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name + ": " + (enabled ? plugin.msg("gui-on") : plugin.msg("gui-off"))).color(enabled ? NamedTextColor.GREEN : NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
        item.setItemMeta(meta);
        return item;
    }

    public void openLanguages(Player player, boolean savePrev) {
        if (savePrev) {
            plugin.getPreviousLanguages().put(player.getUniqueId(), plugin.getLanguage());
        }

        Inventory gui = Bukkit.createInventory(new LangHolder(), 27, Component.text(plugin.msg("gui-lang-title")).decoration(TextDecoration.ITALIC, false));
        
        List<String> langs = new ArrayList<>(List.of("en", "ru", "de", "jp", "zh"));
        File dir = new File(plugin.getDataFolder(), "languages");
        if (!dir.exists()) dir.mkdirs();
        File[] files = dir.listFiles((d, name) -> name.endsWith(".json"));
        if (files != null) {
            for (File f : files) {
                String l = f.getName().replace(".json", "");
                if (!langs.contains(l)) langs.add(l);
            }
        }

        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
        int index = 0;
        for (String lang : langs) {
            if (index >= slots.length) break;
            boolean hasFile = new File(dir, lang + ".json").exists();
            ItemStack item = new ItemStack(hasFile ? Material.PAPER : Material.MAP);
            ItemMeta meta = item.getItemMeta();
            
            Component name = Component.text(lang.toUpperCase()).color(lang.equals(plugin.getLanguage()) ? NamedTextColor.GREEN : NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false);
            if (!hasFile) name = name.append(Component.text(" [Download]").color(NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
            
            meta.displayName(name);
            item.setItemMeta(meta);
            gui.setItem(slots[index], item);
            index++;
        }

        ItemStack cancel = new ItemStack(Material.BARRIER);
        ItemMeta cm = cancel.getItemMeta();
        cm.displayName(Component.text(plugin.msg("gui-cancel")).color(NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
        cancel.setItemMeta(cm);
        gui.setItem(18, cancel);

        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta bm = back.getItemMeta();
        bm.displayName(Component.text(plugin.msg("gui-back")).color(NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
        back.setItemMeta(bm);
        gui.setItem(26, back);

        player.openInventory(gui);
    }

    public static class MainHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }
    
    public static class SettingsHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public static class LangHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }
}