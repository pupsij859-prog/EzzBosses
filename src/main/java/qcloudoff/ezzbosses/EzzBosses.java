package qcloudoff.ezzbosses;

import org.bukkit.plugin.java.JavaPlugin;
import qcloudoff.ezzbosses.boss.BossManager;
import qcloudoff.ezzbosses.commands.BossCommand;
import qcloudoff.ezzbosses.listeners.BossListener;
// import qcloudoff.ezzbosses.utils.Utils;

public final class EzzBosses extends JavaPlugin {

    private BossManager bossManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        bossManager = new BossManager(this);
        bossManager.loadBosses();
        BossCommand bossCommand = new BossCommand(this, bossManager);
        getCommand("boss").setExecutor(bossCommand);
        getCommand("boss").setTabCompleter(bossCommand);
        getServer().getPluginManager().registerEvents(new BossListener(bossManager), this);
        bossManager.startAutoSpawn();

        //getLogger().info("");
        //getLogger().info(Utils.color("&6EzzBosses плагин запустился."));
        //getLogger().info(Utils.color("&fРазработчик: &6github.com/pupsij859-prog"));
        //getLogger().info("");
    }

    @Override
    public void onDisable() {
        if (bossManager != null) {
            bossManager.stopAutoSpawn();
            bossManager.cancelDespawnTimer();
            if (bossManager.getActiveBoss() != null) {
                bossManager.getActiveBoss().remove();
            }
        }
    }

    public BossManager getBossManager() {
        return bossManager;
    }
}