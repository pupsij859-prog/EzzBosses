package qcloudoff.ezzbosses.commands;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import qcloudoff.ezzbosses.EzzBosses;
import qcloudoff.ezzbosses.boss.ActiveBoss;
import qcloudoff.ezzbosses.boss.BossData;
import qcloudoff.ezzbosses.boss.BossManager;
import qcloudoff.ezzbosses.utils.Utils;

import java.util.*;

public class BossCommand implements CommandExecutor, TabCompleter {

    private final EzzBosses plugin;
    private final BossManager bossManager;

    private static final List<String> SUB_COMMANDS = Arrays.asList(
            "spawn", "kill", "tp", "setlocation", "reload", "list"
    );

    public BossCommand(EzzBosses plugin, BossManager bossManager) {
        this.plugin = plugin;
        this.bossManager = bossManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        FileConfiguration config = plugin.getConfig();
        String prefix = Utils.color(config.getString("message.prefix"));

        if (!sender.hasPermission("ezzbosses.admin")) {
            String msg = config.getString("message.perms");
            sendMessage(sender, msg, prefix);
            return true;
        }

        if (args.length == 0) {
            List<String> helpMessages = config.getStringList("message.help");
            for (String msg : helpMessages) {
                sendMessage(sender, msg, prefix);
            }
            return true;
        }

        String sub = args[0].toLowerCase();

        switch (sub) {
            case "spawn":
                return handleSpawn(sender, args, prefix, config);
            case "kill":
                return handleKill(sender, prefix, config);
            case "tp":
                return handleTeleport(sender, prefix, config);
            case "setlocation":
            case "setbosslocation":
                return handleSetLocation(sender, prefix, config);
            case "reload":
                return handleReload(sender, prefix, config);
            case "list":
                return handleList(sender, prefix);
            default:
                List<String> helpMessages = config.getStringList("message.help");
                for (String msg : helpMessages) {
                    sendMessage(sender, msg, prefix);
                }
                return true;
        }
    }

    private boolean handleSpawn(CommandSender sender, String[] args, String prefix, FileConfiguration config) {
        if (bossManager.getSpawnLocation() == null) {
            String msg = config.getString("message.no-location");
            sendMessage(sender, msg, prefix);
            return true;
        }

        ActiveBoss active = bossManager.getActiveBoss();
        if (active != null && active.isAlive()) {
            String msg = config.getString("message.boss-is-spawn");
            Map<String, String> ph = new HashMap<>();
            ph.put("prefix", prefix);
            ph.put("bossname", Utils.color(active.getData().getName()));
            sender.sendMessage(Utils.color(Utils.replacePlaceholders(msg, ph)));
            return true;
        }

        boolean success;
        if (args.length >= 2) {
            success = bossManager.spawnBoss(args[1]);
            if (!success) {
                sender.sendMessage(Utils.color("&fБосс &6" + args[1] + " &fне найден в конфиге"));
            }
        } else {
            success = bossManager.spawnRandomBoss();
            if (!success) {
                sender.sendMessage(Utils.color("&cНе удалось заспавнить босса!"));
            }
        }

        if (success) {
            ActiveBoss boss = bossManager.getActiveBoss();
        }

        return true;
    }

    private boolean handleKill(CommandSender sender, String prefix, FileConfiguration config) {
        ActiveBoss active = bossManager.getActiveBoss();
        if (active == null || !active.isAlive()) {
            String msg = config.getString("message.boss-is-death");
            sendMessage(sender, msg, prefix);
            return true;
        }

        String bossName = Utils.color(active.getData().getName());
        bossManager.killBoss();

        String msg = config.getString("message.boss-kill");
        Map<String, String> ph = new HashMap<>();
        ph.put("prefix", prefix);
        ph.put("bossname", bossName);
        sender.sendMessage(Utils.color(Utils.replacePlaceholders(msg, ph)));

        return true;
    }

    private boolean handleTeleport(CommandSender sender, String prefix, FileConfiguration config) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Только для игроков.");
            return true;
        }

        ActiveBoss active = bossManager.getActiveBoss();
        if (active == null || !active.isAlive()) {
            String msg = config.getString("message.boss-is-death");
            sendMessage(sender, msg, prefix);
            return true;
        }

        Player player = (Player) sender;
        Location bossLoc = active.getEntity().getLocation();
        player.teleport(bossLoc);

        String msg = config.getString("message.boss-teleport");
        Map<String, String> ph = new HashMap<>();
        ph.put("prefix", prefix);
        ph.put("bossname", Utils.color(active.getData().getName()));
        sender.sendMessage(Utils.color(Utils.replacePlaceholders(msg, ph)));

        return true;
    }

    private boolean handleSetLocation(CommandSender sender, String prefix, FileConfiguration config) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Только для игроков");
            return true;
        }

        Player player = (Player) sender;
        bossManager.setSpawnLocation(player.getLocation());

        String msg = config.getString("message.save-location");
        sendMessage(sender, msg, prefix);

        return true;
    }

    private boolean handleReload(CommandSender sender, String prefix, FileConfiguration config) {
        plugin.reloadConfig();
        bossManager.loadBosses();
        bossManager.stopAutoSpawn();
        bossManager.startAutoSpawn();

        String msg = config.getString("message.reload");
        prefix = Utils.color(plugin.getConfig().getString("message.prefix"));
        sendMessage(sender, plugin.getConfig().getString("message.reload"), prefix);

        return true;
    }

    private boolean handleList(CommandSender sender, String prefix) {
        Map<String, BossData> bosses = bossManager.getBossDataMap();
        if (bosses.isEmpty()) {
            return true;
        }
        for (Map.Entry<String, BossData> entry : bosses.entrySet()) {
            BossData data = entry.getValue();
        }

        sender.sendMessage(Utils.color(""));
        return true;
    }

    private void sendMessage(CommandSender sender, String message, String prefix) {
        Map<String, String> ph = new HashMap<>();
        ph.put("prefix", prefix);
        sender.sendMessage(Utils.color(Utils.replacePlaceholders(message, ph)));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("ezzbosses.admin")) {
            return Collections.emptyList();
        }

        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            String input = args[0].toLowerCase();
            for (String sub : SUB_COMMANDS) {
                if (sub.startsWith(input)) {
                    completions.add(sub);
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("spawn")) {
            String input = args[1].toLowerCase();
            for (String bossId : bossManager.getBossDataMap().keySet()) {
                if (bossId.toLowerCase().startsWith(input)) {
                    completions.add(bossId);
                }
            }
        }

        return completions;
    }
}
