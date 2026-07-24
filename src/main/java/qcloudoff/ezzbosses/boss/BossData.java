package qcloudoff.ezzbosses.boss;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class BossData {

    private final String id;
    private final String name;
    private final EntityType entityType;
    private final double health;
    private final double damage;
    private final List<String> rewardCommands;
    private final List<String> rewardCommands1;
    private final List<String> rewardCommands2;
    private final List<String> rewardCommands3;
    private final List<PotionEffect> potionEffects;

    public BossData(String id, ConfigurationSection section) {
        this.id = id;
        this.name = section.getString("name");
        this.health = section.getDouble("health");
        this.damage = section.getDouble("damage");

        EntityType type = EntityType.ZOMBIE;
        try {
            type = EntityType.valueOf(section.getString("type").toUpperCase());
        } catch (IllegalArgumentException ignored) {
        }
        this.entityType = type;

        List<String> rewards = section.getStringList("reward");
        List<String> rewards1 = section.getStringList("reward1");
        if (rewards1 == null || rewards1.isEmpty()) {
            rewards1 = rewards;
        }
        this.rewardCommands1 = Collections.unmodifiableList(rewards1 != null ? rewards1 : Collections.emptyList());
        this.rewardCommands = this.rewardCommands1;

        List<String> rewards2 = section.getStringList("reward2");
        this.rewardCommands2 = Collections.unmodifiableList(rewards2 != null ? rewards2 : Collections.emptyList());

        List<String> rewards3 = section.getStringList("reward3");
        this.rewardCommands3 = Collections.unmodifiableList(rewards3 != null ? rewards3 : Collections.emptyList());

        List<PotionEffect> effects = new ArrayList<>();
        List<String> potionStrings = section.getStringList("potion");
        if (potionStrings != null) {
            for (String potionStr : potionStrings) {
                String[] parts = potionStr.split(";");
                if (parts.length >= 2) {
                    try {
                        PotionEffectType effectType = PotionEffectType.getByName(parts[0].trim().toUpperCase());
                        int amplifier = Integer.parseInt(parts[1].trim()) - 1;
                        if (effectType != null) {
                            effects.add(new PotionEffect(effectType, Integer.MAX_VALUE, Math.max(0, amplifier)));
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        this.potionEffects = Collections.unmodifiableList(effects);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public EntityType getEntityType() {
        return entityType;
    }

    public double getHealth() {
        return health;
    }

    public double getDamage() {
        return damage;
    }

    public List<String> getRewardCommands() {
        return rewardCommands;
    }

    public List<String> getRewardCommands1() {
        return rewardCommands1;
    }

    public List<String> getRewardCommands2() {
        return rewardCommands2;
    }

    public List<String> getRewardCommands3() {
        return rewardCommands3;
    }

    public List<PotionEffect> getPotionEffects() {
        return potionEffects;
    }
}
