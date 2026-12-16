import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ItemStacks extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private static final String RELEASES_URL = "https://api.github.com/repos/Alreiw/ItemStacks/releases/latest";
    private static final String LANGUAGE_URL = "https://raw.githubusercontent.com/Alreiw/ItemStacks/main/languages/";
    private static final Pattern MESSAGE_PATTERN = Pattern.compile("\"((?:\\\\.|[^\"])*)\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"");
    private final Map<Material, Integer> stackSizes = new HashMap<>();
    private final Map<String, String> messages = new HashMap<>();
    private final Set<Material> globalExceptions = new HashSet<>();
    private final Map<UUID, String> previousLanguages = new HashMap<>();
    private File itemsFile;
    private FileConfiguration itemsConfig;
    private File languagesDir;
    private String language = "en";
    private volatile String latestVersion = "";
    private Integer globalStackSize;
    private boolean mergeDropsEnabled = true;
    private AdminGui adminGui;
    private ChatInput chatInput;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        loadLanguages();
        loadItemsConfig();
        adminGui = new AdminGui(this);
        chatInput = new ChatInput(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);
        getServer().getPluginManager().registerEvents(new CommandTranslator(), this);
        registerCommands();
        checkUpdates();
    }

    @Override
    public void onDisable() {
        stackSizes.clear();
        messages.clear();
    }

    private void loadSettings() {
        language = getConfig().getString("language", "en");
        mergeDropsEnabled = getConfig().getBoolean("merge-drops", true);
        int configuredSize = getConfig().getInt("global-stack-size", -1);
        globalStackSize = configuredSize >= 1 && configuredSize <= 99 ? configuredSize : null;
        globalExceptions.clear();
        for (String value : getConfig().getStringList("global-exceptions")) {
            Material material = findMaterial(value);
            if (material != null && material.isItem() && !material.isAir()) globalExceptions.add(material);
        }
    }

    private void registerCommands() {
        for (String name : List.of("itemstack", "newitem", "delitem", "deleteitem", "remitem", "removeitem", "reset")) {
            PluginCommand command = getCommand(name);
            if (command != null) {
                command.setExecutor(this);
                command.setTabCompleter(this);
            }
        }
    }

    private void checkUpdates() {
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) URI.create(RELEASES_URL).toURL().openConnection();
                connection.setRequestMethod("GET");
                connection.setRequestProperty("User-Agent", "ItemStacks-Update-Checker");
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return;
                StringBuilder response = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) response.append(line);
                }
                Matcher matcher = Pattern.compile("\"tag_name\"\\s*:\\s*\"([^\"]+)\"").matcher(response);
                if (matcher.find()) {
                    String tag = matcher.group(1);
                    String cleanTag = tag.startsWith("v") ? tag.substring(1) : tag;
                    if (!cleanTag.equalsIgnoreCase(getDescription().getVersion())) latestVersion = tag;
                }
            } catch (Exception exception) {
                if (getConfig().getBoolean("debug", false)) getLogger().warning("Update check failed: " + exception.getMessage());
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!hasAdminPermission(sender)) {
            sender.sendMessage("§c" + msg("no-permission"));
            return true;
        }
        String root = command.getName().toLowerCase(Locale.ROOT);
        if (root.equals("reset")) return reloadPlugin(sender);
        if (root.equals("newitem")) return addItem(sender, args);
        if (List.of("delitem", "deleteitem", "remitem", "removeitem").contains(root)) return removeItem(sender, args);
        if (!root.equals("itemstack")) return true;
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "help" -> sendHelp(sender);
            case "reload" -> reloadPlugin(sender);
            case "check" -> sendUpdateStatus(sender);
            case "gui" -> {
                if (sender instanceof Player player) adminGui.openMain(player);
                else sender.sendMessage(msg("player-only"));
            }
            case "language" -> changeLanguage(sender, args);
            case "download" -> downloadCommand(sender, args);
            case "item" -> handleItemCommand(sender, args);
            default -> sendHelp(sender);
        }
        return true;
    }

    private boolean hasAdminPermission(CommandSender sender) {
        return sender.isOp() || sender.hasPermission("itemstacks.admin");
    }

    private boolean handleItemCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendHelp(sender);
            return true;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        if (action.equals("additem") || action.equals("add")) return addItem(sender, slice(args, 2));
        if (action.equals("delitem") || action.equals("remove") || action.equals("delete")) return removeItem(sender, slice(args, 2));
        if (action.equals("reset")) return confirmReset(sender);
        if (action.equals("global")) return setGlobalFromCommand(sender, args);
        if (!action.equals("status")) {
            sendHelp(sender);
            return true;
        }
        if (args.length == 2) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(msg("player-only"));
                return true;
            }
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand.getType().isAir()) {
                sender.sendMessage(msg("item-not-found").replace("{item}", "air"));
                return true;
            }
            sendStatus(sender, hand.getType());
            return true;
        }
        Material material = findMaterial(args[2]);
        if (material == null || material.isAir()) sender.sendMessage(msg("item-not-found").replace("{item}", args[2]));
        else sendStatus(sender, material);
        return true;
    }

    private boolean addItem(CommandSender sender, String[] args) {
        if (args.length != 2) {
            sender.sendMessage("§e" + msg("usage-newitem"));
            return true;
        }
        Material material = findMaterial(args[0]);
        if (material == null || !material.isItem() || material.isAir()) {
            sender.sendMessage(msg("item-not-found").replace("{item}", args[0]));
            return true;
        }
        Integer count = parseStackSize(args[1]);
        if (count == null) {
            sender.sendMessage("§c" + msg("error-number"));
            return true;
        }
        itemsConfig.set(material.name().toLowerCase(Locale.ROOT), count);
        if (!saveItemsConfig(sender)) return true;
        stackSizes.put(material, count);
        updateOnlineInventories();
        sender.sendMessage(msg("item-added").replace("{item}", material.name().toLowerCase(Locale.ROOT)).replace("{count}", String.valueOf(count)));
        return true;
    }

    private boolean removeItem(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage("§e" + msg("usage-delitem"));
            return true;
        }
        Material material = findMaterial(args[0]);
        if (material == null || material.isAir()) {
            sender.sendMessage(msg("item-not-found").replace("{item}", args[0]));
            return true;
        }
        itemsConfig.set(material.name().toLowerCase(Locale.ROOT), null);
        if (!saveItemsConfig(sender)) return true;
        stackSizes.remove(material);
        updateOnlineInventories();
        sender.sendMessage(msg("item-removed").replace("{item}", material.name().toLowerCase(Locale.ROOT)));
        return true;
    }

    private boolean setGlobalFromCommand(CommandSender sender, String[] args) {
        if (args.length < 3 || args.length > 4) {
            sender.sendMessage("§e" + msg("usage-global"));
            return true;
        }
        Integer size = args[2].equalsIgnoreCase("off") || args[2].equalsIgnoreCase("none") ? null : parseStackSize(args[2]);
        if (size == null && !args[2].equalsIgnoreCase("off") && !args[2].equalsIgnoreCase("none")) {
            sender.sendMessage("§c" + msg("error-number"));
            return true;
        }
        List<Material> exceptions = new ArrayList<>(globalExceptions);
        if (args.length == 4) {
            exceptions = parseExceptions(args[3]);
            if (exceptions == null) {
                sender.sendMessage(msg("error-exceptions"));
                return true;
            }
        }
        setGlobalSettings(size, exceptions);
        updateOnlineInventories();
        sender.sendMessage("§a" + msg("gui-global") + (size == null ? msg("gui-off") : size));
        return true;
    }

    private Integer parseStackSize(String value) {
        try {
            int size = Integer.parseInt(value);
            return size >= 1 && size <= 99 ? size : null;
        } catch (NumberFormatException exception) {
            return null;
        }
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
        int effective = getEffectiveMaxStack(material);
        if (effective == material.getMaxStackSize()) {
            sender.sendMessage(msg("item-status-default").replace("{item}", material.name().toLowerCase(Locale.ROOT)));
        } else {
            sender.sendMessage(msg("item-status").replace("{item}", material.name().toLowerCase(Locale.ROOT)).replace("{count}", String.valueOf(effective)));
        }
    }

    private void sendUpdateStatus(CommandSender sender) {
        String current = getDescription().getVersion();
        if (latestVersion.isEmpty()) {
            sender.sendMessage(msg("check-no-update").replace("{current}", current));
        } else {
            sender.sendMessage(msg("update-available")
                    .replace("{version}", latestVersion)
                    .replace("{current}", current)
                    .replace("{url}", "https://github.com/Alreiw/ItemStacks/releases/tag/" + latestVersion));
        }
    }

    private void changeLanguage(CommandSender sender, String[] args) {
        if (args.length == 1) {
            if (sender instanceof Player player) adminGui.openLanguages(player, true);
            else sender.sendMessage("§e" + msg("usage-language"));
            return;
        }
        if (args.length != 2) {
            sender.sendMessage("§e" + msg("usage-language"));
            return;
        }
        String requested = args[1].toLowerCase(Locale.ROOT);
        File file = new File(languagesDir, languageFileName(requested) + ".json");
        if (file.isFile()) {
            setLanguage(requested);
            sender.sendMessage(msg("language-switched").replace("{lang}", requested));
            return;
        }
        downloadLanguage(sender, requested);
    }

    private void downloadCommand(CommandSender sender, String[] args) {
        if (args.length == 2 && args[1].equalsIgnoreCase("language") && sender instanceof Player player) {
            adminGui.openLanguages(player, true);
            return;
        }
        if (args.length == 2 && args[1].equalsIgnoreCase("language")) {
            sender.sendMessage("§e" + msg("usage-download-language"));
            return;
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("language")) {
            downloadLanguage(sender, args[2].toLowerCase(Locale.ROOT));
            return;
        }
        sender.sendMessage("§e" + msg("usage-download-language"));
    }

    private String languageFileName(String requested) {
        return switch (requested.toLowerCase(Locale.ROOT)) {
            case "en", "us_en" -> "US_en";
            case "ru", "ru_ru" -> "RU_ru";
            default -> requested;
        };
    }

    public void setLanguage(String value) {
        language = value;
        getConfig().set("language", value);
        saveConfig();
        reloadMessages();
    }

    public void downloadLanguage(CommandSender sender, String requested) {
        if (!requested.matches("[a-zA-Z0-9_-]+")) {
            sender.sendMessage(msg("language-not-found").replace("{lang}", requested));
            return;
        }
        String lang = requested.toLowerCase(Locale.ROOT);
        File target = new File(languagesDir, languageFileName(lang) + ".json");
        if (target.isFile()) {
            setLanguage(lang);
            sender.sendMessage(msg("language-applied").replace("{lang}", lang));
            if (sender instanceof Player player) adminGui.openLanguages(player, false);
            return;
        }
        sender.sendMessage(msg("language-downloading").replace("{lang}", lang));
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) URI.create(LANGUAGE_URL + lang + ".json").toURL().openConnection();
                connection.setRequestMethod("GET");
                connection.setRequestProperty("User-Agent", "ItemStacks-Language-Loader");
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    Bukkit.getScheduler().runTask(this, () -> sender.sendMessage(msg("language-not-found").replace("{lang}", lang)));
                    return;
                }
                File downloaded = new File(languagesDir, lang + ".json");
                try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(downloaded)) {
                    input.transferTo(output);
                }
                Bukkit.getScheduler().runTask(this, () -> {
                    setLanguage(lang);
                    sender.sendMessage(msg("language-downloaded").replace("{lang}", lang));
                    if (sender instanceof Player player) adminGui.openLanguages(player, false);
                });
            } catch (Exception exception) {
                getLogger().warning("Language download failed: " + exception.getMessage());
                Bukkit.getScheduler().runTask(this, () -> sender.sendMessage(msg("language-download-failed").replace("{lang}", lang)));
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private boolean reloadPlugin(CommandSender sender) {
        reloadConfig();
        loadSettings();
        loadItemsConfig();
        reloadMessages();
        updateOnlineInventories();
        sender.sendMessage(msg("reloaded"));
        return true;
    }

    private boolean confirmReset(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(msg("player-only"));
            return true;
        }
        getChatInput().request(player, "chat-confirm-reset", input -> {
            if (isConfirmation(input)) {
                if (resetItemSizes()) player.sendMessage("§a" + msg("item-reset-all"));
                else player.sendMessage(msg("save-failed"));
            } else {
                player.sendMessage(msg("chat-cancel"));
            }
        });
        return true;
    }

    private boolean isConfirmation(String input) {
        return input.equalsIgnoreCase("yes") || input.equalsIgnoreCase("да") || input.equalsIgnoreCase("confirm");
    }

    public boolean resetAllSettings() {
        if (!clearItemSizes()) return false;
        globalStackSize = null;
        globalExceptions.clear();
        mergeDropsEnabled = true;
        getConfig().set("global-stack-size", null);
        getConfig().set("global-exceptions", null);
        getConfig().set("merge-drops", true);
        for (String key : List.of("update-on-join", "update-on-open", "update-on-close", "update-on-pickup", "update-on-click")) {
            getConfig().set(key, true);
        }
        saveConfig();
        updateOnlineInventories();
        return true;
    }

    public boolean resetItemSizes() {
        if (!clearItemSizes()) return false;
        updateOnlineInventories();
        return true;
    }

    private boolean clearItemSizes() {
        YamlConfiguration emptyItems = new YamlConfiguration();
        try {
            emptyItems.save(itemsFile);
        } catch (IOException exception) {
            getLogger().severe("Could not reset ItemStacks.yml: " + exception.getMessage());
            return false;
        }
        itemsConfig = emptyItems;
        stackSizes.clear();
        return true;
    }

    public void setGlobalSettings(Integer size, List<Material> exceptions) {
        globalStackSize = size;
        globalExceptions.clear();
        if (exceptions != null) globalExceptions.addAll(exceptions);
        getConfig().set("global-stack-size", size);
        List<String> names = new ArrayList<>();
        for (Material material : globalExceptions) names.add(material.name().toLowerCase(Locale.ROOT));
        getConfig().set("global-exceptions", names);
        saveConfig();
    }

    public void setMergeDrops(boolean enabled) {
        mergeDropsEnabled = enabled;
        getConfig().set("merge-drops", enabled);
        saveConfig();
    }

    public List<Material> parseExceptions(String input) {
        if (input == null) return null;
        String value = input.trim();
        if (value.startsWith("{") && value.endsWith("}")) value = value.substring(1, value.length() - 1).trim();
        if (value.isEmpty()) return new ArrayList<>();
        List<Material> result = new ArrayList<>();
        for (String part : value.split(",")) {
            Material material = findMaterial(part.trim());
            if (material == null || material.isAir() || !material.isItem()) return null;
            if (!result.contains(material)) result.add(material);
        }
        return result;
    }

    private void sendHelp(CommandSender sender) {
        for (String key : List.of("help-header", "help-reload", "help-add", "help-del", "help-reset", "help-status", "help-global", "help-language", "help-check", "help-gui")) {
            sender.sendMessage(msg(key));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!hasAdminPermission(sender)) return List.of();
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (name.equals("newitem")) return args.length == 1 ? materialSuggestions(args[0]) : args.length == 2 ? filter(List.of("1", "16", "32", "64", "99"), args[1]) : List.of();
        if (List.of("delitem", "deleteitem", "remitem", "removeitem").contains(name)) return args.length == 1 ? configuredSuggestions(args[0]) : List.of();
        if (name.equals("reset")) return List.of();
        if (args.length == 1) return filter(List.of("help", "reload", "check", "gui", "language", "download", "item"), args[0]);
        if (args[0].equalsIgnoreCase("language") && args.length == 2) return filter(List.of("en", "ru", "de", "jp", "zh"), args[1]);
        if (args[0].equalsIgnoreCase("download")) {
            if (args.length == 2) return filter(List.of("language"), args[1]);
            if (args.length == 3 && args[1].equalsIgnoreCase("language")) return filter(List.of("en", "ru", "de", "jp", "zh"), args[2]);
            if (args.length == 4 && args[1].equalsIgnoreCase("language")) return filter(List.of("en", "ru", "de", "jp", "zh"), args[3]);
        }
        if (args[0].equalsIgnoreCase("item")) {
            if (args.length == 2) return filter(List.of("add", "additem", "delitem", "remove", "status", "global", "reset"), args[1]);
            if (args.length == 3 && List.of("add", "additem").contains(args[1].toLowerCase(Locale.ROOT))) return materialSuggestions(args[2]);
            if (args.length == 3 && List.of("delitem", "remove").contains(args[1].toLowerCase(Locale.ROOT))) return configuredSuggestions(args[2]);
            if (args.length == 3 && args[1].equalsIgnoreCase("global")) return filter(List.of("1", "16", "32", "64", "99", "off"), args[2]);
            if (args.length == 4 && args[1].equalsIgnoreCase("global")) return materialSuggestions(args[3]);
            if (args.length == 3 && args[1].equalsIgnoreCase("status")) return materialSuggestions(args[2]);
            if (args.length == 4 && args[1].equalsIgnoreCase("additem")) return filter(List.of("1", "16", "32", "64", "99"), args[3]);
        }
        return List.of();
    }

    private List<String> materialSuggestions(String input) {
        List<String> result = new ArrayList<>();
        String prefix = input.toLowerCase(Locale.ROOT);
        for (Material material : Material.values()) {
            String name = material.name().toLowerCase(Locale.ROOT);
            if (material.isItem() && !material.isAir() && name.startsWith(prefix)) result.add(name);
        }
        return result;
    }

    private List<String> configuredSuggestions(String input) {
        List<String> names = new ArrayList<>();
        for (Material material : stackSizes.keySet()) names.add(material.name().toLowerCase(Locale.ROOT));
        return filter(names, input);
    }

    private List<String> filter(List<String> values, String input) {
        List<String> result = new ArrayList<>();
        String prefix = input.toLowerCase(Locale.ROOT);
        for (String value : values) if (value.toLowerCase(Locale.ROOT).startsWith(prefix)) result.add(value);
        return result;
    }

    private String[] slice(String[] values, int start) {
        if (start >= values.length) return new String[0];
        String[] result = new String[values.length - start];
        System.arraycopy(values, start, result, 0, result.length);
        return result;
    }

    private Material findMaterial(String name) {
        if (name == null || name.isBlank()) return null;
        String normalized = name.trim().replace("minecraft:", "").replace("minecraft.", "").replace('.', '_');
        return Material.matchMaterial(normalized);
    }

    private void loadLanguages() {
        languagesDir = new File(getDataFolder(), "languages");
        if (!languagesDir.exists() && !languagesDir.mkdirs()) getLogger().warning("Could not create languages directory");
        saveLanguageIfMissing("languages/US_en.json", "US_en.json");
        saveLanguageIfMissing("languages/RU_ru.json", "RU_ru.json");
        reloadMessages();
    }

    private void saveLanguageIfMissing(String resource, String fileName) {
        File target = new File(languagesDir, fileName);
        if (target.exists()) return;
        try (InputStream input = getResource(resource)) {
            if (input != null) Files.copy(input, target.toPath());
        } catch (IOException exception) {
            getLogger().warning("Could not copy language file " + fileName + ": " + exception.getMessage());
        }
    }

    private void reloadMessages() {
        messages.clear();
        try {
            File englishFile = new File(languagesDir, "US_en.json");
            if (!englishFile.isFile()) {
                getLogger().severe("English language file is missing");
                return;
            }
            loadMessages(englishFile);
            File selectedFile = new File(languagesDir, languageFileName(language) + ".json");
            if (selectedFile.isFile() && !selectedFile.equals(englishFile)) loadMessages(selectedFile);
        } catch (IOException exception) {
            getLogger().warning("Could not load language file: " + exception.getMessage());
        }
    }

    private void loadMessages(File file) throws IOException {
        Matcher matcher = MESSAGE_PATTERN.matcher(Files.readString(file.toPath(), StandardCharsets.UTF_8));
        while (matcher.find()) messages.put(unescapeJson(matcher.group(1)), unescapeJson(matcher.group(2)));
    }

    private String unescapeJson(String value) {
        return value.replace("\\\\", "\\").replace("\\\"", "\"").replace("\\n", "\n").replace("\\r", "\r").replace("\\t", "\t");
    }

    public String msg(String key) {
        return messages.getOrDefault(key, key);
    }

    private void loadItemsConfig() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().severe("Could not create plugin data folder");
            return;
        }
        itemsFile = new File(getDataFolder(), "ItemStacks.yml");
        if (!itemsFile.exists()) {
            try {
                Files.writeString(itemsFile.toPath(), "", StandardCharsets.UTF_8);
            } catch (IOException exception) {
                getLogger().severe("Could not create ItemStacks.yml: " + exception.getMessage());
                return;
            }
        }
        itemsConfig = YamlConfiguration.loadConfiguration(itemsFile);
        stackSizes.clear();
        for (String key : itemsConfig.getKeys(false)) {
            Material material = findMaterial(key);
            int size = itemsConfig.getInt(key, -1);
            if (material == null || !material.isItem() || material.isAir()) {
                getLogger().warning("Unknown item material: " + key);
            } else if (size >= 1 && size <= 99) {
                stackSizes.put(material, size);
            } else {
                getLogger().warning("Invalid stack size for " + key + ": " + size);
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (getConfig().getBoolean("update-on-join", true)) Bukkit.getScheduler().runTask(this, () -> updateInventory(player));
        if (player.isOp() && !latestVersion.isEmpty()) {
            String message = msg("update-available")
                    .replace("{version}", latestVersion)
                    .replace("{current}", getDescription().getVersion())
                    .replace("{url}", "https://github.com/Alreiw/ItemStacks/releases/tag/" + latestVersion);
            Bukkit.getScheduler().runTaskLater(this, () -> {
                if (player.isOnline()) player.sendMessage(message);
            }, 40L);
        }
    }

    @EventHandler
    public void onOpen(InventoryOpenEvent event) {
        if (getConfig().getBoolean("update-on-open", true) && event.getPlayer() instanceof Player player) {
            Bukkit.getScheduler().runTask(this, () -> {
                applyStackSizes(event.getInventory().getContents());
                updateInventory(player);
            });
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (getConfig().getBoolean("update-on-close", true) && event.getPlayer() instanceof Player player) {
            applyStackSizes(event.getInventory().getContents());
            Bukkit.getScheduler().runTask(this, () -> updateInventory(player));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        ItemStack stack = event.getEntity().getItemStack();
        if (applyStackSize(stack)) event.getEntity().setItemStack(stack);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!getConfig().getBoolean("update-on-pickup", true)) return;
        ItemStack stack = event.getItem().getItemStack();
        if (applyStackSize(stack)) event.getItem().setItemStack(stack);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemMerge(ItemMergeEvent event) {
        if (!mergeDropsEnabled) return;
        Item source = event.getEntity();
        Item target = event.getTarget();
        ItemStack sourceStack = source.getItemStack();
        ItemStack targetStack = target.getItemStack();
        if (applyStackSize(sourceStack)) source.setItemStack(sourceStack);
        if (applyStackSize(targetStack)) target.setItemStack(targetStack);
        if (!sourceStack.isSimilar(targetStack)) return;
        int combined = sourceStack.getAmount() + targetStack.getAmount();
        if (combined > getEffectiveMaxStack(targetStack.getType())) return;
        targetStack.setAmount(combined);
        target.setItemStack(targetStack);
        source.remove();
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!getConfig().getBoolean("update-on-click", true)) return;
        if (event.getCurrentItem() != null && applyStackSize(event.getCurrentItem())) event.setCurrentItem(event.getCurrentItem());
        if (event.getCursor() != null && applyStackSize(event.getCursor())) event.setCursor(event.getCursor());
        if (event.getWhoClicked() instanceof Player player) Bukkit.getScheduler().runTask(this, () -> updateInventory(player));
    }

    private void updateOnlineInventories() {
        for (Player player : Bukkit.getOnlinePlayers()) updateInventory(player);
    }

    private void updateInventory(Player player) {
        if (!player.isOnline()) return;
        ItemStack[] contents = player.getInventory().getContents();
        if (applyStackSizes(contents)) {
            player.getInventory().setContents(contents);
            player.updateInventory();
        }
    }

    private boolean applyStackSizes(ItemStack[] contents) {
        boolean changed = false;
        for (ItemStack stack : contents) if (applyStackSize(stack)) changed = true;
        return changed;
    }

    private boolean applyStackSize(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        int target = getEffectiveMaxStack(item.getType());
        if (item.getMaxStackSize() == target) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        meta.setMaxStackSize(target == item.getType().getMaxStackSize() ? null : target);
        return item.setItemMeta(meta);
    }

    private int getEffectiveMaxStack(Material material) {
        if (globalStackSize != null && !globalExceptions.contains(material)) return globalStackSize;
        Integer customSize = stackSizes.get(material);
        return customSize == null ? material.getMaxStackSize() : customSize;
    }

    public AdminGui getAdminGui() {
        return adminGui;
    }

    public ChatInput getChatInput() {
        return chatInput;
    }

    public String getLanguage() {
        return language;
    }

    public Map<UUID, String> getPreviousLanguages() {
        return previousLanguages;
    }

    public Integer getGlobalStackSize() {
        return globalStackSize;
    }

    public Set<Material> getGlobalExceptions() {
        return globalExceptions;
    }

    public boolean isMergeDropsEnabled() {
        return mergeDropsEnabled;
    }

    public int getEffectiveStackSize(Material material) {
        return getEffectiveMaxStack(material);
    }

    public Integer parseStackSizeInput(String input) {
        return parseStackSize(input);
    }

    public void updateStacks() {
        updateOnlineInventories();
    }

    public void toggleConfig(String key) {
        getConfig().set(key, !getConfig().getBoolean(key, true));
        saveConfig();
    }
}
