import glob
import json
import os
import re

BASE = r"d:\LemonDev\minecraftdouququ"
JSON_DIR = os.path.join(BASE, "src", "main", "resources", "assets", "minecraftdouququ", "data", "mobs")
OUT_DIR = os.path.join(BASE, "src", "main", "java", "com", "lemondev", "minecraftdouququ", "module", "combat", "skill", "mobs")


def esc(s: str) -> str:
    return s.replace("\\", "\\\\").replace("\"", "\\\"")


TPL = """package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class {cls} implements mob_skill_unit {{
    private static final String ACTIVE_SKILL_NAME = "{n1}";
    private static final String ACTIVE_EFFECT = "{e1}";
    private static final int ACTIVE_COOLDOWN_SECONDS = {cd1};
    private static final String PASSIVE_ONE_NAME = "{n2}";
    private static final String PASSIVE_ONE_TRIGGER = "{t2}";
    private static final String PASSIVE_ONE_EFFECT = "{e2}";
    private static final String PASSIVE_TWO_NAME = "{n3}";
    private static final String PASSIVE_TWO_TRIGGER = "{t3}";
    private static final String PASSIVE_TWO_EFFECT = "{e3}";
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Integer> lifeGuardUsed = new HashMap<>();

    public {cls}(SkillCommonFunctions commonFunctions) {{
        this.commonFunctions = commonFunctions;
    }}

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {{
        if (PASSIVE_ONE_EFFECT.contains("免疫") || PASSIVE_ONE_EFFECT.contains("Debuff")) {{
            mob_skill_utils.clearNegative(caster);
        }}
    }}

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {{
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {{
            return false;
        }}
        LivingEntity enemy = mob_skill_utils.findNearestEnemy(caster, enemies);
        boolean applied = mob_skill_utils.applyEffectText(commonFunctions, caster, allies, enemy, ACTIVE_EFFECT, currentTick);
        if (!applied) {{
            return false;
        }}
        nextCastTick.put(caster.getUuid(), currentTick + (long) Math.max(1, ACTIVE_COOLDOWN_SECONDS) * 20L);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }}

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {{
        if (PASSIVE_ONE_TRIGGER.contains("常驻") && PASSIVE_ONE_EFFECT.contains("伤害降低")) {{
            if (target.getEntityWorld() instanceof net.minecraft.server.world.ServerWorld world) {{
                double p = mob_skill_utils.extractPercent(PASSIVE_ONE_EFFECT, 15.0D) / 100.0D;
                float reduced = Math.max(0.0F, incomingDamage * (float) (1.0D - p));
                if (reduced > 0.0F) {{
                    target.damage(world, attacker.getDamageSources().mobAttack(attacker), reduced);
                }}
                mob_skill_utils.broadcast(server, target, PASSIVE_ONE_NAME, Formatting.YELLOW);
                return true;
            }}
        }}
        if (PASSIVE_ONE_TRIGGER.contains("受击") || PASSIVE_ONE_TRIGGER.contains("移动时") || PASSIVE_ONE_TRIGGER.contains("生命低于") || PASSIVE_ONE_TRIGGER.contains("未攻击") || PASSIVE_ONE_TRIGGER.contains("未受击")) {{
            double chance = mob_skill_utils.extractPercent(PASSIVE_ONE_EFFECT, 20.0D) / 100.0D;
            if (target.getRandom().nextDouble() < chance) {{
                mob_skill_utils.applyEffectText(commonFunctions, target, allies, attacker, PASSIVE_ONE_EFFECT, currentTick);
                mob_skill_utils.broadcast(server, target, PASSIVE_ONE_NAME, Formatting.YELLOW);
                if (PASSIVE_ONE_EFFECT.contains("闪避率") || PASSIVE_ONE_EFFECT.contains("不可选中") || PASSIVE_ONE_EFFECT.contains("隐身") || PASSIVE_ONE_EFFECT.contains("抵挡")) {{
                    return true;
                }}
            }}
        }}
        if (PASSIVE_ONE_TRIGGER.contains("致死") || PASSIVE_ONE_EFFECT.contains("抵挡致死伤害")) {{
            if (target.getHealth() <= incomingDamage) {{
                int maxCount = (int) Math.max(1.0D, mob_skill_utils.extractNumber(PASSIVE_ONE_EFFECT, 1.0D));
                int used = lifeGuardUsed.getOrDefault(target.getUuid(), 0);
                if (used < maxCount) {{
                    lifeGuardUsed.put(target.getUuid(), used + 1);
                    target.setHealth(Math.max(1.0F, target.getMaxHealth() * 0.3F));
                    mob_skill_utils.broadcast(server, target, PASSIVE_ONE_NAME, Formatting.GOLD);
                    return true;
                }}
            }}
        }}
        return false;
    }}

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {{
        LivingEntity enemy = mob_skill_utils.findNearestEnemy(caster, enemies);
        boolean applied = mob_skill_utils.applyEffectText(commonFunctions, caster, allies, enemy, PASSIVE_TWO_EFFECT, currentTick);
        if (!applied) {{
            return false;
        }}
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }}

    @Override
    public void onAllySkillCast(MinecraftServer server, LivingEntity allyCaster, LivingEntity allyTarget, List<LivingEntity> allies, long currentTick) {{
        if (!PASSIVE_ONE_TRIGGER.contains("友军释放技能时")) {{
            return;
        }}
        mob_skill_utils.applyEffectText(commonFunctions, allyCaster, allies, allyTarget, PASSIVE_ONE_EFFECT, currentTick);
        mob_skill_utils.broadcast(server, allyCaster, PASSIVE_ONE_NAME, Formatting.BLUE);
    }}
}}
"""


for p in sorted(glob.glob(os.path.join(JSON_DIR, "0[0-3][0-9]_*.json"))):
    code = int(os.path.basename(p).split("_")[0])
    if code < 5 or code > 33:
        continue
    d = json.load(open(p, "r", encoding="utf-8"))
    skills = d.get("skills", [])
    if len(skills) < 3:
        continue
    entity = d["id"].split(":", 1)[1].lower()
    cls = re.sub(r"[^a-z0-9_]+", "_", entity)
    s1, s2, s3 = skills[:3]
    content = TPL.format(
        cls=cls,
        n1=esc(s1.get("name", "主动技能")),
        e1=esc(s1.get("effect", "")),
        cd1=int(s1.get("cooldown", 0) or 0),
        n2=esc(s2.get("name", "被动技能一")),
        t2=esc(s2.get("triggerCondition", "")),
        e2=esc(s2.get("effect", "")),
        n3=esc(s3.get("name", "被动技能二")),
        t3=esc(s3.get("triggerCondition", "")),
        e3=esc(s3.get("effect", "")),
    )
    with open(os.path.join(OUT_DIR, f"{cls}.java"), "w", encoding="utf-8") as f:
        f.write(content)

print("generated 005-033 files")
