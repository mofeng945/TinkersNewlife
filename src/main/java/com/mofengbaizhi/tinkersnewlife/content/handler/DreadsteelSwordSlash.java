package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.tinkersnewlife.content.entity.DreadsteelSlashEntity;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid="tinkersnewlife")
public final class DreadsteelSwordSlash {
    private static final ModifierId DREAD = new ModifierId(new net.minecraft.resources.ResourceLocation("tinkersnewlife", "dreadsteel"));
    private static final Map<ServerPlayer,Long> LAST=new WeakHashMap<>();
    private DreadsteelSwordSlash() {}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void swing(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getTarget() instanceof net.minecraft.world.entity.LivingEntity)) return;
        ItemStack stack=player.getMainHandItem();
        var tool=ToolHelper.getToolStack(stack);
        int rank=ToolHelper.getActiveModifierLevel(tool,DREAD);
        if(rank<=0)return;
        long now=player.level().getGameTime();
        if(LAST.getOrDefault(player,Long.MIN_VALUE)==now)return;
        LAST.put(player,now);
        float base=(float)player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        float angle=(player.getRandom().nextFloat()*2-1)*65;
        var slash=DreadsteelSlashEntity.swing(player.level(),player,base*(1+rank*.1f),1.1f+rank*.22f,angle);
        player.level().addFreshEntity(slash);
    }
}
