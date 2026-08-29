package fr.linesia.addonbridge.runtime;

import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.powernukkitx.block.Block;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.item.Item;

import java.lang.invoke.MethodHandles;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ClassFactory {

    private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();
    private static final String PACKAGE = ClassFactory.class.getPackageName().replace('.', '/');
    private static final String ITEM_BASE = PACKAGE + "/AddonItem";
    private static final String BLOCK_BASE = PACKAGE + "/AddonBlock";
    private static final String ENTITY_BASE = PACKAGE + "/AddonEntity";
    private static final String PROJECTILE_BASE = PACKAGE + "/AddonProjectile";
    private static final String REGISTRY = PACKAGE + "/AddonRegistry";
    private static final String BLOCK_PROPERTIES = "org/powernukkitx/block/BlockProperties";
    private static final String ENTITY_DEFINITION = "org/powernukkitx/entity/custom/CustomEntityDefinition";

    private final Set<String> usedNames = new HashSet<>();

    @SuppressWarnings("unchecked")
    public Class<? extends Item> itemClass(String identifier) throws IllegalAccessException {
        String name = uniqueName("Item", identifier);
        ClassWriter writer = newWriter(name, ITEM_BASE);
        MethodVisitor constructor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.visitCode();
        constructor.visitVarInsn(Opcodes.ALOAD, 0);
        constructor.visitLdcInsn(identifier);
        constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, ITEM_BASE, "<init>", "(Ljava/lang/String;)V", false);
        constructor.visitInsn(Opcodes.RETURN);
        constructor.visitMaxs(2, 1);
        constructor.visitEnd();
        writer.visitEnd();
        return (Class<? extends Item>) define(writer);
    }

    @SuppressWarnings("unchecked")
    public Class<? extends Block> blockClass(String identifier) throws IllegalAccessException {
        String name = uniqueName("Block", identifier);
        ClassWriter writer = newWriter(name, BLOCK_BASE);
        writer.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL,
                "PROPERTIES", "L" + BLOCK_PROPERTIES + ";", null, null).visitEnd();

        MethodVisitor clinit = writer.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        clinit.visitCode();
        clinit.visitLdcInsn(identifier);
        clinit.visitMethodInsn(Opcodes.INVOKESTATIC, REGISTRY, "blockProperties",
                "(Ljava/lang/String;)L" + BLOCK_PROPERTIES + ";", false);
        clinit.visitFieldInsn(Opcodes.PUTSTATIC, name, "PROPERTIES", "L" + BLOCK_PROPERTIES + ";");
        clinit.visitInsn(Opcodes.RETURN);
        clinit.visitMaxs(1, 0);
        clinit.visitEnd();

        MethodVisitor constructor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>",
                "(Lorg/powernukkitx/block/BlockState;)V", null, null);
        constructor.visitCode();
        constructor.visitVarInsn(Opcodes.ALOAD, 0);
        constructor.visitVarInsn(Opcodes.ALOAD, 1);
        constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, BLOCK_BASE, "<init>",
                "(Lorg/powernukkitx/block/BlockState;)V", false);
        constructor.visitInsn(Opcodes.RETURN);
        constructor.visitMaxs(2, 2);
        constructor.visitEnd();

        MethodVisitor getter = writer.visitMethod(Opcodes.ACC_PUBLIC, "getProperties",
                "()L" + BLOCK_PROPERTIES + ";", null, null);
        getter.visitCode();
        getter.visitFieldInsn(Opcodes.GETSTATIC, name, "PROPERTIES", "L" + BLOCK_PROPERTIES + ";");
        getter.visitInsn(Opcodes.ARETURN);
        getter.visitMaxs(1, 1);
        getter.visitEnd();

        writer.visitEnd();
        return (Class<? extends Block>) define(writer);
    }

    @SuppressWarnings("unchecked")
    public Class<? extends Entity> entityClass(String identifier) throws IllegalAccessException {
        return entityClass(identifier, false);
    }

    @SuppressWarnings("unchecked")
    public Class<? extends Entity> entityClass(String identifier, boolean projectile) throws IllegalAccessException {
        String base = projectile ? PROJECTILE_BASE : ENTITY_BASE;
        String name = uniqueName(projectile ? "Projectile" : "Entity", identifier);
        ClassWriter writer = newWriter(name, base);
        writer.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL,
                "DEF", "L" + ENTITY_DEFINITION + ";", null, null).visitEnd();

        MethodVisitor clinit = writer.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        clinit.visitCode();
        clinit.visitLdcInsn(identifier);
        clinit.visitMethodInsn(Opcodes.INVOKESTATIC, REGISTRY, "entityDefinition",
                "(Ljava/lang/String;)L" + ENTITY_DEFINITION + ";", false);
        clinit.visitFieldInsn(Opcodes.PUTSTATIC, name, "DEF", "L" + ENTITY_DEFINITION + ";");
        clinit.visitInsn(Opcodes.RETURN);
        clinit.visitMaxs(1, 0);
        clinit.visitEnd();

        MethodVisitor constructor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>",
                "(Lorg/powernukkitx/level/format/IChunk;Lorg/powernukkitx/nbt/tag/CompoundTag;)V", null, null);
        constructor.visitCode();
        constructor.visitVarInsn(Opcodes.ALOAD, 0);
        constructor.visitVarInsn(Opcodes.ALOAD, 1);
        constructor.visitVarInsn(Opcodes.ALOAD, 2);
        constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, base, "<init>",
                "(Lorg/powernukkitx/level/format/IChunk;Lorg/powernukkitx/nbt/tag/CompoundTag;)V", false);
        constructor.visitInsn(Opcodes.RETURN);
        constructor.visitMaxs(3, 3);
        constructor.visitEnd();

        MethodVisitor getter = writer.visitMethod(Opcodes.ACC_PUBLIC, "getIdentifier",
                "()Ljava/lang/String;", null, null);
        getter.visitCode();
        getter.visitLdcInsn(identifier);
        getter.visitInsn(Opcodes.ARETURN);
        getter.visitMaxs(1, 1);
        getter.visitEnd();

        writer.visitEnd();
        return (Class<? extends Entity>) define(writer);
    }

    @SuppressWarnings("unchecked")
    public Class<? extends Enum<?>> enumClass(String stateName, List<String> constants) throws IllegalAccessException {
        String name = uniqueName("State", stateName);
        String descriptor = "L" + name + ";";
        String arrayDescriptor = "[" + descriptor;

        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL | Opcodes.ACC_SUPER | Opcodes.ACC_ENUM,
                name, "Ljava/lang/Enum<" + descriptor + ">;", "java/lang/Enum", null);

        for (String constant : constants) {
            writer.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL | Opcodes.ACC_ENUM,
                    constant, descriptor, null, null).visitEnd();
        }
        writer.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL | Opcodes.ACC_SYNTHETIC,
                "$VALUES", arrayDescriptor, null, null).visitEnd();

        MethodVisitor constructor = writer.visitMethod(Opcodes.ACC_PRIVATE, "<init>",
                "(Ljava/lang/String;I)V", "()V", null);
        constructor.visitCode();
        constructor.visitVarInsn(Opcodes.ALOAD, 0);
        constructor.visitVarInsn(Opcodes.ALOAD, 1);
        constructor.visitVarInsn(Opcodes.ILOAD, 2);
        constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Enum", "<init>",
                "(Ljava/lang/String;I)V", false);
        constructor.visitInsn(Opcodes.RETURN);
        constructor.visitMaxs(3, 3);
        constructor.visitEnd();

        MethodVisitor values = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
                "values", "()" + arrayDescriptor, null, null);
        values.visitCode();
        values.visitFieldInsn(Opcodes.GETSTATIC, name, "$VALUES", arrayDescriptor);
        values.visitMethodInsn(Opcodes.INVOKEVIRTUAL, arrayDescriptor, "clone", "()Ljava/lang/Object;", false);
        values.visitTypeInsn(Opcodes.CHECKCAST, arrayDescriptor);
        values.visitInsn(Opcodes.ARETURN);
        values.visitMaxs(1, 0);
        values.visitEnd();

        MethodVisitor valueOf = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
                "valueOf", "(Ljava/lang/String;)" + descriptor, null, null);
        valueOf.visitCode();
        valueOf.visitLdcInsn(org.objectweb.asm.Type.getObjectType(name));
        valueOf.visitVarInsn(Opcodes.ALOAD, 0);
        valueOf.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Enum", "valueOf",
                "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;", false);
        valueOf.visitTypeInsn(Opcodes.CHECKCAST, name);
        valueOf.visitInsn(Opcodes.ARETURN);
        valueOf.visitMaxs(2, 1);
        valueOf.visitEnd();

        MethodVisitor clinit = writer.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        clinit.visitCode();
        for (int i = 0; i < constants.size(); i++) {
            clinit.visitTypeInsn(Opcodes.NEW, name);
            clinit.visitInsn(Opcodes.DUP);
            clinit.visitLdcInsn(constants.get(i));
            pushInt(clinit, i);
            clinit.visitMethodInsn(Opcodes.INVOKESPECIAL, name, "<init>", "(Ljava/lang/String;I)V", false);
            clinit.visitFieldInsn(Opcodes.PUTSTATIC, name, constants.get(i), descriptor);
        }
        pushInt(clinit, constants.size());
        clinit.visitTypeInsn(Opcodes.ANEWARRAY, name);
        for (int i = 0; i < constants.size(); i++) {
            clinit.visitInsn(Opcodes.DUP);
            pushInt(clinit, i);
            clinit.visitFieldInsn(Opcodes.GETSTATIC, name, constants.get(i), descriptor);
            clinit.visitInsn(Opcodes.AASTORE);
        }
        clinit.visitFieldInsn(Opcodes.PUTSTATIC, name, "$VALUES", arrayDescriptor);
        clinit.visitInsn(Opcodes.RETURN);
        clinit.visitMaxs(5, 0);
        clinit.visitEnd();

        writer.visitEnd();
        return (Class<? extends Enum<?>>) define(writer);
    }

    private static void pushInt(MethodVisitor visitor, int value) {
        if (value <= 5) {
            visitor.visitInsn(Opcodes.ICONST_0 + value);
        } else if (value <= Byte.MAX_VALUE) {
            visitor.visitIntInsn(Opcodes.BIPUSH, value);
        } else {
            visitor.visitIntInsn(Opcodes.SIPUSH, value);
        }
    }

    private static ClassWriter newWriter(String internalName, String superName) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER,
                internalName, null, superName, null);
        return writer;
    }

    private static Class<?> define(ClassWriter writer) throws IllegalAccessException {
        return LOOKUP.defineClass(writer.toByteArray());
    }

    private String uniqueName(String kind, String identifier) {
        String slug = identifier.replaceAll("[^A-Za-z0-9]", "_");
        String candidate = PACKAGE + "/" + kind + "$" + slug;
        if (usedNames.add(candidate)) {
            return candidate;
        }
        int suffix = 2;
        String unique;
        do {
            unique = candidate + "_" + suffix++;
        } while (!usedNames.add(unique));
        return unique;
    }
}
