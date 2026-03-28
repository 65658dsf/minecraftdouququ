package com.lemondev.minecraftdouququ.module.combat.attribute;

import com.lemondev.minecraftdouququ.MinecraftDouququMod;
import java.util.List;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;

public final class EquipmentAttributeNeutralizer {
    private static final double EPSILON = 1.0E-9D;
    private static final List<NeutralizedAttribute> ATTRIBUTES = List.of(
            new NeutralizedAttribute(EntityAttributes.MAX_HEALTH, "max_health"),
            new NeutralizedAttribute(EntityAttributes.ATTACK_DAMAGE, "attack_damage"),
            new NeutralizedAttribute(EntityAttributes.ARMOR, "armor"),
            new NeutralizedAttribute(EntityAttributes.ARMOR_TOUGHNESS, "armor_toughness"),
            new NeutralizedAttribute(EntityAttributes.MOVEMENT_SPEED, "movement_speed")
    );

    private EquipmentAttributeNeutralizer() {
    }

    public static void refresh(LivingEntity entity) {
        for (NeutralizedAttribute attribute : ATTRIBUTES) {
            refreshAttribute(entity, attribute.attribute(), attribute.key());
        }
        HealthPoint.clampCurrentToMax(entity);
    }

    private static void refreshAttribute(LivingEntity entity, RegistryEntry<EntityAttribute> attribute, String key) {
        EntityAttributeInstance instance = entity.getAttributeInstance(attribute);
        if (instance == null) {
            return;
        }
        Totals totals = collectEquipmentTotals(entity, attribute);
        updateModifier(instance, modifierId(key, "value"), -totals.addValue(), EntityAttributeModifier.Operation.ADD_VALUE);
        updateModifier(instance, modifierId(key, "base"), -totals.addMultipliedBase(), EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        double totalCancel = Math.abs(totals.totalMultiplier() - 1.0D) <= EPSILON
                ? 0.0D
                : (1.0D / totals.totalMultiplier()) - 1.0D;
        updateModifier(instance, modifierId(key, "total"), totalCancel, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    private static Totals collectEquipmentTotals(LivingEntity entity, RegistryEntry<EntityAttribute> attribute) {
        double[] totals = new double[]{0.0D, 0.0D, 1.0D};
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            var stack = entity.getEquippedStack(slot);
            if (stack.isEmpty()) {
                continue;
            }
            stack.applyAttributeModifiers(slot, (stackAttribute, modifier) -> {
                if (!stackAttribute.equals(attribute)) {
                    return;
                }
                switch (modifier.operation()) {
                    case ADD_VALUE -> totals[0] += modifier.value();
                    case ADD_MULTIPLIED_BASE -> totals[1] += modifier.value();
                    case ADD_MULTIPLIED_TOTAL -> totals[2] *= 1.0D + modifier.value();
                }
            });
        }
        return new Totals(totals[0], totals[1], totals[2]);
    }

    private static void updateModifier(EntityAttributeInstance instance, Identifier id, double value, EntityAttributeModifier.Operation operation) {
        if (Math.abs(value) <= EPSILON) {
            instance.removeModifier(id);
            return;
        }
        instance.overwritePersistentModifier(new EntityAttributeModifier(id, value, operation));
    }

    private static Identifier modifierId(String key, String operation) {
        return Identifier.of(MinecraftDouququMod.MOD_ID, "equipment_neutralizer/" + key + "/" + operation);
    }

    private record NeutralizedAttribute(RegistryEntry<EntityAttribute> attribute, String key) {
    }

    private record Totals(double addValue, double addMultipliedBase, double totalMultiplier) {
    }
}
