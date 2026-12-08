import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ItemStacks implements ModInitializer {
    public static final String MOD_ID = "itemstacks";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final Map<Identifier, Integer> STACK_SIZES = new HashMap<>();
    private static final Map<String, String> TRANSLATIONS = new HashMap<>();
    private static Path configDir;
    private static Path configFile;
    private static String currentLang = "en";

    @Override
    public void onInitialize() {
        configDir = FabricLoader.getInstance().getConfigDir().resolve("itemstacks");
        configFile = configDir.resolve("ItemStacks.yml");
        loadConfig();
        applyLanguage();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            registerCommands(dispatcher, "itemstack");
            registerCommands(dispatcher, "is");
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    applyStackSize(player.getInventory().getItem(i));
                }
                applyStackSize(player.getMainHandItem());
                applyStackSize(player.getOffhandItem());
            }
        });
    }

    private void registerCommands(CommandDispatcher<net.minecraft.commands.CommandSourceStack> dispatcher, String commandName) {
        dispatcher.register(net.minecraft.commands.Commands.literal(commandName)
                .then(net.minecraft.commands.Commands.literal("help")
                        .executes(ctx -> {
                            ctx.getSource().sendSuccess(() -> Component.literal(translate("help-header")), false);
                            ctx.getSource().sendSuccess(() -> Component.literal(translate("help-additem").replace("{cmd}", commandName).replace("{item}", "<item>").replace("{count}", "<count>")), false);
                            ctx.getSource().sendSuccess(() -> Component.literal(translate("help-delitem").replace("{cmd}", commandName).replace("{item}", "<item>")), false);
                            ctx.getSource().sendSuccess(() -> Component.literal(translate("help-status").replace("{cmd}", commandName)), false);
                            ctx.getSource().sendSuccess(() -> Component.literal(translate("help-check").replace("{cmd}", commandName)), false);
                            ctx.getSource().sendSuccess(() -> Component.literal(translate("help-language").replace("{cmd}", commandName).replace("{lang}", "<lang>")), false);
                            return 1;
                        })
                )
                .then(net.minecraft.commands.Commands.literal("reload")
                        .executes(ctx -> {
                            loadConfig();
                            applyLanguage();
                            ctx.getSource().sendSuccess(() -> Component.literal(translate("reloaded")), false);
                            return 1;
                        })
                )
                .then(net.minecraft.commands.Commands.literal("check")
                        .executes(ctx -> {
                            ctx.getSource().sendSuccess(() -> Component.literal("§eChecking fabric updates..."), false);
                            new Thread(() -> {
                                try {
                                    HttpClient client = HttpClient.newHttpClient();
                                    HttpRequest request = HttpRequest.newBuilder()
                                            .uri(URI.create("https://api.github.com/repos/csxiwar/ItemStacks/releases"))
                                            .header("User-Agent", "ItemStacks-Mod")
                                            .build();
                                    HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                                    if (response.statusCode() == 200) {
                                        String body = response.body();
                                        String current = "0.2.2";
                                        boolean found = false;
                                        int idx = 0;
                                        while ((idx = body.indexOf("\"tag_name\":\"", idx)) != -1) {
                                            int end = body.indexOf("\"", idx + 12);
                                            String tag = body.substring(idx + 12, end);
                                            if (tag.toLowerCase().contains("fabric")) {
                                                found = true;
                                                if (!tag.replace("v", "").contains(current)) {
                                                    ctx.getSource().sendSuccess(() -> Component.literal(translate("update-available").replace("{version}", tag).replace("{url}", "https://github.com/csxiwar/ItemStacks/releases")), false);
                                                } else {
                                                    ctx.getSource().sendSuccess(() -> Component.literal(translate("check-no-update")), false);
                                                }
                                                break;
                                            }
                                            idx = end;
                                        }
                                        if (!found) {
                                            ctx.getSource().sendSuccess(() -> Component.literal("§cNo fabric releases found."), false);
                                        }
                                    }
                                } catch (Exception e) {
                                    ctx.getSource().sendSuccess(() -> Component.literal("§cCheck failed."), false);
                                }
                            }).start();
                            return 1;
                        })
                )
                .then(net.minecraft.commands.Commands.literal("language")
                        .then(net.minecraft.commands.Commands.argument("lang", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("ru");
                                    builder.suggest("en");
                                    builder.suggest("de");
                                    builder.suggest("zh");
                                    builder.suggest("jp");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    String lang = StringArgumentType.getString(ctx, "lang").toLowerCase();
                                    ctx.getSource().sendSuccess(() -> Component.literal("§eDownloading " + lang + "..."), false);
                                    new Thread(() -> {
                                        try {
                                            Path langsDir = configDir.resolve("languages");
                                            Files.createDirectories(langsDir);
                                            HttpClient client = HttpClient.newHttpClient();
                                            HttpRequest request = HttpRequest.newBuilder()
                                                    .uri(URI.create("https://raw.githubusercontent.com/csxiwar/ItemStacks/main/languages/" + lang + ".json"))
                                                    .build();
                                            HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(langsDir.resolve(lang + ".json")));
                                            if (response.statusCode() == 200) {
                                                currentLang = lang;
                                                saveConfig();
                                                applyLanguage();
                                                ctx.getSource().sendSuccess(() -> Component.literal(translate("language-downloaded").replace("{lang}", lang)), false);
                                            } else {
                                                Files.deleteIfExists(langsDir.resolve(lang + ".json"));
                                                ctx.getSource().sendSuccess(() -> Component.literal(translate("language-download-failed").replace("{lang}", lang)), false);
                                            }
                                        } catch (Exception e) {
                                            ctx.getSource().sendSuccess(() -> Component.literal(translate("language-download-failed").replace("{lang}", lang)), false);
                                        }
                                    }).start();
                                    return 1;
                                })
                        )
                )
                .then(net.minecraft.commands.Commands.literal("additem")
                        .then(net.minecraft.commands.Commands.argument("item", StringArgumentType.string())
                                .suggests((ctx, builder) -> {
                                    String remaining = builder.getRemaining().toLowerCase().replace("\"", "");
                                    for (Item item : BuiltInRegistries.ITEM) {
                                        Identifier id = BuiltInRegistries.ITEM.getKey(item);
                                        String path = id.getPath();
                                        if (path.startsWith(remaining)) {
                                            builder.suggest(path);
                                        }
                                    }
                                    return builder.buildFuture();
                                })
                                .then(net.minecraft.commands.Commands.argument("count", IntegerArgumentType.integer(1, 99))
                                        .executes(ctx -> {
                                            String itemName = StringArgumentType.getString(ctx, "item").replace("\"", "");
                                            int count = IntegerArgumentType.getInteger(ctx, "count");
                                            Identifier id;
                                            if (itemName.contains(":")) {
                                                id = Identifier.tryParse(itemName);
                                            } else {
                                                id = Identifier.fromNamespaceAndPath("minecraft", itemName);
                                            }
                                            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
                                                ctx.getSource().sendFailure(Component.literal(translate("item-not-found").replace("{item}", itemName)));
                                                return 0;
                                            }
                                            STACK_SIZES.put(id, count);
                                            saveConfig();
                                            ctx.getSource().sendSuccess(() -> Component.literal(translate("item-added").replace("{item}", id.toString()).replace("{count}", String.valueOf(count))), false);
                                            return 1;
                                        })
                                )
                        )
                )
                .then(net.minecraft.commands.Commands.literal("delitem")
                        .then(net.minecraft.commands.Commands.argument("item", StringArgumentType.string())
                                .suggests((ctx, builder) -> {
                                    String remaining = builder.getRemaining().toLowerCase().replace("\"", "");
                                    for (Identifier id : STACK_SIZES.keySet()) {
                                        String path = id.getPath();
                                        if (path.startsWith(remaining)) {
                                            builder.suggest(path);
                                        }
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    String itemName = StringArgumentType.getString(ctx, "item").replace("\"", "");
                                    Identifier id;
                                    if (itemName.contains(":")) {
                                        id = Identifier.tryParse(itemName);
                                    } else {
                                        id = Identifier.fromNamespaceAndPath("minecraft", itemName);
                                    }
                                    if (id == null || !STACK_SIZES.containsKey(id)) {
                                        ctx.getSource().sendFailure(Component.literal(translate("item-not-found").replace("{item}", itemName)));
                                        return 0;
                                    }
                                    STACK_SIZES.remove(id);
                                    saveConfig();
                                    ctx.getSource().sendSuccess(() -> Component.literal(translate("item-removed").replace("{item}", id.toString())), false);
                                    return 1;
                                })
                        )
                )
                .then(net.minecraft.commands.Commands.literal("status")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayer();
                            if (player == null) return 0;
                            ItemStack hand = player.getMainHandItem();
                            if (hand.isEmpty()) {
                                ctx.getSource().sendFailure(Component.literal("§cHand empty."));
                                return 0;
                            }
                            Identifier id = BuiltInRegistries.ITEM.getKey(hand.getItem());
                            Integer size = STACK_SIZES.get(id);
                            if (size == null) {
                                ctx.getSource().sendSuccess(() -> Component.literal(translate("item-status-default").replace("{item}", id.toString())), false);
                            } else {
                                ctx.getSource().sendSuccess(() -> Component.literal(translate("item-status").replace("{item}", id.toString()).replace("{count}", String.valueOf(size))), false);
                            }
                            return 1;
                        })
                        .then(net.minecraft.commands.Commands.argument("item", StringArgumentType.string())
                                .suggests((ctx, builder) -> {
                                    String remaining = builder.getRemaining().toLowerCase().replace("\"", "");
                                    for (Item item : BuiltInRegistries.ITEM) {
                                        Identifier id = BuiltInRegistries.ITEM.getKey(item);
                                        String path = id.getPath();
                                        if (path.startsWith(remaining)) {
                                            builder.suggest(path);
                                        }
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    String itemName = StringArgumentType.getString(ctx, "item").replace("\"", "");
                                    Identifier id;
                                    if (itemName.contains(":")) {
                                        id = Identifier.tryParse(itemName);
                                    } else {
                                        id = Identifier.fromNamespaceAndPath("minecraft", itemName);
                                    }
                                    if (id == null) return 0;
                                    Integer size = STACK_SIZES.get(id);
                                    if (size == null) {
                                        ctx.getSource().sendSuccess(() -> Component.literal(translate("item-status-default").replace("{item}", id.toString())), false);
                                    } else {
                                        ctx.getSource().sendSuccess(() -> Component.literal(translate("item-status").replace("{item}", id.toString()).replace("{count}", String.valueOf(size))), false);
                                    }
                                    return 1;
                                })
                        )
                )
        );
    }

    private void loadConfig() {
        STACK_SIZES.clear();
        try {
            Files.createDirectories(configDir);
            if (!Files.exists(configFile)) {
                Files.writeString(configFile, "# Example:\n# minecraft:tnt: 99\n# minecraft:diamond: 32\n# language: en\n");
                return;
            }
            List<String> lines = Files.readAllLines(configFile);
            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                if (line.startsWith("language:")) {
                    currentLang = line.split(":")[1].trim();
                    continue;
                }
                String[] parts = line.split(":");
                if (parts.length < 2) continue;
                String idStr;
                int size;
                if (parts.length == 2) {
                    idStr = parts[0].trim();
                    size = Integer.parseInt(parts[1].trim());
                } else {
                    idStr = parts[0].trim() + ":" + parts[1].trim();
                    size = Integer.parseInt(parts[2].trim());
                }
                if (size >= 1 && size <= 99) {
                    Identifier id = Identifier.tryParse(idStr);
                    if (id != null) STACK_SIZES.put(id, size);
                }
            }
        } catch (Exception e) {
            LOGGER.error("Config load failed", e);
        }
    }

    private void saveConfig() {
        try {
            Files.createDirectories(configDir);
            StringBuilder sb = new StringBuilder("# Configured stack sizes\n");
            sb.append("language: ").append(currentLang).append("\n");
            for (Map.Entry<Identifier, Integer> entry : STACK_SIZES.entrySet()) {
                sb.append(entry.getKey()).append(": ").append(entry.getValue()).append("\n");
            }
            Files.writeString(configFile, sb.toString());
        } catch (IOException e) {
            LOGGER.error("Config save failed", e);
        }
    }

    private void applyLanguage() {
        TRANSLATIONS.clear();
        try {
            Path langFile = configDir.resolve("languages").resolve(currentLang + ".json");
            if (!Files.exists(langFile)) return;
            String json = Files.readString(langFile);
            Pattern pattern = Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"([^\"]*)\"");
            Matcher matcher = pattern.matcher(json);
            while (matcher.find()) {
                TRANSLATIONS.put(matcher.group(1), matcher.group(2));
            }
        } catch (Exception e) {
            LOGGER.error("Language load failed", e);
        }
    }

    private String translate(String key) {
        return TRANSLATIONS.getOrDefault(key, key);
    }

    private void applyStackSize(ItemStack stack) {
        if (stack.isEmpty()) return;
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        Integer target = STACK_SIZES.get(id);
        if (target != null) {
            Integer current = stack.get(DataComponents.MAX_STACK_SIZE);
            if (current == null || current != target) {
                stack.set(DataComponents.MAX_STACK_SIZE, target);
            }
        }
    }
}