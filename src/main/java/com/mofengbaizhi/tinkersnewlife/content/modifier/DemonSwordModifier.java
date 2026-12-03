package com.mofengbaizhi.tinkersnewlife.content.modifier;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.content.item.FlyingSwordItem;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.DurabilityShieldModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.UUID;

public final class DemonSwordModifier extends DurabilityShieldModifier implements MeleeHitModifierHook {
    private static final int CAPACITY = 50;
    private static final int SOULS_PER_KILL = 20;
    private static final int COLOR = 0x70429A;
    private static final net.minecraft.resources.ResourceLocation SOURCE_ID = TinkersNewlife.prefix("demon_sword_source");

    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks) {
        super.registerHooks(hooks);
        hooks.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override public int getPriority() { return 160; }
    @Override public int getShieldCapacity(IToolStackView tool, ModifierEntry modifier) { return CAPACITY; }
    @Override
    public int onDamageTool(IToolStackView tool, ModifierEntry modifier, int amount, LivingEntity holder) {
        if (holder instanceof Player player && player.getAbilities().instabuild) return amount;
        return super.onDamageTool(tool, modifier, amount, holder);
    }
    @Override public int getDurabilityRGB(IToolStackView tool, ModifierEntry modifier) {
        return getAmount(tool) > 0 ? COLOR : -1;
    }
    @Override public Boolean showDurabilityBar(IToolStackView tool, ModifierEntry modifier) {
        return getAmount(tool) > 0 ? Boolean.TRUE : null;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        var target = context.getLivingTarget();
        if (target != null && !target.level().isClientSide && damageDealt > 0 && target.isDeadOrDying()) {
            addShield(tool, modifier, SOULS_PER_KILL);
        }
    }

    public static boolean hasSouls(ItemStack stack) {
        var tool = ToolHelper.getToolStack(stack);
        return ToolHelper.getActiveModifierLevel(tool, Modifiers.DEMON_SWORD.getId()) > 0
                && Modifiers.DEMON_SWORD.get().getAmount(tool) > 0;
    }

    public static String markSource(IToolStackView tool) {
        if (ToolHelper.getActiveModifierLevel(tool, Modifiers.DEMON_SWORD.getId()) <= 0
                && ToolHelper.getActiveModifierLevel(tool, Modifiers.SWORD_BURST.getId()) <= 0) return "";
        var data = tool.getPersistentData();
        String id = data.getString(SOURCE_ID);
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
            data.putString(SOURCE_ID, id);
        }
        return id;
    }

    public static ItemStack findSource(Player owner, String id) {
        if (id.isEmpty()) return ItemStack.EMPTY;
        ItemStack equipped = FlyingSwordCuriosHandler.equippedSwordOf(owner);
        if (matches(equipped, id)) return equipped;
        var inventory = owner.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (matches(stack, id)) return stack;
        }
        return ItemStack.EMPTY;
    }

    private static boolean matches(ItemStack stack, String id) {
        return stack.getItem() instanceof FlyingSwordItem
                && id.equals(ToolHelper.getToolStack(stack).getPersistentData().getString(SOURCE_ID));
    }

    public static int drainSouls(IToolStackView tool) {
        if (ToolHelper.getActiveModifierLevel(tool, Modifiers.DEMON_SWORD.getId()) <= 0) return 0;
        var modifier = Modifiers.DEMON_SWORD.get();
        int amount = modifier.getAmount(tool);
        modifier.setAmount(tool, new ModifierEntry(Modifiers.DEMON_SWORD.getId(), 1), 0);
        return amount;
    }

    public static ItemStack findProjectileSource(Player owner, ItemStack snapshot) {
        var launched = ToolHelper.getToolStack(snapshot);
        return launched == null ? ItemStack.EMPTY : findSource(owner, launched.getPersistentData().getString(SOURCE_ID));
    }

    public static ItemStack creditProjectileKill(Player owner, ItemStack snapshot) {
        ItemStack source = findProjectileSource(owner, snapshot);
        var tool = ToolHelper.getToolStack(source);
        if (ToolHelper.getActiveModifierLevel(tool, Modifiers.DEMON_SWORD.getId()) <= 0) return ItemStack.EMPTY;
        var modifier = Modifiers.DEMON_SWORD.get();
        modifier.addShield(tool, new ModifierEntry(Modifiers.DEMON_SWORD.getId(), 1), SOULS_PER_KILL);
        tool.updateStack(source);
        return source;
    }
}
