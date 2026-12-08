import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ItemStacks extends JavaPlugin implements Listener, TabExecutor {

    private final Map<Material, Integer> stackSizes = new ConcurrentHashMap<>();
    private final Map<String, String> messages = new ConcurrentHashMap<>();

    private File itemsFile;
    private FileConfiguration itemsConfig;
    private File languagesDir;
    private volatile String language;
    private volatile String latestVersion = "";
    private volatile boolean debug;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        debug = getConfig().getBoolean("debug", false);
        language = getConfig().getString("language", "en");

        loadLanguages();
        loadItemsConfig();
        getServer().getPluginManager().registerEvents(this, this);
        checkUpdates();

        String time = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));
        getLogger().info("\u001B[38;5;154mItemStacks enabled at " + time + ", version "
                + getPluginMeta().getVersion() + " " + getServer().getMinecraftVersion()
                + " " + getServer().getName() + "\u001B[0m");
    }

    private void checkUpdates() {
        getServer().getAsyncScheduler().runNow(this, task -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL("https://api.github.com/repos/csxiwar/ItemStacks/releases/latest");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setRequestProperty("User-Agent", "ItemStacks-Update-Checker");
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);

                if (connection.getResponseCode() == 200) {
                    StringBuilder json = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
                        String line;
                        while ((line = reader.readLine()) != null) json.append(line);
                    }
                    String body = json.toString();
                    int index = body.indexOf("\"tag_name\":\"");
                    if (index >= 0) {
                        int start = index + 12;
                        int end = body.indexOf('"', start);
                        if (end > start) {
                            String tag = body.substring(start, end);
                            String current = getPluginMeta().getVersion();
                            String cleanTag = tag.startsWith("v") ? tag.substring(1) : tag;
                            if (!cleanTag.equals(current)) latestVersion = tag;
                        }
                    }
                }
            } catch (Exception exception) {
                if (debug) getLogger().warning("Update check failed: " + exception.getMessage());
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("itemstacks.admin")) {
            sender.sendMessage("§cYou do not have permission to use this command.");
            return true;
        }

        String used = label.toLowerCase(Locale.ROOT);
        if (used.equals("reset")) {
            reloadPlugin(sender);
            return true;
        }
        if (used.equals("delitem") || used.equals("deleteitem")
                || used.equals("remitem") || used.equals("removeitem")) {
            if (args.length != 1) {
                sender.sendMessage("§cUsage: /" + used + " <item>");
                return true;
            }
            removeItem(sender, args[0]);
            return true;
        }
        if (used.equals("newitem")) {
            if (args.length != 2) {
                sender.sendMessage("§cUsage: /newitem <item> <count>");
                return true;
            }
            addItem(sender, args[0], args[1]);
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "help" -> sendHelp(sender);
            case "reload" -> reloadPlugin(sender);
            case "check" -> {
                if (latestVersion.isEmpty()) {
                    sender.sendMessage(msg("check-no-update"));
                } else {
                    sender.sendMessage(msg("update-available")
                            .replace("{version}", latestVersion)
                            .replace("{url}", "https://github.com/csxiwar/ItemStacks/releases/tag/" + latestVersion));
                }
            }
            case "language" -> {
                if (args.length != 2) {
                    sender.sendMessage("§cUsage: /itemstack language <lang>");
                    break;
                }
                String requested = args[1];
                String fileName = findLanguageFile(requested);
                if (fileName == null) {
                    sender.sendMessage("§e" + msg("language-download-start"));
                    if (!downloadLanguage(requested)) {
                        sender.sendMessage(msg("language-not-found").replace("{lang}", requested));
                        break;
                    }
                    fileName = requested + ".json";
                }
                language = fileName.substring(0, fileName.length() - 5);
                getConfig().set("language", language);
                saveConfig();
                reloadMessages();
                sender.sendMessage(msg("language-switched").replace("{lang}", language));
            }
            case "item" -> handleItemCommand(sender, args);
            default -> sendHelp(sender);
        }
        return true;
    }

    private void handleItemCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendHelp(sender);
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "additem" -> {
                if (args.length != 4) {
                    sender.sendMessage("§cUsage: /itemstack item additem <item> <count>");
                    return;
                }
                addItem(sender, args[2], args[3]);
            }
            case "delitem" -> {
                if (args.length != 3) {
                    sender.sendMessage("§cUsage: /itemstack item delitem <item>");
                    return;
                }
                removeItem(sender, args[2]);
            }
            case "status" -> {
                if (args.length == 2) {
                    if (!(sender instanceof Player player)) {
                        sender.sendMessage(msg("player-only"));
                        return;
                    }
                    ItemStack hand = player.getInventory().getItemInMainHand();
                    if (hand.getType().isAir()) {
                        sender.sendMessage(msg("item-not-found").replace("{item}", "air"));
                        return;
                    }
                    sendStatus(sender, hand.getType());
                } else if (args.length == 3) {
                    String itemName = normalizeItemName(args[2]);
                    Material material = Material.matchMaterial(itemName.toUpperCase(Locale.ROOT));
                    if (material == null || !material.isItem()) {
                        sender.sendMessage(msg("item-not-found").replace("{item}", itemName));
                        return;
                    }
                    sendStatus(sender, material);
                } else {
                    sender.sendMessage("§cUsage: /itemstack item status [item]");
                }
            }
            default -> sendHelp(sender);
        }
    }

    private void reloadPlugin(CommandSender sender) {
        reloadConfig();
        debug = getConfig().getBoolean("debug", false);
        loadItemsConfig();
        reloadMessages();
        sender.sendMessage(msg("reloaded"));
    }

    private void addItem(CommandSender sender, String rawItem, String rawCount) {
        String itemName = normalizeItemName(rawItem);
        Material material = Material.matchMaterial(itemName.toUpperCase(Locale.ROOT));
        if (material == null || !material.isItem()) {
            sender.sendMessage(msg("item-not-found").replace("{item}", itemName));
            return;
        }
        int count;
        try {
            count = Integer.parseInt(rawCount);
        } catch (NumberFormatException exception) {
            sender.sendMessage("§cCount must be a number from 1 to 99.");
            return;
        }
        if (count < 1 || count > 99) {
            sender.sendMessage("§cCount must be from 1 to 99.");
            return;
        }
        itemsConfig.set(material.name().toLowerCase(Locale.ROOT), count);
        if (!saveItemsConfig(sender)) return;
        stackSizes.put(material, count);
        sender.sendMessage(msg("item-added").replace("{item}", itemName)
                .replace("{count}", String.valueOf(count)));
    }

    private void removeItem(CommandSender sender, String rawItem) {
        String itemName = normalizeItemName(rawItem);
        Material material = Material.matchMaterial(itemName.toUpperCase(Locale.ROOT));
        if (material == null || !material.isItem()) {
            sender.sendMessage(msg("item-not-found").replace("{item}", itemName));
            return;
        }
        itemsConfig.set(material.name().toLowerCase(Locale.ROOT), null);
        if (!saveItemsConfig(sender)) return;
        stackSizes.remove(material);
        sender.sendMessage(msg("item-removed").replace("{item}", itemName));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("itemstacks.admin")) return List.of();
        String used = alias.toLowerCase(Locale.ROOT);
        if (used.equals("delitem") || used.equals("deleteitem") || used.equals("remitem") || used.equals("removeitem")) {
            return args.length == 1 ? completeMaterials(args[0], true) : List.of();
        }
        if (used.equals("newitem")) {
            if (args.length == 1) return completeMaterials(args[0], false);
            if (args.length == 2) return completePrefix(List.of("1", "16", "32", "64", "99"), args[1]);
            return List.of();
        }
        if (args.length == 1) return completePrefix(List.of("help", "reload", "check", "language", "item"), args[0]);
        if (args[0].equalsIgnoreCase("language") && args.length == 2) {
            File[] files = languagesDir.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".json"));
            List<String> names = new ArrayList<>();
            if (files != null) for (File file : files) names.add(file.getName().substring(0, file.getName().length() - 5));
            return completePrefix(names, args[1]);
        }
        if (args[0].equalsIgnoreCase("item")) {
            if (args.length == 2) return completePrefix(List.of("additem", "delitem", "status"), args[1]);
            if (args.length == 3 && (args[1].equalsIgnoreCase("delitem") || args[1].equalsIgnoreCase("status"))) {
                return completeMaterials(args[2], true);
            }
            if (args.length == 3 && args[1].equalsIgnoreCase("additem")) return completeMaterials(args[2], false);
            if (args.length == 4 && args[1].equalsIgnoreCase("additem")) return completePrefix(List.of("1", "16", "32", "64", "99"), args[3]);
        }
        return List.of();
    }

    private List<String> completeMaterials(String input, boolean configuredOnly) {
        Iterable<Material> source = configuredOnly ? new ArrayList<>(stackSizes.keySet()) : List.of(Material.values());
        List<String> names = new ArrayList<>();
        String prefix = input.toLowerCase(Locale.ROOT).replace("minecraft:", "");
        for (Material material : source) {
            if ((!configuredOnly && !material.isItem()) || material.isAir()) continue;
            String name = material.name().toLowerCase(Locale.ROOT);
            if (name.startsWith(prefix)) names.add(name);
        }
        return names;
    }

    private List<String> completePrefix(List<String> values, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return values.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }

    private String normalizeItemName(String name) {
        return name.toLowerCase(Locale.ROOT).replace("minecraft:", "").replace("minecraft.", "");
    }

    private boolean saveItemsConfig(CommandSender sender) {
        try {
            itemsConfig.save(itemsFile);
            return true;
        } catch (IOException exception) {
            getLogger().severe("Could not save ItemStacks.yml: " + exception.getMessage());
            sender.sendMessage(msg("save-failed"));
            return false;
        }
    }

    private void sendStatus(CommandSender sender, Material material) {
        Integer size = stackSizes.get(material);
        String itemName = material.name().toLowerCase(Locale.ROOT);
        if (size == null) sender.sendMessage(msg("item-status-default").replace("{item}", itemName));
        else sender.sendMessage(msg("item-status").replace("{item}", itemName).replace("{count}", String.valueOf(size)));
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(msg("help-header"));
        sender.sendMessage(msg("help-reload"));
        sender.sendMessage(msg("help-additem"));
        sender.sendMessage(msg("help-delitem"));
        sender.sendMessage(msg("help-status"));
        sender.sendMessage(msg("help-language"));
        sender.sendMessage(msg("help-check"));
    }

    private boolean downloadLanguage(String lang) {
        HttpURLConnection connection = null;
        try {
            String safeName = lang.replaceAll("[^A-Za-z0-9_-]", "");
            if (safeName.isEmpty()) return false;
            URL url = new URL("https://raw.githubusercontent.com/csxiwar/ItemStacks/main/languages/" + safeName + ".json");
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            if (connection.getResponseCode() != 200) return false;
            File target = new File(languagesDir, safeName + ".json");
            try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(target)) {
                byte[] buffer = new byte[4096];
                int read;
                while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            }
            getLogger().info("Successfully downloaded language: " + safeName);
            return true;
        } catch (Exception exception) {
            getLogger().warning("Could not download language " + lang + ": " + exception.getMessage());
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String findLanguageFile(String requested) {
        File[] files = languagesDir.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".json"));
        if (files == null) return null;
        for (File file : files) {
            String base = file.getName().substring(0, file.getName().length() - 5);
            if (base.equalsIgnoreCase(requested)) return file.getName();
        }
        return null;
    }

    private void loadLanguages() {
        languagesDir = new File(getDataFolder(), "languages");
        if (!languagesDir.exists() && !languagesDir.mkdirs()) {
            getLogger().warning("Could not create languages directory.");
        }
        saveResourceIfNotExists("languages/RU_ru.json");
        saveResourceIfNotExists("languages/US_en.json");
        reloadMessages();
    }

    private void saveResourceIfNotExists(String path) {
        File file = new File(getDataFolder(), path);
        if (!file.exists()) saveResource(path, false);
    }

    private void reloadMessages() {
        messages.clear();
        File file = new File(languagesDir, language + ".json");
        if (!file.exists()) file = new File(languagesDir, "US_en.json");
        if (!file.exists()) return;
        try {
            String json = Files.readString(file.toPath()).trim();
            java.util.regex.Matcher matcher = java.util.regex.Pattern
                    .compile("\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"")
                    .matcher(json);
            while (matcher.find()) {
                messages.put(unescapeJson(matcher.group(1)), unescapeJson(matcher.group(2)));
            }
        } catch (IOException exception) {
            getLogger().warning("Could not load language file: " + exception.getMessage());
        }
    }

    private String unescapeJson(String value) {
        return value.replace("\\\\", "\\").replace("\\\"", "\"")
                .replace("\\n", "\n").replace("\\r", "\r").replace("\\t", "\t");
    }

    private String msg(String key) {
        return messages.getOrDefault(key, key);
    }

    private void loadItemsConfig() {
        itemsFile = new File(getDataFolder(), "ItemStacks.yml");
        if (!itemsFile.exists()) {
            getDataFolder().mkdirs();
            try {
                Files.writeString(itemsFile.toPath(), "#         Add items\n\n# minecraft.tnt = 99\n");
            } catch (IOException exception) {
                getLogger().severe("Could not create ItemStacks.yml: " + exception.getMessage());
                return;
            }
        }

        itemsConfig = YamlConfiguration.loadConfiguration(itemsFile);
        stackSizes.clear();
        for (String key : itemsConfig.getKeys(false)) {
            String materialName = key.toUpperCase(Locale.ROOT).replace('.', '_').replace("MINECRAFT_", "");
            Material material = Material.matchMaterial(materialName);
            if (material == null || !material.isItem()) {
                getLogger().warning("Unknown item material: " + key);
                continue;
            }
            int size = itemsConfig.getInt(key, -1);
            if (size > 0 && size <= 99) stackSizes.put(material, size);
            else getLogger().warning("Invalid stack size for " + key + ": " + size + " (expected 1-99)");
        }
        if (debug) getLogger().info("Loaded " + stackSizes.size() + " item stack overrides.");
    }

    private void runOnPlayer(Player player, Runnable action) {
        player.getScheduler().run(this, task -> action.run(), null);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (getConfig().getBoolean("update-on-join", true)) runOnPlayer(player, () -> updateInventory(player));
        if (player.isOp() && !latestVersion.isEmpty()) {
            String message = msg("update-available").replace("{version}", latestVersion)
                    .replace("{url}", "https://github.com/csxiwar/ItemStacks/releases/tag/" + latestVersion);
            player.getScheduler().runDelayed(this, task -> player.sendMessage(message), null, 40L);
        }
    }

    @EventHandler
    public void onOpen(InventoryOpenEvent event) {
        if (!getConfig().getBoolean("update-on-open", true)) return;
        if (event.getPlayer() instanceof Player player) runOnPlayer(player, () -> updateInventory(player));
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!getConfig().getBoolean("update-on-close", true)) return;
        if (event.getPlayer() instanceof Player player) runOnPlayer(player, () -> updateInventory(player));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!getConfig().getBoolean("update-on-pickup", true)) return;
        if (event.getEntity() instanceof Player) applyStackSize(event.getItem().getItemStack());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!getConfig().getBoolean("update-on-click", true)) return;
        if (event.getWhoClicked() instanceof Player player) {
            applyStackSize(event.getCurrentItem());
            applyStackSize(event.getCursor());
            runOnPlayer(player, () -> updateInventory(player));
        }
    }

    private void updateInventory(Player player) {
        for (ItemStack item : player.getInventory().getContents()) applyStackSize(item);
        player.updateInventory();
    }

    private void applyStackSize(ItemStack item) {
        if (item == null || item.getType().isAir()) return;
        Integer targetSize = stackSizes.get(item.getType());
        if (targetSize == null) return;
        org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        if (meta.getMaxStackSize() != targetSize) {
            meta.setMaxStackSize(targetSize);
            item.setItemMeta(meta);
        }
    }
}