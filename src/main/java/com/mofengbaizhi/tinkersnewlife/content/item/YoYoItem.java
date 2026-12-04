package com.mofengbaizhi.tinkersnewlife.content.item;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.YoYoEntity;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import com.mofengbaizhi.tinkersnewlife.content.curse.StunHandler;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.item.ModifiableItem;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

public class YoYoItem extends ModifiableItem {

    public static final ToolDefinition YO_YO_DEFINITION =
            ToolDefinition.create(new ResourceLocation(TinkersNewlife.MOD_ID, "yo_yo"));

    /** 弓弦部件在工具中的索引（tool_definitions 第 4 个部件） */
    private static final int BOWSTRING_PART_INDEX = 3;

    public YoYoItem(Properties properties) {
        super(properties, YO_YO_DEFINITION);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        YoYoEntity attack = YoYoEntity.findAttack(player);
        if (attack != null && attack.isThrust() && attack.hand() == hand) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        if (!level.isClientSide && !start(player, hand, true)) return InteractionResultHolder.fail(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        if (entity instanceof Player player && stack == player.getMainHandItem()) {
            start(player, InteractionHand.MAIN_HAND, false);
        }
        return false;
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        start(player, InteractionHand.MAIN_HAND, false);
        return true;
    }

    private static boolean start(Player player, InteractionHand hand, boolean thrust) {
        if (player.level().isClientSide || !player.isAlive() || player.isSpectator() || player.isUsingItem()
                || StunHandler.blocksUse(player) || YoYoEntity.findAttack(player) != null) return false;
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof YoYoItem)) return false;
        ToolStack tool = ToolHelper.getToolStack(stack);
        if (tool == null || tool.isBroken()) return false;
        if (player.getCooldowns().isOnCooldown(stack.getItem())) return false;
        float attackDamage = tool.getStats().get(ToolStats.ATTACK_DAMAGE);
        if (!(attackDamage > 0F)) return false;

        boolean reverse = player.getPersistentData().getBoolean("tnlYoYoReverse");
        float attackSpeed = tool.getStats().get(ToolStats.ATTACK_SPEED);
        YoYoEntity attack = new YoYoEntity(player, hand, stack, attackDamage, attackSpeed,
                getBowstringVariantId(tool), thrust, reverse);
        if (!player.level().addFreshEntity(attack)) return false;
        if (!thrust) player.getPersistentData().putBoolean("tnlYoYoReverse", !reverse);
        return true;
    }

    /**
     * 获取弓弦部件的材质 VariantId 字符串（渲染器据此在客户端取材质颜色）。
     * 无弓弦部件或未知材质时返回空串（渲染器用默认白色）。
     */
    private static String getBowstringVariantId(ToolStack tool) {
        MaterialNBT materials = tool.getMaterials();
        if (materials == null || materials.size() <= BOWSTRING_PART_INDEX) {
            return "";
        }
        MaterialVariant variant = materials.get(BOWSTRING_PART_INDEX);
        if (variant == null || variant.isUnknown()) {
            return "";
        }
        return variant.getVariant().toString();
    }
}
