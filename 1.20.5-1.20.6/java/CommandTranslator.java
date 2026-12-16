import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class CommandTranslator implements Listener {
    private final Map<String, String> translations = new HashMap<>();

    public CommandTranslator() {
        translations.put("шы", "is");
        translations.put("штеьыефсл", "itemstack");
        translations.put("рудз", "help");
        translations.put("помощь", "help");
        translations.put("hilfe", "help");
        translations.put("帮助", "help");
        translations.put("ヘルプ", "help");
        translations.put("кудщфв", "reload");
        translations.put("перезагрузить", "reload");
        translations.put("neu laden", "reload");
        translations.put("重载", "reload");
        translations.put("リロード", "reload");
        translations.put("срусл", "check");
        translations.put("проверить", "check");
        translations.put("prüfen", "check");
        translations.put("检查", "check");
        translations.put("チェック", "check");
        translations.put("пгш", "gui");
        translations.put("меню", "gui");
        translations.put("menü", "gui");
        translations.put("菜单", "gui");
        translations.put("メニュー", "gui");
        translations.put("дфтпгшу", "language");
        translations.put("язык", "language");
        translations.put("sprache", "language");
        translations.put("语言", "language");
        translations.put("言語", "language");
        translations.put("вщцтдщфв", "download");
        translations.put("скачать", "download");
        translations.put("herunterladen", "download");
        translations.put("下载", "download");
        translations.put("ダウンロード", "download");
        translations.put("штеь", "item");
        translations.put("предмет", "item");
        translations.put("gegenstand", "item");
        translations.put("物品", "item");
        translations.put("アイテム", "item");
        translations.put("фвв", "add");
        translations.put("добавить", "add");
        translations.put("hinzufügen", "add");
        translations.put("添加", "add");
        translations.put("追加", "add");
        translations.put("куыуе", "reset");
        translations.put("сброс", "reset");
        translations.put("zurücksetzen", "reset");
        translations.put("重置", "reset");
        translations.put("リセット", "reset");
        translations.put("ыефегы", "status");
        translations.put("статус", "status");
        translations.put("状态", "status");
        translations.put("ステータス", "status");
        translations.put("пщдифд", "global");
        translations.put("глобально", "global");
        translations.put("全局", "global");
        translations.put("グローバル", "global");
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage();
        if (message.length() <= 1 || !message.startsWith("/")) return;
        String[] parts = message.substring(1).split(" ");
        boolean translated = false;
        for (int index = 0; index < parts.length; index++) {
            String replacement = translations.get(parts[index].toLowerCase(Locale.ROOT));
            if (replacement != null) {
                parts[index] = replacement;
                translated = true;
            }
        }
        if (translated) event.setMessage("/" + String.join(" ", parts));
    }
}
