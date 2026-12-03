package com.mofengbaizhi.tinkersnewlife.content.item;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.FlyingSwordEntity;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.modifier.DemonSwordModifier;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.item.ModifiableItem;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public class FlyingSwordItem extends ModifiableItem implements ICurioItem {
    private static final String APPEARANCES = "tnl_sword_appearances";
    private static final TagKey<Item> FORGE_SWORDS =
            TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/swords"));

    @Override
    public boolean overrideStackedOnOther(ItemStack stack, Slot slot, ClickAction action, Player player) {
        if (action == ClickAction.SECONDARY && slot.mayPickup(player) && recordAppearance(stack, slot.getItem(), player)) {
            return true;
        }
        return super.overrideStackedOnOther(stack, slot, action, player);
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action,
                                             Player player, SlotAccess access) {
        if (action == ClickAction.SECONDARY && slot.allowModification(player) && recordAppearance(stack, other, player)) {
            if (!player.level().isClientSide) slot.setChanged();
            return true;
        }
        return super.overrideOtherStackedOnMe(stack, other, slot, action, player, access);
    }

    private static boolean recordAppearance(ItemStack sword, ItemStack target, Player player) {
        if (target == sword || !(target.getItem() instanceof SwordItem || target.getItem() instanceof FlyingSwordItem
                || target.is(ItemTags.SWORDS) || target.is(FORGE_SWORDS)) || !canTransform(sword)) return false;
        if (!player.level().isClientSide) {
            ItemStack sample = target.copyWithCount(1);
            sample.removeTagKey(APPEARANCES);
            CompoundTag appearance = sample.save(new CompoundTag());
            CompoundTag data = sword.getOrCreateTag();
            ListTag appearances = data.getList(APPEARANCES, Tag.TAG_COMPOUND);
            if (!appearances.contains(appearance)) {
                appearances.add(appearance);
                data.put(APPEARANCES, appearances);
            }
        }
        return true;
    }

    private static boolean canTransform(ItemStack sword) {
        return ToolHelper.getActiveModifierLevel(ToolHelper.getToolStack(sword),
                Modifiers.SWORD_METAMORPHOSIS.getId()) > 0;
    }

    public static ItemStack chooseAppearance(ItemStack sword, RandomSource random) {
        if (sword.getTag() == null || !canTransform(sword)) return ItemStack.EMPTY;
        ListTag appearances = sword.getTag().getList(APPEARANCES, Tag.TAG_COMPOUND);
        return appearances.isEmpty() ? ItemStack.EMPTY : ItemStack.of(appearances.getCompound(random.nextInt(appearances.size())));
    }

    public static ItemStack projectileStack(ItemStack sword) {
        ItemStack copy = sword.copy();
        copy.removeTagKey(APPEARANCES);
        return copy;
    }

    /** A Curios AttributeModifiers list replaces the item's defaults in vanilla ItemStack. */
    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
    public static final class MeleeAttributes {
        private static final net.minecraft.world.entity.ai.attributes.AttributeModifier REACH =
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        UUID.fromString("450260ae-7ca6-4b99-80de-ef23f88deb75"), "Flying sword melee reach", 2.0,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION);

        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void restore(net.minecraftforge.event.ItemAttributeModifierEvent event) {
            var stack = event.getItemStack();
            var slot = net.minecraft.world.entity.EquipmentSlot.MAINHAND;
            if (event.getSlotType() != slot || !(stack.getItem() instanceof FlyingSwordItem sword)) return;
            event.addModifier(net.minecraftforge.common.ForgeMod.ENTITY_REACH.get(), REACH);
            if (stack.getTag() == null || !stack.getTag().contains("AttributeModifiers", net.minecraft.nbt.Tag.TAG_LIST)) return;
            var defaults = sword.getAttributeModifiers(slot, stack);
            for (var attribute : List.of(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                    net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED)) {
                if (!event.getOriginalModifiers().containsKey(attribute) && !event.getModifiers().containsKey(attribute)) {
                    defaults.get(attribute).forEach(modifier -> event.addModifier(attribute, modifier));
                }
            }
        }
    }

    public static final ToolDefinition FLYING_SWORD_DEFINITION =
            ToolDefinition.create(new ResourceLocation(TinkersNewlife.MOD_ID, "flying_sword"));

    private static final ModifierId FLYING_SWORD_MODIFIER =
            new ModifierId(new ResourceLocation(TinkersNewlife.MOD_ID, "flying_sword"));
    private static final ModifierId UNBREAKABLE_MODIFIER =
            new ModifierId(new ResourceLocation("tconstruct", "unbreakable"));

    /** 发射冷却键（工具持久数据，每把飞剑独立）：记录上次发射的世界 tick */
    private static final ResourceLocation KEY_LAST_FIRE =
            new ResourceLocation(TinkersNewlife.MOD_ID, "flying_sword_last_fire");
    /** 右键发射冷却（tick）：1 秒 */
    private static final int FIRE_COOLDOWN_TICKS = 20;
    /** 场上同时存在的飞剑投影上限（每把飞剑独立计算） */
    public static final int MAX_ACTIVE_SWORDS = 5;

    private static final Random RANDOM = new Random();

    // ✅ 发射标志：标记当前正在右键发射飞剑的玩家
    public static final ThreadLocal<UUID> EMITTING_PLAYER = new ThreadLocal<>();

    public FlyingSwordItem(Properties properties) {
        super(properties, FLYING_SWORD_DEFINITION);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            try {
                // ✅ 设置发射标志
                EMITTING_PLAYER.set(player.getUUID());

                // ✅ 使用 ToolHelper 安全获取
                ToolStack tool = ToolHelper.getToolStack(stack);
                if (tool == null || tool.isBroken()) {
                    return InteractionResultHolder.fail(stack);
                }

                if (ToolHelper.getActiveModifierLevel(tool, FLYING_SWORD_MODIFIER) <= 0) {
                    return InteractionResultHolder.pass(stack);
                }

                // ⭐ 场上飞剑投影数量上限：单把飞剑最多同时存在 MAX_ACTIVE_SWORDS 把。
                // 达到上限时直接拒绝发射（不消耗耐久、也不进入冷却）。
                int activeSwords = level.getEntitiesOfClass(FlyingSwordEntity.class,
                        player.getBoundingBox().inflate(96.0),
                        e -> e.isAlive() && !e.isFollowUp() && e.getOwner() != null && player.getUUID().equals(e.getOwner().getUUID())
                ).size();
                if (activeSwords >= MAX_ACTIVE_SWORDS) {
                    player.displayClientMessage(Component.translatable(
                            "message.tinkersnewlife.flying_sword.limit", MAX_ACTIVE_SWORDS), true);
                    return InteractionResultHolder.fail(stack);
                }

                // ⭐ 发射冷却：单次发射后需冷却 1s（20 tick）才能发射下一把（每把飞剑独立记录）
                ToolDataNBT fireData = tool.getPersistentData();
                int lastFire = fireData.getInt(KEY_LAST_FIRE);
                int nowTick = (int) level.getGameTime();
                if (nowTick - lastFire < FIRE_COOLDOWN_TICKS) {
                    return InteractionResultHolder.fail(stack);
                }
                fireData.putInt(KEY_LAST_FIRE, nowTick);

                boolean hasUnbreakable = ToolHelper.getActiveModifierLevel(tool, UNBREAKABLE_MODIFIER) > 0;
                String soulSource = DemonSwordModifier.markSource(tool);
                int actualCost = 0;

                if (!hasUnbreakable) {
                    // ✅ 走匠魂正常耐久逻辑：受粘液覆层（Overslime）等 onDamageTool 钩子减免（覆层优先吸收）
                    int before = tool.getDamage();
                    boolean destroyed = slimeknights.tconstruct.library.tools.helper.ToolDamageUtil.damage(tool, 20, player, stack);
                    if (destroyed || tool.isBroken()) {
                        return InteractionResultHolder.fail(stack);
                    }
                    // 魔剑只返还实际扣除的剑身耐久，魂力吸收的部分不能修复剑身。
                    actualCost = soulSource.isEmpty() ? 20 : tool.getDamage() - before;
                }
                if (!soulSource.isEmpty()) tool.updateStack(stack);

                boolean isChaseMode = getMode(stack) == 1;

                float mainDamage = tool.getStats().get(ToolStats.ATTACK_DAMAGE);
                float projectileDamage = mainDamage * 0.6f;

                // ⭐§830 用户口径：「**修一下飞剑攻击实体的颜色**……**还是跟着实际物品走**」✓
                //   原来这里传的是 {@link #createRandomFlyingSword()} —— 一把**随机材料拼出来的"假飞剑"** ✗
                //   （它从**全整合包** tier ≥ 3 的材料里随机抽 5 个 ✓ 与玩家手里那把毫无关系 ✗）；
                //   而抽到的材料若在这把剑的部件上**没有对应贴图**，匠魂会退回"按材料颜色生成"的外观 ✗
                //   ⇒ 飞出去的就是**一片红 / 杂色** ✗（用户实测的正是这个 ✓）。
                //   ⇒ 现在直接用手上这把的真实外观 ✓（材料、贴图、强化带来的外观全都跟着走 ✓）。
                ItemStack flyingLook = stack.copy();

                FlyingSwordEntity sword = new FlyingSwordEntity(level, player, projectileDamage, flyingLook);
                sword.rollSwordBurst(stack);
                sword.setChaseMode(isChaseMode);
                sword.setLaunchDirection(player.getLookAngle());
                if (isChaseMode) {
                    sword.findAndSetTarget();
                }

                final int cost = actualCost;
                sword.setReturnCallback(hitCount -> {
                    if (!level.isClientSide && cost > 0) {
                        int repair = Math.max(0, cost - hitCount);
                        if (repair > 0) {
                            ItemStack currentStack = soulSource.isEmpty() ? player.getItemInHand(hand)
                                    : DemonSwordModifier.findSource(player, soulSource);
                            // ✅ 使用 ToolHelper 安全获取
                            ToolStack currentTool = ToolHelper.getToolStack(currentStack);
                            // ⭐ 损坏的飞剑不接受返还修复（与"损坏即失效"统一口径）
                            if (ToolHelper.getActiveModifierLevel(currentTool, FLYING_SWORD_MODIFIER) > 0) {
                                int newDamage = Math.max(0, currentTool.getDamage() - repair);
                                currentTool.setDamage(newDamage);
                                currentTool.updateStack(currentStack);
                            }
                        }
                    }
                });

                sword.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 0.75f, 1.0F);
                sword.beginHandLaunch(player, hand);
                level.addFreshEntity(sword);

                return InteractionResultHolder.success(stack);
            } finally {
                // ✅ 清除发射标志
                EMITTING_PLAYER.remove();
            }
        }
        return InteractionResultHolder.success(stack);
    }

    /**
     * ⚠ §830 起**不再被使用** ✗（飞出去的那把改成"手上这把的真实外观" ✓ 见 {@code use} 里的 {@code flyingLook}）。
     * <p>保留它是因为"每次射出不同外观"这个玩法本身没坏 ✓ —— 想恢复的话把 {@code use} 里那行换回来即可 ✓。
     */
    @SuppressWarnings("unused")
    private ItemStack createRandomFlyingSword() {
        List<IMaterial> available = new ArrayList<>();
        for (IMaterial mat : MaterialRegistry.getInstance().getAllMaterials()) {
            if (mat.getTier() >= 3) {
                available.add(mat);
            }
        }
        if (available.isEmpty()) {
            return new ItemStack(this);
        }
        MaterialVariant[] variants = new MaterialVariant[5];
        for (int i = 0; i < 5; i++) {
            IMaterial mat = available.get(RANDOM.nextInt(available.size()));
            variants[i] = MaterialVariant.of(mat);
        }
        MaterialNBT materials = MaterialNBT.of(variants);
        ItemStack stack = new ItemStack(this);
        // ✅ 使用 ToolHelper 安全获取
        ToolStack tool = ToolHelper.getToolStack(stack);
        if (tool == null) return stack;
        tool.setMaterials(materials);
        tool.rebuildStats();
        tool.updateStack(stack);
        return stack;
    }

    public static int getMode(ItemStack stack) {
        // ✅ 使用 ToolHelper 安全获取
        ToolStack tool = ToolHelper.getToolStack(stack);
        if (tool == null) return 0;
        return ToolHelper.getActiveModifierLevel(tool, Modifiers.SWORD_SENTIENCE.getId()) > 0 ? 1 : 0;
    }

    // ---- ICurioItem ----
    @Override
    public boolean canEquip(SlotContext context, ItemStack stack) {
        return FlyingSwordCuriosHandler.SWORD_SLOT.equals(context.identifier());
    }

    @Override
    public boolean canEquipFromUse(SlotContext context, ItemStack stack) {
        return false;
    }
}
