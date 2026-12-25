package com.mofengbaizhi.tinkersnewlife.client.anim;

import com.mofengbaizhi.starall_lib.api.client.AnimationResource;
import com.mofengbaizhi.starall_lib.api.client.ItemAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import java.util.Map;

/** Resource choices and reload lifecycle for TNL weapons. */
public final class AnimationClip extends ItemAnimation {
    private AnimationClip(ItemAnimation source) {
        super(source);
    }

    public static AnimationClip load(ResourceLocation id) {
        ItemAnimation clip = ItemAnimation.load(id);
        return clip == null ? null : new AnimationClip(clip);
    }

    // ── 缓存（每帧都读文件太浪费 ✓ 但改完文件要能生效 ✓）──────────────────────────

    /**
     * 备选文件名 ✓ —— **按顺序命中就用** ✓（§920 起改成"不再挑文件名" ✓
     * 你 Blockbench 导出叫什么名字都行 ✓，随便改 ✓）。
     *
     * <p>Blockbench 默认导出名是「工程名 + `.animation.json`」✓，工程名跟着导入的几何走 ✓
     * ⇒ 用户那份几何叫 `spear_firstperson` ⇒ 导出来就是 {@code spear_firstperson.animation.json} ✓。
     */
    public static final ResourceLocation[] SPEAR_CANDIDATES = {
            new ResourceLocation("tinkersnewlife", "tnl_anim/spear_firstperson.animation.json"),
            new ResourceLocation("tinkersnewlife", "tnl_anim/spear_first_person.animation.json"),
            new ResourceLocation("tinkersnewlife", "tnl_anim/spear_first_person.json"),
    };

    /** §988 弹弓的备选动画文件 ✓（名字随意 ✓ 找不到就扫 tnl_anim 里带 slingshot 的 json ✓） */
    public static final ResourceLocation[] SLINGSHOT_CANDIDATES = {
            new ResourceLocation("tinkersnewlife", "tnl_anim/slingshot_firstperson.animation.json"),
            new ResourceLocation("tinkersnewlife", "tnl_anim/slingshot_first_person.animation.json"),
            new ResourceLocation("tinkersnewlife", "tnl_anim/slingshot_first_person.json"),
    };

    private static final AnimationResource<AnimationClip> SLINGSHOT =
            new AnimationResource<>(SLINGSHOT_CANDIDATES, "tnl_anim", "slingshot", AnimationClip::load);
    private static final AnimationResource<AnimationClip> SPEAR =
            new AnimationResource<>(SPEAR_CANDIDATES, "tnl_anim", "spear", AnimationClip::load);

    public static AnimationClip slingshotFirstPerson() { return SLINGSHOT.get(); }
    public static AnimationClip spearAnimation() { return SPEAR.get(); }
    public static AnimationClip spearFirstPerson() { return SPEAR.get(); }

    public static void clearCache() {
        SPEAR.reset();
        SLINGSHOT.reset();
    }
}
