import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class ChatInput implements Listener {
    private final ItemStacks plugin;
    private final Map<UUID, Consumer<String>> inputs = new ConcurrentHashMap<>();

    public ChatInput(ItemStacks plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void request(Player player, String promptKey, Consumer<String> action) {
        inputs.put(player.getUniqueId(), action);
        player.closeInventory();
        player.sendMessage(plugin.msg(promptKey));
        player.sendMessage("§7" + plugin.msg("chat-cancel-hint"));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        Consumer<String> action = inputs.remove(playerId);
        if (action == null) return;
        event.setCancelled(true);
        String input = event.getMessage();
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (input.equalsIgnoreCase("cancel") || input.equalsIgnoreCase("отмена")) {
                player.sendMessage(plugin.msg("chat-cancel"));
            } else {
                action.accept(input);
            }
        });
    }
}
