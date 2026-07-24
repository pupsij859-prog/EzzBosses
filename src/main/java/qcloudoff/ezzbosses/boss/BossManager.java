package qcloudoff.ezzbosses.boss;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import qcloudoff.ezzbosses.EzzBosses;
import qcloudoff.ezzbosses.utils.Utils;

import java.util.*;
import java.util.logging.Level;

public class BossManager {

    public static final String BOSS_METADATA_KEY = "ezzboss";

    private final EzzBosses plugin;
    private final Map<String, BossData> bossDataMap = new LinkedHashMap<>();
    private final Random random = new Random();

    private ActiveBoss activeBoss;
    private BukkitTask autoSpawnTask;
    private BukkitTask despawnTask;

    private boolean bossBarEnabled;
    private String bossBarTemplate;
    private BarColor bossBarColor;
    private BarStyle bossBarStyle;

    public BossManager(EzzBosses plugin) {
        this.plugin = plugin;
    }

    public void loadBosses() {
        bossDataMap.clear();
        FileConfiguration config = plugin.getConfig();

        bossBarEnabled = config.getBoolean("settings.bossbar.enable");
        bossBarTemplate = config.getString("settings.bossbar.string");

        try {
            bossBarColor = BarColor.valueOf(config.getString("settings.bossbar.color").toUpperCase());
        } catch (IllegalArgumentException e) {
            bossBarColor = BarColor.GREEN;
        }

        try {
            bossBarStyle = BarStyle.valueOf(config.getString("settings.bossbar.style").toUpperCase());
        } catch (IllegalArgumentException e) {
            bossBarStyle = BarStyle.SOLID;
        }

        ConfigurationSection bossesSection = config.getConfigurationSection("bosses");
        if (bossesSection == null) {
            return;
        }

        for (String key : bossesSection.getKeys(false)) {
            ConfigurationSection bossSection = bossesSection.getConfigurationSection(key);
            if (bossSection != null) {
                try {
                    BossData data = new BossData(key, bossSection);
                    bossDataMap.put(key, data);
                } catch (Exception e) {
                }
            }
        }
    }

