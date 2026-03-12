package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class tropical_fish implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "色彩斑斓";
    private static final String ACTIVE_EFFECT = "对一名敌人造成微量伤害并使其致盲（命中率降低50%）2秒";
    private static final int ACTIVE_COOLDOWN_SECONDS = 8;
    private static final String PASSIVE_ONE_NAME = "剧毒触碰";
    private static final String PASSIVE_ONE_TRIGGER = "受击时";
    private static final String PASSIVE_ONE_EFFECT = "攻击者有30%概率中毒，每秒受到攻击力30%的伤害，持续3秒";
    private static final String PASSIVE_TWO_NAME = "珊瑚共生";
    private static final String PASSIVE_TWO_TRIGGER = "升星时";
    private static final String PASSIVE_TWO_EFFECT = "为周围友军施加一层“珊瑚护甲”，提升20%防御力，持续6秒";
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Integer> lifeGuardUsed = new HashMap<>();

    public tropical_fish(SkillCommonFunctions commonFunctions) {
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
