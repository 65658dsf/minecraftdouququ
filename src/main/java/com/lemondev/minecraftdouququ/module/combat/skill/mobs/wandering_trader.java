package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class wandering_trader implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "隐身药水";
    private static final String ACTIVE_EFFECT = "进入隐身状态（无法被选中），持续3秒，并清除仇恨";
    private static final int ACTIVE_COOLDOWN_SECONDS = 15;
    private static final String PASSIVE_ONE_NAME = "行商羊驼";
    private static final String PASSIVE_ONE_TRIGGER = "常驻";
    private static final String PASSIVE_ONE_EFFECT = "战斗开始时召唤2只行商羊驼（远程吐口水攻击），羊驼拥有本体30%属性";
    private static final String PASSIVE_TWO_NAME = "绝版好货";
    private static final String PASSIVE_TWO_TRIGGER = "升星时";
    private static final String PASSIVE_TWO_EFFECT = "为己方全体提供“不死图腾”效果（抵挡一次致死伤害并回血），持续5秒";
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Integer> lifeGuardUsed = new HashMap<>();

    public wandering_trader(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        if (PASSIVE_ONE_EFFECT.contains("免疫") || PASSIVE_ONE_EFFECT.contains("Debuff")) {
            mob_skill_utils.clearNegative(caster);
        }
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        LivingEntity enemy = mob_skill_utils.findNearestEnemy(caster, enemies);
        boolean applied = mob_skill_utils.applyEffectText(commonFunctions, caster, allies, enemy, ACTIVE_EFFECT, currentTick);
        if (!applied) {
            return false;
        }
        nextCastTick.put(caster.getUuid(), currentTick + (long) Math.max(1, ACTIVE_COOLDOWN_SECONDS) * 20L);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        if (PASSIVE_ONE_TRIGGER.contains("常驻") && PASSIVE_ONE_EFFECT.contains("伤害降低")) {
            if (target.getEntityWorld() instanceof net.minecraft.server.world.ServerWorld world) {
                double p = mob_skill_utils.extractPercent(PASSIVE_ONE_EFFECT, 15.0D) / 100.0D;
                float reduced = Math.max(0.0F, incomingDamage * (float) (1.0D - p));
                if (reduced > 0.0F) {
                    target.damage(world, attacker.getDamageSources().mobAttack(attacker), reduced);
                }
                mob_skill_utils.broadcast(server, target, PASSIVE_ONE_NAME, Formatting.YELLOW);
                return true;
            }
        }
        if (PASSIVE_ONE_TRIGGER.contains("受击") || PASSIVE_ONE_TRIGGER.contains("移动时") || PASSIVE_ONE_TRIGGER.contains("生命低于") || PASSIVE_ONE_TRIGGER.contains("未攻击") || PASSIVE_ONE_TRIGGER.contains("未受击")) {
            double chance = mob_skill_utils.extractPercent(PASSIVE_ONE_EFFECT, 20.0D) / 100.0D;
            if (target.getRandom().nextDouble() < chance) {
                mob_skill_utils.applyEffectText(commonFunctions, target, allies, attacker, PASSIVE_ONE_EFFECT, currentTick);
                mob_skill_utils.broadcast(server, target, PASSIVE_ONE_NAME, Formatting.YELLOW);
                if (PASSIVE_ONE_EFFECT.contains("闪避率") || PASSIVE_ONE_EFFECT.contains("不可选中") || PASSIVE_ONE_EFFECT.contains("隐身") || PASSIVE_ONE_EFFECT.contains("抵挡")) {
                    return true;
                }
            }
        }
        if (PASSIVE_ONE_TRIGGER.contains("致死") || PASSIVE_ONE_EFFECT.contains("抵挡致死伤害")) {
            if (target.getHealth() <= incomingDamage) {
                int maxCount = (int) Math.max(1.0D, mob_skill_utils.extractNumber(PASSIVE_ONE_EFFECT, 1.0D));
                int used = lifeGuardUsed.getOrDefault(target.getUuid(), 0);
                if (used < maxCount) {
                    lifeGuardUsed.put(target.getUuid(), used + 1);
                    target.setHealth(Math.max(1.0F, target.getMaxHealth() * 0.3F));
                    mob_skill_utils.broadcast(server, target, PASSIVE_ONE_NAME, Formatting.GOLD);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        LivingEntity enemy = mob_skill_utils.findNearestEnemy(caster, enemies);
        boolean applied = mob_skill_utils.applyEffectText(commonFunctions, caster, allies, enemy, PASSIVE_TWO_EFFECT, currentTick);
        if (!applied) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }

    @Override
    public void onAllySkillCast(MinecraftServer server, LivingEntity allyCaster, LivingEntity allyTarget, List<LivingEntity> allies, long currentTick) {
        if (!PASSIVE_ONE_TRIGGER.contains("友军释放技能时")) {
            return;
        }
        mob_skill_utils.applyEffectText(commonFunctions, allyCaster, allies, allyTarget, PASSIVE_ONE_EFFECT, currentTick);
        mob_skill_utils.broadcast(server, allyCaster, PASSIVE_ONE_NAME, Formatting.BLUE);
    }
}
