import org.bukkit.entity.Player;

public class AdminGui {
    private final ItemStacks plugin;

    public AdminGui(ItemStacks plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        DialogGui.openMain(plugin, player);
    }
}