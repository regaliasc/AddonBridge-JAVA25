package fr.linesia.addonbridge.runtime;

import fr.linesia.addonbridge.spec.EnumStateFactory;
import org.powernukkitx.block.property.type.BlockPropertyType;
import org.powernukkitx.block.property.type.EnumPropertyType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class EnumStates implements EnumStateFactory {

    private final ClassFactory classes;

    public EnumStates(ClassFactory classes) {
        this.classes = classes;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public BlockPropertyType<?> create(String stateName, List<String> values) {
        List<String> constants = new ArrayList<>();
        for (String value : values) {
            String constant = value.toUpperCase(Locale.ENGLISH);
            if (!isJavaIdentifier(constant) || constants.contains(constant)) {
                return null;
            }
            constants.add(constant);
        }
        if (constants.isEmpty()) {
            return null;
        }
        try {
            Class<? extends Enum<?>> generated = classes.enumClass(stateName, constants);
            Object[] enumConstants = generated.getEnumConstants();
            return EnumPropertyType.of(stateName, (Class) generated, (Enum) enumConstants[0]);
        } catch (Throwable e) {
            return null;
        }
    }

    private static boolean isJavaIdentifier(String value) {
        if (value.isEmpty() || !Character.isJavaIdentifierStart(value.charAt(0))) {
            return false;
        }
        for (int i = 1; i < value.length(); i++) {
            if (!Character.isJavaIdentifierPart(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }
}
