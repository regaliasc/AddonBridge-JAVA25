package fr.linesia.addonbridge.loot;

import org.powernukkitx.Player;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.enchantment.Enchantment;

import java.util.concurrent.ThreadLocalRandom;

public final class LootContext {

    private final Item tool;
    private final Player killer;

    public LootContext(Item tool, Player killer) {
        this.tool = tool;
        this.killer = killer;
    }

    public Item tool() {
        return tool;
    }

    public boolean killedByPlayer() {
        return killer != null;
    }

    public int looting() {
        if (tool == null) {
            return 0;
        }
        Enchantment enchantment = tool.getEnchantment(Enchantment.ID_LOOTING);
        return enchantment == null ? 0 : enchantment.getLevel();
    }

    public int fortune() {
        if (tool == null) {
            return 0;
        }
        Enchantment enchantment = tool.getEnchantment(Enchantment.ID_FORTUNE_DIGGING);
        return enchantment == null ? 0 : enchantment.getLevel();
    }

    public boolean silkTouch() {
        return tool != null && tool.getEnchantment(Enchantment.ID_SILK_TOUCH) != null;
    }

    public ThreadLocalRandom random() {
        return ThreadLocalRandom.current();
    }
}
