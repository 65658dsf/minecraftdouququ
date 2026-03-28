package com.lemondev.minecraftdouququ.module.combat.skill;

import com.lemondev.minecraftdouququ.module.combat.attribute.AttackPower;
import com.lemondev.minecraftdouququ.module.combat.attribute.AttackSpeed;
import com.lemondev.minecraftdouququ.module.combat.attribute.CritChance;
import com.lemondev.minecraftdouququ.module.combat.attribute.CritDamage;
import com.lemondev.minecraftdouququ.module.combat.attribute.DefensePower;
import com.lemondev.minecraftdouququ.module.combat.attribute.HealthPoint;
import com.lemondev.minecraftdouququ.module.combat.attribute.MoveSpeed;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;

public final class SkillCommonFunctions {
    private final List<HealOverTimeTask> healTasks = new ArrayList<>();

    public void tick(long currentTick) {
        Iterator<HealOverTimeTask> healIterator = healTasks.iterator();
        while (healIterator.hasNext()) {
            HealOverTimeTask task = healIterator.next();
            if (!task.target().isAlive() || currentTick > task.endTick()) {
                healIterator.remove();
                continue;
            }
            if (currentTick >= task.nextHealTick()) {
                task.target().heal(task.healPerSecond());
                task.advance();
            }
        }
        AttackPower.tick(currentTick);
        AttackSpeed.tick(currentTick);
        DefensePower.tick(currentTick);
        HealthPoint.tick(currentTick);
        MoveSpeed.tick(currentTick);
        CritChance.tick(currentTick);
        CritDamage.tick(currentTick);
    }

    public void applyHealPerSecond(LivingEntity target, double healPerSecond, int seconds, long currentTick) {
        if (!target.isAlive() || healPerSecond <= 0.0D || seconds <= 0) {
            return;
        }
        healTasks.add(new HealOverTimeTask(target, (float) healPerSecond, currentTick + (long) seconds * 20L, currentTick));
    }

    public void applyAttackBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        AttackPower.applyBuffPercent(target, percent, seconds, currentTick);
    }

    public void applyDefenseBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        DefensePower.applyBuffPercent(target, percent, seconds, currentTick);
    }

    public void applyDefenseBuffValue(LivingEntity target, double value, int seconds, long currentTick) {
        DefensePower.applyBuffValue(target, value, seconds, currentTick);
    }

    public void applyAttackSpeedBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        if (!target.isAlive()) {
            return;
        }
        AttackSpeed.applyBuffPercent(target, percent, seconds, currentTick);
    }

    public void applyMoveSpeedBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        if (!target.isAlive()) {
            return;
        }
        MoveSpeed.applyBuffPercent(target, percent, seconds, currentTick);
    }

    public void applyTemporaryMaxHealthPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        HealthPoint.applyTemporaryMaxHealthPercent(target, percent, seconds, currentTick);
    }

    public void applyCritChanceBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        CritChance.applyBuffPercent(target, percent, seconds, currentTick);
    }

    public void applyCritDamageBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        CritDamage.applyBuffPercent(target, percent, seconds, currentTick);
    }

    public double getCritChanceBuffPercent(UUID target, long currentTick) {
        return CritChance.getBuffPercent(target, currentTick);
    }

    public double getCritDamageBuffPercent(UUID target, long currentTick) {
        return CritDamage.getBuffPercent(target, currentTick);
    }

    public double getAttackSpeedBuffPercent(UUID target, long currentTick) {
        return AttackSpeed.getBuffPercent(target, currentTick);
    }

    private static final class HealOverTimeTask {
        private final LivingEntity target;
        private final float healPerSecond;
        private final long endTick;
        private long nextHealTick;

        private HealOverTimeTask(LivingEntity target, float healPerSecond, long endTick, long currentTick) {
            this.target = target;
            this.healPerSecond = healPerSecond;
            this.endTick = endTick;
            this.nextHealTick = currentTick + 20L;
        }

        private LivingEntity target() {
            return target;
        }

        private float healPerSecond() {
            return healPerSecond;
        }

        private long endTick() {
            return endTick;
        }

        private long nextHealTick() {
            return nextHealTick;
        }

        private void advance() {
            nextHealTick += 20L;
        }
    }

}
