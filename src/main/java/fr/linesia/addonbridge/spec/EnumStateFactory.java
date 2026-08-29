package fr.linesia.addonbridge.spec;

import org.powernukkitx.block.property.type.BlockPropertyType;

import java.util.List;

@FunctionalInterface
public interface EnumStateFactory {

    BlockPropertyType<?> create(String stateName, List<String> values);
}
