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
                                        .action(DialogAction.customClick((response, audience) -> openLanguages(plugin, (Player) audience), ClickCallback.Options.builder().build()))
                                        .build()
                        ),
                        ActionButton.builder(Component.text(plugin.msg("gui-close")).color(NamedTextColor.RED))
                                .width(150)
                                .action(DialogAction.customClick((response, audience) -> {
                                    if (audience instanceof Player p) p.closeInventory();
                                    else audience.closeDialog();
                                }, ClickCallback.Options.builder().build()))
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
        body.add(DialogBody.plainMessage(Component.text(plugin.msg("gui-merge") + (plugin.isMergeDropsEnabled() ? "ON" : "OFF")).color(plugin.isMergeDropsEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED)));

        player.showDialog(Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(Component.text(plugin.msg("gui-settings")).color(NamedTextColor.GOLD))
                        .body(body)
                        .inputs(List.of(
                                DialogInput.text("global_size", Component.text(plugin.msg("chat-prompt-global"))).width(100).initial(String.valueOf(plugin.getGlobalStackSize() == null ? 64 : plugin.getGlobalStackSize())).build(),
                                DialogInput.text("exceptions", Component.text(plugin.msg("chat-prompt-exc"))).width(200).initial("").build()
                        ))
                        .build())
                .type(DialogType.confirmation(
                        ActionButton.builder(Component.text(plugin.msg("gui-back")).color(NamedTextColor.WHITE))
                                .action(DialogAction.customClick((response, audience) -> openMain(plugin, (Player) audience), ClickCallback.Options.builder().build()))
                                .build(),
                        ActionButton.builder(Component.text("Save").color(NamedTextColor.GREEN))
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
                                .build()
                ))
        ));
    }

    public static void openLanguages(ItemStacks plugin, Player player) {
        String current = plugin.getLanguage();
        plugin.getPreviousLanguages().put(player.getUniqueId(), current);

        List<ActionButton> buttons = new ArrayList<>();
        String[] langs = {"en", "ru", "de", "jp", "zh"};
        for (String lang : langs) {
            boolean hasFile = new File(plugin.getDataFolder(), "languages/" + lang + ".json").exists();
            Component name = Component.text(lang.toUpperCase()).color(lang.equals(current) ? NamedTextColor.GREEN : NamedTextColor.GRAY);
            if (!hasFile) name = name.append(Component.text(" [Download]").color(NamedTextColor.RED));

            buttons.add(ActionButton.builder(name)
                    .width(100)
                    .action(DialogAction.customClick((response, audience) -> {
                        Player p = (Player) audience;
                        if (!new File(plugin.getDataFolder(), "languages/" + lang + ".json").exists()) plugin.downloadLanguage(p, lang);
                        else { plugin.setLanguage(lang); openLanguages(plugin, p); }
                    }, ClickCallback.Options.builder().build()))
                    .build());
        }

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