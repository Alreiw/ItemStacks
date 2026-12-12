import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ItemStacks extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private static final String GITHUB_API = "https://api.github.com/repos/Alreiw/ItemStacks/releases?per_page=100";
    private static final String LANGUAGE_URL = "https://raw.githubusercontent.com/Alreiw/ItemStacks/main/languages/";
    private static final Pattern JSON_PATTERN = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
    private static final Pattern VERSION_PATTERN = Pattern.compile("(?i)(\\d+(?:\\.\\d+){1,3})([br])(?:\\b|$)");

    private final Map<Material, Integer> stackSizes = new HashMap<>();
    private final Set<Material> resetQueue = new HashSet<>();
    private final Map<String, String> messages = new HashMap<>();

    private File itemsFile;
    private FileConfiguration itemsConfig;
    private File languagesDir;
    private String language;
    private volatile String latestVersion = "";
    private volatile String latestUrl = "";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        language = getConfig().getString("language", "en");
        loadLanguages();
        loadItemsConfig();
        registerCommands();
        getServer().getPluginManager().registerEvents(this, this);
        checkUpdates();
        getLogger().info("ItemStacks v" + getDescription().getVersion() + " enabled for Minecraft " + Bukkit.getBukkitVersion());
    }

    @Override
    public void onDisable() {
        stackSizes.clear();
        resetQueue.clear();
        messages.clear();
    }

    private void registerCommands() {
        String[] names = {"itemstack", "newitem", "delitem", "reset"};
        for (String name : names) {
            PluginCommand command = getCommand(name);
            if (command == null) {
                getLogger().severe("Command is missing from plugin.yml: " + name);
                continue;
            }
            command.setExecutor(this);
            command.setTabCompleter(this);
        }
    }

    private void checkUpdates() {
        if (!getConfig().getBoolean("check-updates", true)) {
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) URI.create(GITHUB_API).toURL().openConnection();
                connection.setRequestMethod("GET");
                connection.setRequestProperty("User-Agent", "ItemStacks");
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                connection.setConnectTimeout(7000);
                connection.setReadTimeout(7000);

                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    return;
                }

                StringBuilder response = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                }

                String json = response.toString();
                String selectedVersion = "";
                String selectedUrl = "";
                int[] selectedParts = null;

                for (String release : splitJsonObjects(json)) {
                    String name = jsonString(release, "name");
                    String tag = jsonString(release, "tag_name");
                    String title = name.isBlank() ? tag : name;
                    String normalized = title.toLowerCase(Locale.ROOT);

                    if (!normalized.contains("spigot")) {
                        continue;
                    }
                    if (normalized.contains("paper") || normalized.contains("folia") || normalized.contains("bukkit") || normalized.contains("appinstaller")) {
                        continue;
                    }

                    Matcher matcher = VERSION_PATTERN.matcher(title);
                    if (!matcher.find()) {
                        matcher = VERSION_PATTERN.matcher(tag);
                        if (!matcher.find()) {
                            continue;
                        }
                    }

                    String version = matcher.group(1) + matcher.group(2).toLowerCase(Locale.ROOT);
                    int[] parts = parseVersionParts(matcher.group(1));

                    if (compareVersions(parts, new int[]{0, 2, 2, 0}) <= 0) {
                        continue;
                    }

                    if (selectedParts == null || compareVersions(parts, selectedParts) > 0) {
                        selectedParts = parts;
                        selectedVersion = version;
                        selectedUrl = jsonString(release, "html_url");
                        if (selectedUrl.isBlank()) {
                            selectedUrl = "https://github.com/Alreiw/ItemStacks/releases";
                        }
                    }
                }

                latestVersion = selectedVersion;
                latestUrl = selectedUrl;
            } catch (Exception exception) {
                if (getConfig().getBoolean("debug", false)) {
                    getLogger().warning("Update check failed: " + exception.getMessage());
                }
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private List<String> splitJsonObjects(String json) {
        List<String> objects = new ArrayList<>();
        boolean inString = false;
        boolean escaped = false;
        int depth = 0;
        int start = -1;

        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '"') {
                inString = true;
            } else if (c == '{') {
                if (depth == 0) {
                    start = i;
                }
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0 && start >= 0) {
                    objects.add(json.substring(start, i + 1));
                    start = -1;
                }
            }
        }
        return objects;
    }

    private String jsonString(String json, String key) {
        Matcher matcher = JSON_PATTERN.matcher(json);
        while (matcher.find()) {
            if (key.equals(unescapeJson(matcher.group(1)))) {
                return unescapeJson(matcher.group(2));
            }
        }
        return "";
    }

    private int[] parseVersionParts(String version) {
        String[] values = version.split("\\.");
        int[] parts = new int[4];
        for (int i = 0; i < values.length && i < parts.length; i++) {
            try {
                parts[i] = Integer.parseInt(values[i]);
            } catch (NumberFormatException exception) {
                return new int[]{0, 0, 0, 0};
            }
        }
        return parts;
    }

    private int compareVersions(int[] first, int[] second) {
        for (int i = 0; i < 4; i++) {
            int a = i < first.length ? first[i] : 0;
            int b = i < second.length ? second[i] : 0;
            if (a != b) {
                return Integer.compare(a, b);
            }
        }
        return 0;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!hasAdminPermission(sender)) {
            sender.sendMessage("§c" + msg("no-permission"));
            return true;
        }

        String root = command.getName().toLowerCase(Locale.ROOT);
        if (root.equals("reset")) {
            return reloadPlugin(sender);
        }
        if (root.equals("newitem")) {
            return addItem(sender, args);
        }
        if (root.equals("delitem")) {
            return removeItem(sender, args);
        }
        if (!root.equals("itemstack")) {
            return true;
        }
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "help" -> sendHelp(sender);
            case "reload" -> reloadPlugin(sender);
            case "check" -> sendUpdateStatus(sender);
            case "language" -> changeLanguage(sender, args);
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
        if (action.equals("additem")) {
            return addItem(sender, slice(args, 2));
        }
        if (action.equals("delitem")) {
            return removeItem(sender, slice(args, 2));
        }
        if (action.equals("status")) {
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
            if (args.length != 3) {
                sendHelp(sender);
                return true;
            }
            Material material = findMaterial(args[2]);
            if (material == null || material.isAir()) {
                sender.sendMessage(msg("item-not-found").replace("{item}", args[2]));
            } else {
                sendStatus(sender, material);
            }
            return true;
        }
        sendHelp(sender);
        return true;
    }

    private boolean addItem(CommandSender sender, String[] args) {
        if (args.length != 2) {
            sender.sendMessage("§e/newitem <item> <count>");
            return true;
        }
        Material material = findMaterial(args[0]);
        if (material == null || !material.isItem() || material.isAir()) {
            sender.sendMessage(msg("item-not-found").replace("{item}", args[0]));
            return true;
        }
        int count;
        try {
            count = Integer.parseInt(args[1]);
        } catch (NumberFormatException exception) {
            sender.sendMessage("§c" + msg("invalid-count"));
            return true;
        }
        if (count < 1 || count > 99) {
            sender.sendMessage("§c" + msg("invalid-count"));
            return true;
        }
        itemsConfig.set(material.name().toLowerCase(Locale.ROOT), count);
        if (!saveItemsConfig(sender)) {
            return true;
        }
        resetQueue.remove(material);
        stackSizes.put(material, count);
        updateOnlineInventories();
        sender.sendMessage(msg("item-added")
                .replace("{item}", material.name().toLowerCase(Locale.ROOT))
                .replace("{count}", String.valueOf(count)));
        return true;
    }

    private boolean removeItem(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage("§e/delitem <item>");
            return true;
        }
        Material material = findMaterial(args[0]);
        if (material == null || material.isAir()) {
            sender.sendMessage(msg("item-not-found").replace("{item}", args[0]));
            return true;
        }
        itemsConfig.set(material.name().toLowerCase(Locale.ROOT), null);
        if (!saveItemsConfig(sender)) {
            return true;
        }
        stackSizes.remove(material);
        resetQueue.add(material);
        updateOnlineInventories();
        sender.sendMessage(msg("item-removed").replace("{item}", material.name().toLowerCase(Locale.ROOT)));
        return true;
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
        if (size == null) {
            sender.sendMessage(msg("item-status-default").replace("{item}", material.name().toLowerCase(Locale.ROOT)));
        } else {
            sender.sendMessage(msg("item-status")
                    .replace("{item}", material.name().toLowerCase(Locale.ROOT))
                    .replace("{count}", String.valueOf(size)));
        }
    }

    private void sendUpdateStatus(CommandSender sender) {
        if (latestVersion.isEmpty()) {
            sender.sendMessage(msg("check-no-update"));
            return;
        }
        sender.sendMessage(msg("update-available")
                .replace("{version}", latestVersion)
                .replace("{url}", latestUrl));
    }

    private void changeLanguage(CommandSender sender, String[] args) {
        if (args.length != 2) {
            sender.sendMessage("§e/itemstack language <en|ru|file>");
            return;
        }
        String requested = args[1];
        if (!requested.matches("[a-zA-Z0-9_-]+")) {
            sender.sendMessage(msg("language-not-found").replace("{lang}", requested));
            return;
        }
        String fileName = languageFileName(requested);
        File file = new File(languagesDir, fileName + ".json");
        if (!file.isFile() && !downloadLanguage(fileName)) {
            sender.sendMessage(msg("language-not-found").replace("{lang}", requested));
            return;
        }
        language = requested;
        getConfig().set("language", requested);
        saveConfig();
        reloadMessages();
        sender.sendMessage(msg("language-switched").replace("{lang}", requested));
    }

    private String languageFileName(String requested) {
        String value = requested.toLowerCase(Locale.ROOT);
        if (value.equals("en") || value.equals("us_en")) {
            return "US_en";
        }
        if (value.equals("ru") || value.equals("ru_ru")) {
            return "RU_ru";
        }
        return requested;
    }

    private boolean reloadPlugin(CommandSender sender) {
        Set<Material> oldMaterials = new HashSet<>(stackSizes.keySet());
        reloadConfig();
        language = getConfig().getString("language", "en");
        loadItemsConfig();
        for (Material oldMaterial : oldMaterials) {
            if (!stackSizes.containsKey(oldMaterial)) {
                resetQueue.add(oldMaterial);
            }
        }
        reloadMessages();
        updateOnlineInventories();
        sender.sendMessage(msg("reloaded"));
        return true;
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

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!hasAdminPermission(sender)) {
            return List.of();
        }
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (name.equals("newitem")) {
            if (args.length == 1) {
                return materialSuggestions(args[0]);
            }
            if (args.length == 2) {
                return filter(List.of("1", "16", "32", "64", "99"), args[1]);
            }
            return List.of();
        }
        if (name.equals("delitem")) {
            return args.length == 1 ? configuredSuggestions(args[0]) : List.of();
        }
        if (name.equals("reset")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(List.of("help", "reload", "check", "language", "item"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("language")) {
            List<String> languages = new ArrayList<>(List.of("en", "ru"));
            File[] files = languagesDir.listFiles((dir, file) -> file.toLowerCase(Locale.ROOT).endsWith(".json"));
            if (files != null) {
                for (File file : files) {
                    String fileName = file.getName();
                    languages.add(fileName.substring(0, fileName.length() - 5));
                }
            }
            return filter(languages, args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("item")) {
            return filter(List.of("additem", "delitem", "status"), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("item")) {
            if (args[1].equalsIgnoreCase("additem")) {
                return materialSuggestions(args[2]);
            }
            if (args[1].equalsIgnoreCase("delitem") || args[1].equalsIgnoreCase("status")) {
                return configuredSuggestions(args[2]);
            }
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("item") && args[1].equalsIgnoreCase("additem")) {
            return filter(List.of("1", "16", "32", "64", "99"), args[3]);
        }
        return List.of();
    }

    private List<String> materialSuggestions(String input) {
        List<String> result = new ArrayList<>();
        String prefix = input.toLowerCase(Locale.ROOT);
        for (Material material : Material.values()) {
            String name = material.name().toLowerCase(Locale.ROOT);
            if (material.isItem() && !material.isAir() && name.startsWith(prefix)) {
                result.add(name);
            }
        }
        return result;
    }

    private List<String> configuredSuggestions(String input) {
        List<String> names = new ArrayList<>();
        for (Material material : stackSizes.keySet()) {
            names.add(material.name().toLowerCase(Locale.ROOT));
        }
        return filter(names, input);
    }

    private List<String> filter(List<String> values, String input) {
        List<String> result = new ArrayList<>();
        String prefix = input.toLowerCase(Locale.ROOT);
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                result.add(value);
            }
        }
        return result;
    }

    private String[] slice(String[] values, int start) {
        if (start >= values.length) {
            return new String[0];
        }
        String[] result = new String[values.length - start];
        System.arraycopy(values, start, result, 0, result.length);
        return result;
    }

    private Material findMaterial(String name) {
        String normalized = name.toLowerCase(Locale.ROOT)
                .replace("minecraft:", "")
                .replace("minecraft.", "")
                .toUpperCase(Locale.ROOT);
        return Material.matchMaterial(normalized);
    }

    private void loadLanguages() {
        languagesDir = new File(getDataFolder(), "languages");
        if (!languagesDir.exists() && !languagesDir.mkdirs()) {
            getLogger().warning("Could not create languages directory");
        }
        saveLanguageIfMissing("languages/US_en.json", "US_en.json");
        saveLanguageIfMissing("languages/RU_ru.json", "RU_ru.json");
        reloadMessages();
    }

    private void saveLanguageIfMissing(String resource, String fileName) {
        File target = new File(languagesDir, fileName);
        if (target.exists()) {
            return;
        }
        try (InputStream input = getResource(resource)) {
            if (input == null) {
                return;
            }
            Files.copy(input, target.toPath());
        } catch (IOException exception) {
            getLogger().warning("Could not copy language file " + fileName + ": " + exception.getMessage());
        }
    }

    private void reloadMessages() {
        messages.clear();
        File file = new File(languagesDir, languageFileName(language) + ".json");
        if (!file.isFile()) {
            file = new File(languagesDir, "US_en.json");
        }
        if (!file.isFile()) {
            return;
        }
        try {
            String json = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            Matcher matcher = JSON_PATTERN.matcher(json);
            while (matcher.find()) {
                messages.put(unescapeJson(matcher.group(1)), unescapeJson(matcher.group(2)));
            }
        } catch (IOException exception) {
            getLogger().warning("Could not load language file: " + exception.getMessage());
        }
    }

    private String unescapeJson(String value) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (current != '\\' || i + 1 >= value.length()) {
                result.append(current);
                continue;
            }
            char next = value.charAt(++i);
            switch (next) {
                case '"' -> result.append('"');
                case '\\' -> result.append('\\');
                case '/' -> result.append('/');
                case 'b' -> result.append('\b');
                case 'f' -> result.append('\f');
                case 'n' -> result.append('\n');
                case 'r' -> result.append('\r');
                case 't' -> result.append('\t');
                default -> {
                    result.append('\\');
                    result.append(next);
                }
            }
        }
        return result.toString();
    }

    private String msg(String key) {
        return messages.getOrDefault(key, key);
    }

    private boolean downloadLanguage(String lang) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) URI.create(LANGUAGE_URL + lang + ".json").toURL().openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("User-Agent", "ItemStacks");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return false;
            }
            File target = new File(languagesDir, lang + ".json");
            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(target)) {
                byte[] buffer = new byte[4096];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    output.write(buffer, 0, read);
                }
            }
            return true;
        } catch (Exception exception) {
            getLogger().warning("Language download failed: " + exception.getMessage());
            return false;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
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
                continue;
            }
            if (size >= 1 && size <= 99) {
                stackSizes.put(material, size);
                resetQueue.remove(material);
            } else {
                getLogger().warning("Invalid stack size for " + key + ": " + size);
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (getConfig().getBoolean("update-on-join", true)) {
            Bukkit.getScheduler().runTask(this, () -> updateInventory(player));
        }
        sendUpdateNotice(player);
    }

    private void sendUpdateNotice(Player player) {
        if (!player.isOp() || latestVersion.isEmpty()) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!player.isOnline()) {
                return;
            }
            player.sendMessage(msg("update-available")
                    .replace("{version}", latestVersion)
                    .replace("{url}", latestUrl));
        }, 40L);
    }

    @EventHandler
    public void onOpen(InventoryOpenEvent event) {
        if (getConfig().getBoolean("update-on-open", true) && event.getPlayer() instanceof Player player) {
            Bukkit.getScheduler().runTask(this, () -> updateInventory(player));
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (getConfig().getBoolean("update-on-close", true) && event.getPlayer() instanceof Player player) {
            Bukkit.getScheduler().runTask(this, () -> updateInventory(player));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        if (!getConfig().getBoolean("update-on-pickup", true)) {
            return;
        }
        ItemStack stack = event.getEntity().getItemStack();
        if (applyStackSize(stack)) {
            event.getEntity().setItemStack(stack);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!getConfig().getBoolean("update-on-pickup", true)) {
            return;
        }
        ItemStack stack = event.getItem().getItemStack();
        if (applyStackSize(stack)) {
            event.getItem().setItemStack(stack);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!getConfig().getBoolean("update-on-click", true)) {
            return;
        }
        if (event.getWhoClicked() instanceof Player player) {
            Bukkit.getScheduler().runTask(this, () -> updateInventory(player));
        }
    }

    private void updateOnlineInventories() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            updateInventory(player);
        }
    }

    private void updateInventory(Player player) {
        if (!player.isOnline()) {
            return;
        }
        boolean changed = false;
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (ItemStack stack : contents) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            if (applyStackSize(stack)) {
                changed = true;
            }
            int max = stack.getMaxStackSize();
            if (stack.getAmount() > max) {
                int excess = stack.getAmount() - max;
                stack.setAmount(max);
                while (excess > 0) {
                    ItemStack drop = stack.clone();
                    int amount = Math.min(excess, max);
                    drop.setAmount(amount);
                    player.getWorld().dropItemNaturally(player.getLocation(), drop);
                    excess -= amount;
                }
                changed = true;
            }
        }
        if (changed) {
            player.getInventory().setStorageContents(contents);
            player.updateInventory();
        }
    }

    private boolean applyStackSize(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        Material type = item.getType();
        Integer target = stackSizes.get(type);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        if (target == null) {
            if (resetQueue.contains(type) && meta.hasMaxStackSize()) {
                meta.setMaxStackSize(null);
                return item.setItemMeta(meta);
            }
            return false;
        }
        if (item.getMaxStackSize() == target) {
            return false;
        }
        meta.setMaxStackSize(target);
        return item.setItemMeta(meta);
    }
}
