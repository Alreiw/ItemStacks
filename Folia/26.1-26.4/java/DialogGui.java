import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class DialogGui {
    public static void openMain(ItemStacks plugin, Player player) {
        player.showDialog(Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(Component.text(plugin.msg("gui-title")).color(NamedTextColor.GOLD)).build())
                .type(DialogType.multiAction(
                        List.of(
                                ActionButton.builder(Component.text(plugin.msg("gui-settings")).color(NamedTextColor.GOLD))
                                        .tooltip(Component.text(plugin.msg("gui-lore")).color(NamedTextColor.GRAY))
                                        .width(150)
                                        .action(DialogAction.customClick((response, audience) -> openSettings(plugin, (Player) audience), ClickCallback.Options.builder().build()))
                                        .build(),
                                ActionButton.builder(Component.text(plugin.msg("gui-lang-menu")).color(NamedTextColor.YELLOW))
                                        .tooltip(Component.text(plugin.msg("gui-lore")).color(NamedTextColor.GRAY))
                                        .width(150)
                                        .action(DialogAction.customClick((response, audience) -> openLanguages(plugin, (Player) audience, true), ClickCallback.Options.builder().build()))
                                        .build()
                        ),
                        ActionButton.builder(Component.text("Cancel").color(NamedTextColor.RED))
                                .width(150)
                                .action(DialogAction.customClick((response, audience) -> audience.closeDialog(), ClickCallback.Options.builder().build()))
                                .build(),
                        1
                ))
        ));
    }

    public static void openSettings(ItemStacks plugin, Player player) {
        List<DialogBody> body = new ArrayList<>();
        body.add(DialogBody.plainMessage(Component.text(plugin.msg("gui-global") + (plugin.getGlobalStackSize() == null ? "None" : plugin.getGlobalStackSize())).color(NamedTextColor.GOLD)));
        StringBuilder excStr = new StringBuilder();
        if (plugin.getGlobalExceptions().isEmpty()) excStr.append("None");
        else for (Material m : plugin.getGlobalExceptions()) excStr.append(m.name().toLowerCase()).append(", ");
        body.add(DialogBody.plainMessage(Component.text(plugin.msg("gui-exceptions") + " " + excStr.toString()).color(NamedTextColor.YELLOW)));
        body.add(DialogBody.plainMessage(Component.text(plugin.msg("gui-merge") + (plugin.isMergeDropsEnabled() ? plugin.msg("gui-on") : plugin.msg("gui-off"))).color(plugin.isMergeDropsEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED)));
        body.add(DialogBody.plainMessage(Component.text(plugin.msg("gui-toggle-join") + ": " + (plugin.getConfig().getBoolean("update-on-join", true) ? plugin.msg("gui-on") : plugin.msg("gui-off"))).color(NamedTextColor.GRAY)));
        body.add(DialogBody.plainMessage(Component.text(plugin.msg("gui-toggle-open") + ": " + (plugin.getConfig().getBoolean("update-on-open", true) ? plugin.msg("gui-on") : plugin.msg("gui-off"))).color(NamedTextColor.GRAY)));
        body.add(DialogBody.plainMessage(Component.text(plugin.msg("gui-toggle-close") + ": " + (plugin.getConfig().getBoolean("update-on-close", true) ? plugin.msg("gui-on") : plugin.msg("gui-off"))).color(NamedTextColor.GRAY)));
        body.add(DialogBody.plainMessage(Component.text(plugin.msg("gui-toggle-pickup") + ": " + (plugin.getConfig().getBoolean("update-on-pickup", true) ? plugin.msg("gui-on") : plugin.msg("gui-off"))).color(NamedTextColor.GRAY)));
        body.add(DialogBody.plainMessage(Component.text(plugin.msg("gui-toggle-click") + ": " + (plugin.getConfig().getBoolean("update-on-click", true) ? plugin.msg("gui-on") : plugin.msg("gui-off"))).color(NamedTextColor.GRAY)));
        body.add(DialogBody.plainMessage(Component.text(plugin.msg("gui-reset-all-warning")).color(NamedTextColor.RED)));

        player.showDialog(Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(Component.text(plugin.msg("gui-settings")).color(NamedTextColor.GOLD))
                        .body(body)
                        .inputs(List.of(
                                DialogInput.text("global_size", Component.text(plugin.msg("chat-prompt-global"))).width(100).initial(String.valueOf(plugin.getGlobalStackSize() == null ? 64 : plugin.getGlobalStackSize())).build(),
                                DialogInput.text("exceptions", Component.text(plugin.msg("chat-prompt-exc"))).width(200).initial("").build()
                        ))
                        .build())
                .type(DialogType.multiAction(
                        List.of(
                                ActionButton.builder(Component.text("Save").color(NamedTextColor.GREEN))
                                        .width(100)
                                        .action(DialogAction.customClick((response, audience) -> {
                                            Player p = (Player) audience;
                                            try {
                                                int size = Integer.parseInt(response.getText("global_size"));
                                                if (size < 1 || size > 99) throw new NumberFormatException();
                                                List<Material> exc = plugin.parseExceptions(response.getText("exceptions"));
                                                if (exc == null) p.sendMessage(plugin.msg("error-exceptions"));
                                                else { plugin.setGlobalStackSize(size, exc); p.sendMessage("§a" + plugin.msg("gui-global") + size); }
                                            } catch (Exception e) { p.sendMessage(plugin.msg("error-number")); }
                                            openSettings(plugin, p);
                                        }, ClickCallback.Options.builder().build()))
                                        .build(),
                                ActionButton.builder(Component.text(plugin.msg("gui-reset-all")).color(NamedTextColor.DARK_RED))
                                        .width(100)
                                        .action(DialogAction.customClick((response, audience) -> {
                                            Player p = (Player) audience;
                                            plugin.resetAllSettings();
                                            p.sendMessage("§a" + plugin.msg("reset-all-success"));
                                            openSettings(plugin, p);
                                        }, ClickCallback.Options.builder().build()))
                                        .build()
                        ),
                        ActionButton.builder(Component.text(plugin.msg("gui-back")).color(NamedTextColor.WHITE))
                                .width(100)
                                .action(DialogAction.customClick((response, audience) -> openMain(plugin, (Player) audience), ClickCallback.Options.builder().build()))
                                .build(),
                        3
                ))
        ));
    }

    public static void openLanguages(ItemStacks plugin, Player player, boolean savePrev) {
        if (savePrev) {
            plugin.getPreviousLanguages().put(player.getUniqueId(), plugin.getLanguage());
        }
        List<ActionButton> buttons = new ArrayList<>();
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
        for (String lang : langs) {
            boolean hasFile = new File(dir, lang + ".json").exists();
            Component name = Component.text(lang.toUpperCase()).color(lang.equals(plugin.getLanguage()) ? NamedTextColor.GREEN : NamedTextColor.GRAY);
            if (!hasFile) name = name.append(Component.text(" [Download]").color(NamedTextColor.RED));

            buttons.add(ActionButton.builder(name)
                    .width(100)
                    .action(DialogAction.customClick((response, audience) -> {
                        Player p = (Player) audience;
                        if (!new File(plugin.getDataFolder(), "languages/" + lang + ".json").exists()) plugin.downloadLanguage(p, lang);
                        else { plugin.setLanguage(lang); openLanguages(plugin, p, false); }
                    }, ClickCallback.Options.builder().build()))
                    .build());
        }

        buttons.add(ActionButton.builder(Component.text("Cancel").color(NamedTextColor.RED))
                .width(100)
                .action(DialogAction.customClick((response, audience) -> {
                    Player p = (Player) audience;
                    String prev = plugin.getPreviousLanguages().getOrDefault(p.getUniqueId(), "en");
                    plugin.setLanguage(prev);
                    p.sendMessage("§c" + plugin.msg("chat-cancel"));
                    audience.closeDialog();
                }, ClickCallback.Options.builder().build()))
                .build());

        buttons.add(ActionButton.builder(Component.text(plugin.msg("gui-back")).color(NamedTextColor.WHITE))
                .width(100)
                .action(DialogAction.customClick((response, audience) -> openMain(plugin, (Player) audience), ClickCallback.Options.builder().build()))
                .build());

        player.showDialog(Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(Component.text(plugin.msg("gui-lang-title")).color(NamedTextColor.GOLD)).build())
                .type(DialogType.multiAction(buttons, null, 2))
        ));
    }
}