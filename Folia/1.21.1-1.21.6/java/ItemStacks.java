import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;

public class ItemStacks extends JavaPlugin implements Listener {
    private final Map<Material, Integer> stackSizes = new HashMap<>();
    private File itemsFile;
    private FileConfiguration itemsConfig;
    private File languagesDir;
    private String language = "en";
    private final Map<String, String> messages = new HashMap<>();
    private boolean debug;
    private String latestVersion = "";
    private Integer globalStackSize = null;
    private final Set<Material> globalExceptions = new HashSet<>();
    private boolean mergeDropsEnabled = true;
    private ChatInput chatInput;
    private AdminGui adminGui;
    private final Map<UUID, String> previousLanguages = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        debug = getConfig().getBoolean("debug", false);
        language = getConfig().getString("language", "en");
        mergeDropsEnabled = getConfig().getBoolean("merge-drops", true);
        globalStackSize = getConfig().contains("global-stack-size") ? getConfig().getInt("global-stack-size") : null;
        for (String s : getConfig().getStringList("global-exceptions")) {
            Material m = Material.matchMaterial(s.toUpperCase());
            if (m != null) globalExceptions.add(m);
        }
        loadLanguages();
        loadItemsConfig();
        chatInput = new ChatInput(this);
        adminGui = new AdminGui(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);
        getServer().getPluginManager().registerEvents(new CommandTranslator(), this);
        checkUpdates();

