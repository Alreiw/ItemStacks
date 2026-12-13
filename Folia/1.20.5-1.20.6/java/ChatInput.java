import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public class ChatInput implements Listener {
    private final JavaPlugin plugin;
    private final Map<UUID, Consumer<String>> inputs = new HashMap<>();

    public ChatInput(JavaPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void request(Player player, String promptKey, Consumer<String> action) {
        inputs.put(player.getUniqueId(), action);
        String msg = ((ItemStacks) plugin).msg(promptKey);
        String cancelMsg = ((ItemStacks) plugin).msg("gui-cancel");
        
        player.sendMessage(Component.text(msg)
                .append(Component.text(" [" + cancelMsg + "]").color(NamedTextColor.RED)
                        .clickEvent(ClickEvent.callback(audience -> {
                            if (audience instanceof Player p) {
                                cancel(p);
                            }
                        }))));
    }

    public void cancel(Player player) {
        inputs.remove(player.getUniqueId());
        player.sendMessage(Component.text(((ItemStacks) plugin).msg("chat-cancel")).color(NamedTextColor.RED));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!inputs.containsKey(player.getUniqueId())) return;
        
        event.setCancelled(true);
        String message = event.getMessage();
        
        if (message.equalsIgnoreCase("отмена") || message.equalsIgnoreCase("cancel")) {
            player.getScheduler().run(plugin, task -> cancel(player), null);
            return;
        }
        
        Consumer<String> action = inputs.remove(player.getUniqueId());
        if (action != null) {
            player.getScheduler().run(plugin, task -> action.accept(message), null);
        }
    }
}