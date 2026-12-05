package com.mofengbaizhi.tinkersnewlife.content.modifier;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.goety.ModularStaffGoety;
import com.mofengbaizhi.tinkersnewlife.content.item.ModularStaffItem;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ToolStatsModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolContext;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.library.tools.stat.FloatToolStat;
import slimeknights.tconstruct.library.tools.stat.ModifierStatsBuilder;
import slimeknights.tconstruct.library.tools.stat.ToolStatId;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public class ModularStaffModifier extends Modifier implements ToolStatsModifierHook {

    private static final Logger LOGGER = LoggerFactory.getLogger(ModularStaffModifier.class);

    public static final FloatToolStat SPELL_ATTACK_DAMAGE = ToolStats.register(new FloatToolStat(
            new ToolStatId(TinkersNewlife.MOD_ID, "staff_spell_attack_damage"), 0x55DFFF, -1F, -1F, 2048F));

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.TOOL_STATS);
    }

    @Override
    public int getPriority() {
        return Integer.MIN_VALUE;
    }

    @Override
    public void addToolStats(IToolContext context, ModifierEntry modifier, ModifierStatsBuilder builder) {
        if (!(context.getItem() instanceof ModularStaffItem)) return;
        float damage = Math.max(0F, builder.getStat(ToolStats.ATTACK_DAMAGE));
        SPELL_ATTACK_DAMAGE.update(builder, damage);
        // Vanilla already contributes one point to the held item's displayed damage.
        if (context.getModifierLevel(Modifiers.PHYSICAL_MAGIC.getId()) == 0) {
            ToolStats.ATTACK_DAMAGE.multiply(builder, 0);
        }
    }

    // ============================================================
    //  功能2：法术增伤（附加伤害 + 法术强度增幅）
    // ============================================================
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        // ⭐ 混沌之流抽到"法术"时重发的那一发**本身就是铁魔法学派的法术类型** ✗ ⇒ 不加这道闸门的话，
        //    "魔杖法术增幅 = 原伤×k + 固定值" 会对同一次命中生效两遍（数值爆炸）✗（见 util/DamagePipeline）
        if (com.mofengbaizhi.tinkersnewlife.util.DamagePipeline.skipNested()) return;
        if (!(event.getSource().getEntity() instanceof Player player)) return;
        if (player.level().isClientSide) return; // ⭐ 客户端 setAmount 无效，且防止双端重复计算
        DamageSource source = event.getSource();
        if (!isSpellDamage(source)) return;
        float originalDamage = event.getAmount();

        float newDamage = getSpellAmplification(player, originalDamage);
        if (newDamage <= originalDamage) return; // 未持有有效魔杖，不处理
        event.setAmount(newDamage);

        // 粒子特效
        if (player.level() instanceof ServerLevel server) {
            LivingEntity target = event.getEntity();
            server.sendParticles(ParticleTypes.ENCHANT,
                    target.getX(),
                    target.getY() + target.getBbHeight() / 2,
                    target.getZ(),
                    8, 0.3, 0.3, 0.3, 0.1);
        }
    }

    public static float getSpellAmplification(Player player, float originalDamage) {
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();
        ItemStack staffStack = ItemStack.EMPTY;

        if (mainHand.getItem() instanceof ModularStaffItem) {
            staffStack = mainHand;
        } else if (offHand.getItem() instanceof ModularStaffItem) {
            staffStack = offHand;
        } else {
            return originalDamage;
        }

        return originalDamage * (1F + ironDamageBonus(staffStack));
    }

    public static float ironDamageBonus(ItemStack staff) {
        return ModularStaffGoety.getMode(staff) == ModularStaffGoety.MODE_IRON
                ? Math.min(.15F, staffAttack(staff) * .005F) : 0F;
    }

    public static float goetySoulDiscount(ItemStack staff) {
        return ModularStaffGoety.getMode(staff) == ModularStaffGoety.MODE_GOETY
                ? Math.min(.30F, staffAttack(staff) * .01F) : 0F;
    }

    private static float staffAttack(ItemStack staff) {
        if (!(staff.getItem() instanceof ModularStaffItem)) return 0F;
        ToolStack tool = ToolHelper.getToolStack(staff);
        if (tool == null || ToolHelper.getActiveModifierLevel(tool, Modifiers.MODULAR_STAFF_MODIFIER.getId()) <= 0) return 0F;
        float stored = tool.getStats().get(SPELL_ATTACK_DAMAGE);
        return Math.max(0F, stored < 0F ? tool.getStats().get(ToolStats.ATTACK_DAMAGE) : stored);
    }

    private static boolean isSpellDamage(DamageSource source) {
        return source.typeHolder().unwrapKey()
                .map(key -> key.location().getNamespace().equals("irons_spellbooks"))
                .orElse(false);
    }
}
