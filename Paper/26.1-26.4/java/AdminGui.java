import org.bukkit.entity.Player;

public class AdminGui {
    private final ItemStacks plugin;

    public AdminGui(ItemStacks plugin) {
        this.plugin = plugin;
    }

    public void openMain(Player player) {
        DialogGui.openMain(plugin, player);
    }

    public void openSettings(Player player) {
        DialogGui.openSettings(plugin, player);
    }

    public void openLanguages(Player player, boolean savePrev) {
        DialogGui.openLanguages(plugin, player, savePrev);
    }
}