        this.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            final Commands commands = event.registrar();
            LiteralCommandNode<CommandSourceStack> root = buildCommandTree();
            commands.register(root, "ItemStacks admin command", List.of("is"));
        });

        String time = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));
        String ansiLime = "\u001B[38;5;154m";
        String ansiReset = "\u001B[0m";
        getLogger().info(ansiLime + "ItemStacks enabled at " + time + ", version " + getPluginMeta().getVersion() + " " + getServer().getMinecraftVersion() + " " + getServer().getName() + ansiReset);
    }

    public ChatInput getChatInput() { return chatInput; }
    public AdminGui getAdminGui() { return adminGui; }
    public String getLanguage() { return language; }
    public Map<UUID, String> getPreviousLanguages() { return previousLanguages; }
    public void setLanguage(String lang) { this.language = lang; getConfig().set("language", lang); saveConfig(); reloadMessages(); }
    public Integer getGlobalStackSize() { return globalStackSize; }
    public void setGlobalStackSize(int size, List<Material> exceptions) {
        this.globalStackSize = size;
        this.globalExceptions.clear();
        if (exceptions != null) this.globalExceptions.addAll(exceptions);
        getConfig().set("global-stack-size", size);
        List<String> excStr = new ArrayList<>();
        for (Material m : globalExceptions) excStr.add(m.name().toLowerCase());
        getConfig().set("global-exceptions", excStr);
        saveConfig();
    }
    public Set<Material> getGlobalExceptions() { return globalExceptions; }
    public boolean isMergeDropsEnabled() { return mergeDropsEnabled; }
    public void setMergeDrops(boolean b) { this.mergeDropsEnabled = b; getConfig().set("merge-drops", b); saveConfig(); }

    public void resetAllSettings() {
        this.globalStackSize = null;
        this.globalExceptions.clear();
        this.mergeDropsEnabled = true;
        getConfig().set("global-stack-size", null);
        getConfig().set("global-exceptions", null);
        getConfig().set("merge-drops", true);
        getConfig().set("update-on-join", true);
        getConfig().set("update-on-open", true);
        getConfig().set("update-on-close", true);
        getConfig().set("update-on-pickup", true);
        getConfig().set("update-on-click", true);
        saveConfig();
        stackSizes.clear();
        itemsConfig = new YamlConfiguration();
        try { itemsConfig.save(itemsFile); } catch (IOException ignored) {}
    }

    public List<Material> parseExceptions(String input) {
        if (input == null || input.trim().isEmpty()) return new ArrayList<>();
        input = input.trim();
        if (!input.startsWith("{") || !input.endsWith("}")) return null;
        String inner = input.substring(1, input.length() - 1).trim();
        List<Material> list = new ArrayList<>();
        if (inner.isEmpty()) return list;
        for (String s : inner.split(",")) {
            Material m = Material.matchMaterial(s.trim().toUpperCase());
            if (m == null) return null;
            list.add(m);
        }
        return list;
    }

    public void downloadLanguage(Player player, String lang) {
        if (new File(languagesDir, lang + ".json").exists()) {
            if (player != null) {
                previousLanguages.put(player.getUniqueId(), language);
                setLanguage(lang);
                player.sendMessage(msg("language-applied").replace("{lang}", lang));
                adminGui.openLanguages(player, false);
            }
            return;
        }
        if (player != null) player.sendMessage(msg("language-downloading").replace("{lang}", lang));
        Bukkit.getAsyncScheduler().runNow(this, task -> {
            try {
                URL url = new URL("https://raw.githubusercontent.com/Alreiw/ItemStacks/main/languages/" + lang + ".json");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                if (conn.getResponseCode() == 200) {
                    File target = new File(languagesDir, lang + ".json");
                    try (InputStream in = conn.getInputStream()) { Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING); }
                    if (player != null) {
                        player.getScheduler().run(this, t -> {
                            previousLanguages.put(player.getUniqueId(), language);
                            String oldLang = language;
                            setLanguage(lang);
                            Component msgComp = Component.text(msg("language-downloaded").replace("{lang}", lang));
                            Component undoComp = Component.text(" [Cancel]").color(NamedTextColor.RED)
                                    .clickEvent(ClickEvent.callback(audience -> {
                                        if (audience instanceof Player p) {
                                            setLanguage(oldLang);
                                            p.sendMessage(msg("chat-cancel"));
                                            adminGui.openLanguages(p, false);
                                        }
                                    }));
                            player.sendMessage(msgComp.append(undoComp));
                            adminGui.openLanguages(player, false);
                        }, null);
                    }
                } else {
                    if (player != null) player.getScheduler().run(this, t -> player.sendMessage(msg("language-not-found").replace("{lang}", lang)), null);
                }
            } catch (Exception e) {
                if (player != null) player.getScheduler().run(this, t -> player.sendMessage(msg("language-download-failed").replace("{lang}", lang)), null);
            }
        });
    }

    private LiteralCommandNode<CommandSourceStack> buildCommandTree() {
        return Commands.literal("itemstack")
                .requires(source -> source.getSender().isOp())
                .then(Commands.literal("help").executes(ctx -> { sendHelp(ctx.getSource().getSender()); return Command.SINGLE_SUCCESS; }))
                .then(Commands.literal("reload").executes(ctx -> { reloadConfig(); loadItemsConfig(); reloadMessages(); ctx.getSource().getSender().sendMessage(msg("reloaded")); return Command.SINGLE_SUCCESS; }))
                .then(Commands.literal("check").executes(ctx -> {
                    if (latestVersion.isEmpty()) ctx.getSource().getSender().sendMessage(msg("check-no-update").replace("{current}", getPluginMeta().getVersion()));
                    else ctx.getSource().getSender().sendMessage(msg("update-available").replace("{version}", latestVersion).replace("{current}", getPluginMeta().getVersion()).replace("{url}", "https://github.com/Alreiw/ItemStacks/releases/tag/" + latestVersion));
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("gui").executes(ctx -> { if (ctx.getSource().getSender() instanceof Player p) adminGui.openMain(p); return Command.SINGLE_SUCCESS; }))
                .then(Commands.literal("language").executes(ctx -> { if (ctx.getSource().getSender() instanceof Player p) adminGui.openLanguages(p, true); return Command.SINGLE_SUCCESS; })
                        .then(Commands.argument("lang", StringArgumentType.word()).suggests((ctx, builder) -> { for (String l : List.of("en", "ru", "de", "jp", "zh")) builder.suggest(l); return builder.buildFuture(); })
                                .executes(ctx -> {
                                    String lang = StringArgumentType.getString(ctx, "lang").toLowerCase();
                                    if (new File(languagesDir, lang + ".json").exists()) {
                                        if (ctx.getSource().getSender() instanceof Player p) previousLanguages.put(p.getUniqueId(), language);
                                        setLanguage(lang);
                                        ctx.getSource().getSender().sendMessage(msg("language-switched").replace("{lang}", lang));
                                    } else {
                                        ctx.getSource().getSender().sendMessage(msg("language-not-found").replace("{lang}", lang));
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })))
                .then(Commands.literal("download").then(Commands.literal("language").executes(ctx -> { if (ctx.getSource().getSender() instanceof Player p) adminGui.openLanguages(p, true); return Command.SINGLE_SUCCESS; })
                        .then(Commands.argument("lang", StringArgumentType.word()).suggests((ctx, builder) -> { for (String l : List.of("en", "ru", "de", "jp", "zh")) builder.suggest(l); return builder.buildFuture(); })
                                .executes(ctx -> {
                                    Player p = ctx.getSource().getSender() instanceof Player player ? player : null;
                                    downloadLanguage(p, StringArgumentType.getString(ctx, "lang").toLowerCase());
                                    return Command.SINGLE_SUCCESS;
                                }))))
                .then(Commands.literal("item")
                        .then(Commands.literal("add")
                                .then(Commands.argument("item", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            String remaining = builder.getRemaining().toLowerCase();
                                            for (Material m : Material.values()) if (m.isItem() && m.name().toLowerCase().startsWith(remaining)) builder.suggest(m.name().toLowerCase());
                                            return builder.buildFuture();
                                        })
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 99))
                                                .executes(ctx -> {
                                                    String itemName = StringArgumentType.getString(ctx, "item").replace("minecraft.", "");
                                                    Material mat = Material.matchMaterial(itemName.toUpperCase());
                                                    if (mat == null) return 0;
                                                    int c = IntegerArgumentType.getInteger(ctx, "count");
                                                    itemsConfig.set(mat.name().toLowerCase(), c);
                                                    try { itemsConfig.save(itemsFile); } catch (IOException ignored) {}
                                                    stackSizes.put(mat, c);
                                                    ctx.getSource().getSender().sendMessage(msg("item-added").replace("{item}", itemName).replace("{count}", String.valueOf(c)));
                                                    return Command.SINGLE_SUCCESS;
                                                }))))
                        .then(Commands.literal("reset").executes(ctx -> {
                            if (!(ctx.getSource().getSender() instanceof Player p)) return 0;
                            chatInput.request(p, "chat-confirm-reset", input -> {
                                if (input.equalsIgnoreCase("да") || input.equalsIgnoreCase("yes") || input.equalsIgnoreCase("confirm")) {
                                    stackSizes.clear();
                                    itemsConfig = new YamlConfiguration();
                                    try { itemsConfig.save(itemsFile); } catch (IOException ignored) {}
                                    p.sendMessage("§a" + msg("item-reset-all"));
                                } else {
                                    p.sendMessage(msg("chat-cancel"));
                                }
                            });
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("status").executes(ctx -> {
                            if (!(ctx.getSource().getSender() instanceof Player player)) return 0;
                            ItemStack hand = player.getInventory().getItemInMainHand();
                            if (hand.getType() == Material.AIR) return 0;
                            Integer size = stackSizes.get(hand.getType());
                            String itemName = hand.getType().name().toLowerCase();
                            if (size == null) ctx.getSource().getSender().sendMessage(msg("item-status-default").replace("{item}", itemName));
                            else ctx.getSource().getSender().sendMessage(msg("item-status").replace("{item}", itemName).replace("{count}", String.valueOf(size)));
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("global")
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 99))
                                        .executes(ctx -> {
                                            int c = IntegerArgumentType.getInteger(ctx, "count");
                                            setGlobalStackSize(c, new ArrayList<>(globalExceptions));
                                            ctx.getSource().getSender().sendMessage("§a" + msg("gui-global") + c);
                                            return Command.SINGLE_SUCCESS;
                                        })
                                        .then(Commands.argument("exceptions", StringArgumentType.greedyString())
                                                .executes(ctx -> {
                                                    int c = IntegerArgumentType.getInteger(ctx, "count");
                                                    String excStr = StringArgumentType.getString(ctx, "exceptions");
                                                    List<Material> exc = parseExceptions(excStr);
                                                    if (exc == null) {
                                                        ctx.getSource().getSender().sendMessage(msg("error-exceptions"));
                                                        return 0;
                                                    }
                                                    setGlobalStackSize(c, exc);
                                                    ctx.getSource().getSender().sendMessage("§a" + msg("gui-global") + c);
                                                    return Command.SINGLE_SUCCESS;
                                                })))))
                .build();
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(msg("help-header")); sender.sendMessage(msg("help-reload")); sender.sendMessage(msg("help-add"));
        sender.sendMessage(msg("help-reset")); sender.sendMessage(msg("help-status")); sender.sendMessage(msg("help-global"));
        sender.sendMessage(msg("help-language")); sender.sendMessage(msg("help-check")); sender.sendMessage(msg("help-gui"));
    }

    private void checkUpdates() {
        Bukkit.getAsyncScheduler().runNow(this, task -> {
            try {
                URL url = new URL("https://api.github.com/repos/Alreiw/ItemStacks/releases");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET"); conn.setRequestProperty("User-Agent", "ItemStacks-Update-Checker");
                conn.setConnectTimeout(5000); conn.setReadTimeout(5000);
                if (conn.getResponseCode() == 200) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder sb = new StringBuilder(); String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    reader.close(); String json = sb.toString();
                    int idx = json.indexOf("\"tag_name\":\"");
                    if (idx != -1) {
                        int end = json.indexOf("\"", idx + 12);
                        if (end != -1) {
                            String tag = json.substring(idx + 12, end);
                            if (tag.toLowerCase().contains("-folia")) {
                                String cleanTag = tag.replaceAll("(?i)v", "").replaceAll("(?i)-folia", "").trim();
                                if (!cleanTag.isEmpty() && !cleanTag.equals(getPluginMeta().getVersion())) latestVersion = tag;
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
        });
    }

    public void loadLanguages() {
        languagesDir = new File(getDataFolder(), "languages");
        if (!languagesDir.exists()) languagesDir.mkdirs();
        if (!new File(languagesDir, "en.json").exists()) saveResource("languages/en.json", false);
        if (!new File(languagesDir, "ru.json").exists()) saveResource("languages/ru.json", false);
        reloadMessages();
    }

    public void reloadMessages() {
        messages.clear();
        File langFile = new File(languagesDir, language + ".json");
        if (!langFile.exists()) langFile = new File(languagesDir, "en.json");
        if (!langFile.exists()) return;
        try {
            String json = Files.readString(langFile.toPath());
            JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
            for (String key : obj.keySet()) messages.put(key, obj.get(key).getAsString());
        } catch (Exception e) { getLogger().warning("Could not load language file: " + e.getMessage()); }
    }

    public String msg(String key) { return messages.getOrDefault(key, key); }

    private void loadItemsConfig() {
        itemsFile = new File(getDataFolder(), "ItemStacks.yml");
        if (!itemsFile.exists()) {
            getDataFolder().mkdirs();
            try { itemsFile.createNewFile(); Files.writeString(itemsFile.toPath(), "minecraft.tnt: 99\n"); }
            catch (IOException e) { getLogger().severe("Could not create ItemStacks.yml"); return; }
        }
        itemsConfig = YamlConfiguration.loadConfiguration(itemsFile);
        stackSizes.clear();
        for (String key : itemsConfig.getKeys(false)) {
            String materialName = key.toUpperCase().replace('.', '_').replace("MINECRAFT_", "");
            Material material = Material.matchMaterial(materialName);
            if (material == null) continue;
            int size = itemsConfig.getInt(key, -1);
            if (size > 0 && size <= 99) stackSizes.put(material, size);
        }
    }

    @EventHandler
    public void onItemMerge(ItemMergeEvent event) {
        if (!mergeDropsEnabled) return;
        Item source = event.getEntity(); Item target = event.getTarget();
        if (source.getItemStack().isSimilar(target.getItemStack())) {
            int combined = source.getItemStack().getAmount() + target.getItemStack().getAmount();
            int max = getEffectiveMaxStack(target.getItemStack().getType());
            if (combined <= max) { target.getItemStack().setAmount(combined); source.remove(); event.setCancelled(true); }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (getConfig().getBoolean("update-on-join", true)) {
            player.getScheduler().run(this, task -> updateInventory(player), null);
        }
        if (player.isOp() && !latestVersion.isEmpty()) {
            String m = msg("update-available").replace("{version}", latestVersion).replace("{current}", getPluginMeta().getVersion()).replace("{url}", "https://github.com/Alreiw/ItemStacks/releases/tag/" + latestVersion);
            player.getScheduler().runDelayed(this, task -> player.sendMessage(m), null, 40L);
        }
    }

    @EventHandler
    public void onOpen(InventoryOpenEvent event) {
        if (getConfig().getBoolean("update-on-open", true) && event.getPlayer() instanceof Player p) {
            p.getScheduler().run(this, task -> updateInventory(p), null);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (getConfig().getBoolean("update-on-close", true) && event.getPlayer() instanceof Player p) {
            p.getScheduler().run(this, task -> updateInventory(p), null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPickup(EntityPickupItemEvent event) { 
        if (getConfig().getBoolean("update-on-pickup", true) && event.getEntity() instanceof Player) {
            applyStackSize(event.getItem().getItemStack()); 
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        if (!getConfig().getBoolean("update-on-click", true)) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        ItemStack current = event.getCurrentItem(); if (current != null) applyStackSize(current);
        ItemStack cursor = event.getCursor(); if (cursor != null) applyStackSize(cursor);
        player.getScheduler().run(this, task -> updateInventory(player), null);
    }

    private void updateInventory(Player player) { 
        for (ItemStack item : player.getInventory().getContents()) applyStackSize(item); 
        player.updateInventory(); 
    }

    private void applyStackSize(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) return;
        int target = getEffectiveMaxStack(item.getType());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (!meta.hasMaxStackSize() || meta.getMaxStackSize() != target) {
                meta.setMaxStackSize(target);
                item.setItemMeta(meta);
            }
        }
    }

    private int getEffectiveMaxStack(Material material) {
        if (globalStackSize != null && !globalExceptions.contains(material)) return globalStackSize;
        Integer perItem = stackSizes.get(material);
        if (perItem != null) return perItem;
        return material.getMaxStackSize();
    }
}