    public void startAutoSpawn() {
        stopAutoSpawn();

        int intervalSeconds = plugin.getConfig().getInt("settings.spawn", 3600);
        long intervalTicks = intervalSeconds * 20L;

        autoSpawnTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (activeBoss == null || !activeBoss.isAlive()) {
                    spawnRandomBoss();
                }
            }
        }.runTaskTimer(plugin, intervalTicks, intervalTicks);
    }

    public void stopAutoSpawn() {
        if (autoSpawnTask != null) {
            autoSpawnTask.cancel();
            autoSpawnTask = null;
        }
    }

    public boolean spawnRandomBoss() {
        if (bossDataMap.isEmpty()) {
            plugin.getLogger().warning("Не нашел в кфг боссов");
            return false;
        }

        List<String> keys = new ArrayList<>(bossDataMap.keySet());
        String randomKey = keys.get(random.nextInt(keys.size()));
        return spawnBoss(randomKey);
    }

    public boolean spawnBoss(String id) {
        BossData data = bossDataMap.get(id);
        if (data == null) {
            return false;
        }

        if (activeBoss != null && activeBoss.isAlive()) {
            return false;
        }

        if (activeBoss != null) {
            activeBoss.remove();
            activeBoss = null;
        }

        Location spawnLoc = getSpawnLocation();
        if (spawnLoc == null) {
            return false;
        }

        if (spawnLoc.getWorld() == null) {
            return false;
        }

        LivingEntity entity = (LivingEntity) spawnLoc.getWorld().spawnEntity(spawnLoc, data.getEntityType());

        entity.setCustomName(Utils.color(data.getName()));
        entity.setCustomNameVisible(true);

        entity.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(data.getHealth());
        entity.setHealth(data.getHealth());

        if (entity.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE) != null) {
            entity.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE).setBaseValue(data.getDamage());
        }

        for (PotionEffect effect : data.getPotionEffects()) {
            entity.addPotionEffect(effect);
        }

        entity.setMetadata(BOSS_METADATA_KEY, new FixedMetadataValue(plugin, id));

        entity.setRemoveWhenFarAway(false);

        if (bossBarEnabled) {
            activeBoss = new ActiveBoss(data, entity, bossBarTemplate, bossBarColor, bossBarStyle);
        } else {
            activeBoss = new ActiveBoss(data, entity, "", bossBarColor, bossBarStyle);
            activeBoss.getBossBar().setVisible(false);
        }

        broadcastSpawnMessage(data, entity);
        startDespawnTimer();
        return true;
    }

    public boolean killBoss() {
        if (activeBoss == null || !activeBoss.isAlive()) {
            return false;
        }
        cancelDespawnTimer();
        activeBoss.remove();
        activeBoss = null;
        return true;
    }

    public void handleBossDeath(Player killer) {
        if (activeBoss == null) return;

        cancelDespawnTimer();

        BossData data = activeBoss.getData();

        Map<UUID, Double> damageDealt = activeBoss.getDamageDealt();
        Map<UUID, String> playerNames = activeBoss.getPlayerNames();

        if (killer != null && !damageDealt.containsKey(killer.getUniqueId())) {
            damageDealt.put(killer.getUniqueId(), 0.0);
            playerNames.put(killer.getUniqueId(), killer.getName());
        }

        List<Map.Entry<UUID, Double>> sortedDamage = new ArrayList<>(damageDealt.entrySet());
        sortedDamage.sort((entry1, entry2) -> Double.compare(entry2.getValue(), entry1.getValue()));

        if (sortedDamage.size() > 0) {
            String name1 = playerNames.get(sortedDamage.get(0).getKey());
            for (String cmd : data.getRewardCommands1()) {
                String processed = cmd.replace("%player%", name1);
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), processed);
            }
        }
        if (sortedDamage.size() > 1) {
            String name2 = playerNames.get(sortedDamage.get(1).getKey());
            for (String cmd : data.getRewardCommands2()) {
                String processed = cmd.replace("%player%", name2);
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), processed);
            }
        }
        if (sortedDamage.size() > 2) {
            String name3 = playerNames.get(sortedDamage.get(2).getKey());
            for (String cmd : data.getRewardCommands3()) {
                String processed = cmd.replace("%player%", name3);
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), processed);
            }
        }

        broadcastDeathMessage(data, sortedDamage, playerNames, killer);

        activeBoss.remove();
        activeBoss = null;
    }


    public void updateBossBar(double currentHealth) {
        if (activeBoss != null && bossBarEnabled) {
            activeBoss.updateBossBar(bossBarTemplate, currentHealth);
        }
    }

    public void addPlayerToBossBar(Player player) {
        if (activeBoss != null && activeBoss.isAlive() && bossBarEnabled) {
            activeBoss.addPlayer(player);
        }
    }

    public Location getSpawnLocation() {
        FileConfiguration config = plugin.getConfig();
        String worldName = config.getString("settings.location.world");
        if (worldName == null) return null;

        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;

        double x = config.getDouble("settings.location.x");
        double y = config.getDouble("settings.location.y");
        double z = config.getDouble("settings.location.z");

        return new Location(world, x, y, z);
    }


    public void setSpawnLocation(Location location) {
        FileConfiguration config = plugin.getConfig();
        config.set("settings.location.world", location.getWorld().getName());
        config.set("settings.location.x", location.getBlockX());
        config.set("settings.location.y", location.getBlockY());
        config.set("settings.location.z", location.getBlockZ());
        plugin.saveConfig();
    }

    public ActiveBoss getActiveBoss() {
        return activeBoss;
    }

    public Map<String, BossData> getBossDataMap() {
        return Collections.unmodifiableMap(bossDataMap);
    }

    public boolean isBoss(org.bukkit.entity.Entity entity) {
        return entity.hasMetadata(BOSS_METADATA_KEY);
    }


    private void broadcastSpawnMessage(BossData data, LivingEntity entity) {
        FileConfiguration config = plugin.getConfig();
        String prefix = Utils.color(config.getString("message.prefix"));

        List<String> messages = config.getStringList("message.boss-spawn");
        if (messages.isEmpty()) return;

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("prefix", prefix);
        placeholders.put("bossname", Utils.color(data.getName()));
        placeholders.put("health", String.valueOf((int) data.getHealth()));

        for (Player player : Bukkit.getOnlinePlayers()) {
            for (String msg : messages) {
                player.sendMessage(Utils.color(Utils.replacePlaceholders(msg, placeholders)));
            }
        }
    }

    private void broadcastDeathMessage(BossData data, List<Map.Entry<UUID, Double>> sortedDamage, Map<UUID, String> playerNames, Player killer) {
        FileConfiguration config = plugin.getConfig();
        String prefix = Utils.color(config.getString("message.prefix"));

        List<String> messages = config.getStringList("message.boss-death");
        if (messages.isEmpty()) return;

        String topNone = config.getString("settings.placeholder-settings.top.none");
        String topText = config.getString("settings.placeholder-settings.top.text");
        String dmgNone = config.getString("settings.placeholder-settings.dmg.none");
        String dmgText = config.getString("settings.placeholder-settings.dmg.text");

        UUID top1UUID = sortedDamage.size() > 0 ? sortedDamage.get(0).getKey() : null;
        String top1Name = top1UUID != null ? playerNames.get(top1UUID) : "Никто";
        double top1Dmg = sortedDamage.size() > 0 ? sortedDamage.get(0).getValue() : 0.0;

        UUID top2UUID = sortedDamage.size() > 1 ? sortedDamage.get(1).getKey() : null;
        String top2Name = top2UUID != null ? playerNames.get(top2UUID) : "Никто";
        double top2Dmg = sortedDamage.size() > 1 ? sortedDamage.get(1).getValue() : 0.0;

        UUID top3UUID = sortedDamage.size() > 2 ? sortedDamage.get(2).getKey() : null;
        String top3Name = top3UUID != null ? playerNames.get(top3UUID) : "Никто";
        double top3Dmg = sortedDamage.size() > 2 ? sortedDamage.get(2).getValue() : 0.0;

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("prefix", prefix);
        placeholders.put("bossname", Utils.color(data.getName()));

        String fallbackPlayer = "???";
        if (top1UUID != null) {
            fallbackPlayer = top1Name;
        } else if (killer != null) {
            fallbackPlayer = killer.getName();
        }
        placeholders.put("player", fallbackPlayer);

        placeholders.put("top1", formatTopPlaceholder(top1UUID, top1Name, topText, topNone));
        placeholders.put("top2", formatTopPlaceholder(top2UUID, top2Name, topText, topNone));
        placeholders.put("top3", formatTopPlaceholder(top3UUID, top3Name, topText, topNone));

        placeholders.put("dmg1", formatDmgPlaceholder(top1UUID, top1Dmg, dmgText, dmgNone));
        placeholders.put("dmg2", formatDmgPlaceholder(top2UUID, top2Dmg, dmgText, dmgNone));
        placeholders.put("dmg3", formatDmgPlaceholder(top3UUID, top3Dmg, dmgText, dmgNone));

        for (Player player : Bukkit.getOnlinePlayers()) {
            for (String msg : messages) {
                player.sendMessage(Utils.color(Utils.replacePlaceholders(msg, placeholders)));
            }
        }
    }

    private String formatTopPlaceholder(UUID uuid, String name, String textTemplate, String noneTemplate) {
        if (uuid == null) {
            return Utils.color(noneTemplate);
        }
        String formatted = textTemplate.replace("%player_name%", name);
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            Player onlinePlayer = Bukkit.getPlayer(uuid);
            if (onlinePlayer != null) {
                formatted = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(onlinePlayer, formatted);
            } else {
                formatted = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(Bukkit.getOfflinePlayer(uuid), formatted);
            }
        }
        return Utils.color(formatted);
    }

    private String formatDmgPlaceholder(UUID uuid, double damage, String textTemplate, String noneTemplate) {
        if (uuid == null || damage <= 0) {
            return Utils.color(noneTemplate);
        }
        String formatted = textTemplate.replace("%dmg%", String.valueOf((int) Math.round(damage)));
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            Player onlinePlayer = Bukkit.getPlayer(uuid);
            if (onlinePlayer != null) {
                formatted = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(onlinePlayer, formatted);
            } else {
                formatted = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(Bukkit.getOfflinePlayer(uuid), formatted);
            }
        }
        return Utils.color(formatted);
    }

    private void startDespawnTimer() {
        cancelDespawnTimer();

        int despawnSeconds = plugin.getConfig().getInt("settings.despawn-time");
        long despawnTicks = despawnSeconds * 20L;

        despawnTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (activeBoss != null && activeBoss.isAlive()) {
                    BossData data = activeBoss.getData();
                    broadcastDespawnMessage(data);
                    activeBoss.remove();
                    activeBoss = null;
                }
            }
        }.runTaskLater(plugin, despawnTicks);
    }

    public void cancelDespawnTimer() {
        if (despawnTask != null) {
            despawnTask.cancel();
            despawnTask = null;
        }
    }

    private void broadcastDespawnMessage(BossData data) {
        FileConfiguration config = plugin.getConfig();
        String prefix = Utils.color(config.getString("message.prefix"));
        String message = config.getString("message.boss-despawn");

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("prefix", prefix);
        placeholders.put("bossname", Utils.color(data.getName()));

        String formatted = Utils.color(Utils.replacePlaceholders(message, placeholders));
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendMessage(formatted);
        }
    }
}
