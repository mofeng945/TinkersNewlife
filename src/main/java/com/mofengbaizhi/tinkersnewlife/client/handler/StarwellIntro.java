package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.KtuluMomo;
import com.mofengbaizhi.tinkersnewlife.network.PacketStarwellIntro;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderBlockScreenEffectEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class StarwellIntro {
    private static final int BARS_IN = 14;
    static final int GATE_OPEN = 98;
    public static final int STEP_END = 130;
    public static final int RIGHT_DRAW = 160;
    public static final int LEFT_DRAW = 189;
    public static final int POSE_END = 210;
    static final double ENTRY_DISTANCE = 2.3;
    private static final int SIDE = 145;
    private static final int LEFT_SIDE = 174;
    private static final int FACE = 204;
    private static final int WIDE = 226;
    private static final int BARS_OUT = 270;
    private static final float[] BEAM_COLOR = {.42F, .67F, 1F};
    private static Scene scene;

    private StarwellIntro() {}

    private static class CameraAccess {
        static final java.lang.reflect.Method POSITION = ObfuscationReflectionHelper.findMethod(
                Camera.class, "m_90584_", double.class, double.class, double.class);
    }

    private static final class Scene {
        final ClientLevel level;
        final PacketStarwellIntro start;
        final Vec3 altar;
        final Vec3 openingEye;
        final Vec3 openingTarget;
        int bossId;
        int lastEffectTick = -1;

        Scene(Minecraft mc, PacketStarwellIntro packet) {
            level = mc.level;
            start = packet;
            altar = Vec3.atBottomCenterOf(packet.altar());
            openingEye = mc.gameRenderer.getMainCamera().getPosition();
            openingTarget = openingEye.add(mc.player.getViewVector(1).scale(12));
        }

        double age(double partial) {
            return level.getGameTime() - start.start() + partial;
        }
    }

    public static void receive(PacketStarwellIntro packet) {
        Minecraft mc = Minecraft.getInstance();
        if (packet.bossId() != 0) {
            if (scene != null && scene.start.start() == packet.start() && scene.start.altar().equals(packet.altar())) {
                if (packet.bossId() < 0) scene = null;
                else scene.bossId = packet.bossId();
            }
            return;
        }
        if (mc.level == null || mc.player == null || mc.player.position().distanceToSqr(Vec3.atCenterOf(packet.altar())) > 625) return;
        scene = new Scene(mc, packet);
        mc.getSoundManager().play(new Undertone(scene));
    }

    private static Scene current() {
        Minecraft mc = Minecraft.getInstance();
        if (scene == null || scene.level != mc.level || mc.player == null || !mc.player.isAlive()
                || mc.getCameraEntity() != mc.player || mc.player.position().distanceToSqr(scene.altar) > 1024
                || scene.age(0) >= PacketStarwellIntro.END) return null;
        return scene;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Scene active = current();
        if (active == null) {
            scene = null;
            return;
        }
        int age = (int) active.age(0);
        if (age != active.lastEffectTick) {
            StarwellIntroEffects.particles(active.level, active.altar, age, active.lastEffectTick);
            active.lastEffectTick = age;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void angles(ViewportEvent.ComputeCameraAngles event) {
        Scene s = current();
        if (s == null) return;
        double age = Math.max(0, s.age(event.getPartialTick()));
        Vec3 center = s.altar;
        double height = 1.53;
        double facing = 0;
        if (s.level.getEntity(s.bossId) instanceof KtuluMomo boss) {
            center = boss.getPosition((float) event.getPartialTick());
            center = center.add(entryOffset(boss, age));
            height = boss.getBbHeight();
            facing = Math.toRadians(boss.getYRot());
        }
        Vec3 eye;
        Vec3 target;
        if (age < PacketStarwellIntro.REVEAL) {
            target = s.altar.add(0, 1.1, 0);
            eye = orbit(target, Math.toRadians(-145 + 116 * ease((age - BARS_IN) / (PacketStarwellIntro.REVEAL - BARS_IN))), 14, 6.1);
            double blend = ease(age / BARS_IN);
            eye = s.openingEye.lerp(eye, blend);
            target = s.openingTarget.lerp(target, blend);
        } else if (age < SIDE) {
            target = center.add(0, height * .69, 0);
            eye = orbit(target, facing + Math.toRadians(174 - 30 * ease((age - PacketStarwellIntro.REVEAL) / (SIDE - PacketStarwellIntro.REVEAL))), 3.7, .42);
        } else if (age < FACE) {
            boolean right = age < LEFT_SIDE;
            double progress = right ? (age - SIDE) / (LEFT_SIDE - SIDE) : (age - LEFT_SIDE) / (FACE - LEFT_SIDE);
            target = center.add(-Math.cos(facing) * (right ? .26 : -.26), height * .66,
                    -Math.sin(facing) * (right ? .26 : -.26));
            eye = orbit(target, facing + Math.toRadians((right ? 1 : -1) * (105 - 30 * ease(progress))), 3.45, .18);
        } else if (age < WIDE) {
            target = center.add(0, height * .84, 0);
            eye = orbit(target, facing, 2.35 - .28 * ease((age - FACE) / (WIDE - FACE)), .15);
        } else {
            double pull = ease((age - WIDE) / (BARS_OUT - WIDE));
            target = center.add(0, height * (.84 - .24 * pull), 0);
            eye = orbit(target, facing + Math.toRadians(16 * pull), 2.07 + 9.8 * pull, .15 + 3.5 * pull);
            if (age > BARS_OUT) {
                double back = ease((age - BARS_OUT) / (PacketStarwellIntro.END - BARS_OUT));
                var player = Minecraft.getInstance().player;
                Vec3 normalEye = event.getCamera().getPosition();
                eye = eye.lerp(normalEye, back);
                target = target.lerp(normalEye.add(player.getViewVector((float) event.getPartialTick()).scale(12)), back);
            }
        }
        var hit = s.level.clip(new ClipContext(target, eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                Minecraft.getInstance().player));
        if (age >= BARS_IN && age < BARS_OUT && hit.getType() == HitResult.Type.BLOCK) {
            eye = hit.getLocation().lerp(target, .06);
        }
        Vec3 look = target.subtract(eye);
        try {
            CameraAccess.POSITION.invoke(event.getCamera(), eye.x, eye.y, eye.z);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            TinkersNewlife.LOGGER.warn("Unable to position Starwell intro camera", failure);
            scene = null;
            return;
        }
        event.setYaw((float) Math.toDegrees(Math.atan2(-look.x, look.z)));
        event.setPitch((float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())));
        event.setRoll(0F);
    }

    private static Vec3 orbit(Vec3 target, double angle, double distance, double rise) {
        return target.add(-Math.sin(angle) * distance, rise, Math.cos(angle) * distance);
    }

    private static double ease(double progress) {
        double t = Mth.clamp(progress, 0, 1);
        return t * t * (3 - 2 * t);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fov(ViewportEvent.ComputeFov event) {
        Scene s = current();
        if (s != null) {
            double age = s.age(event.getPartialTick());
            double weight = ease(age / BARS_IN) * ease((PacketStarwellIntro.END - age) / (PacketStarwellIntro.END - BARS_OUT));
            event.setFOV(Mth.lerp(weight, event.getFOV(), 53));
        }
    }

    @SubscribeEvent
    public static void letterbox(RenderGuiEvent.Pre event) {
        Scene s = current();
        if (s == null) return;
        var window = event.getWindow();
        int width = window.getGuiScaledWidth(), height = window.getGuiScaledHeight();
        double age = s.age(event.getPartialTick());
        double amount = ease(age / BARS_IN) * ease((PacketStarwellIntro.END - age) / (PacketStarwellIntro.END - BARS_OUT));
        int bar = (int) Math.round(Math.max(0, (height - width / 2.39) * .5) * amount);
        event.getGuiGraphics().fill(0, 0, width, bar, 0xFF000000);
        event.getGuiGraphics().fill(0, height - bar, width, height, 0xFF000000);
        StarwellIntroEffects.impact(event.getGuiGraphics(), width, height, bar, age);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hideHand(RenderHandEvent event) {
        if (current() != null) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void hideOverlay(RenderBlockScreenEffectEvent event) {
        if (current() != null) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void input(InputEvent.InteractionKeyMappingTriggered event) {
        if (current() != null) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void movement(MovementInputUpdateEvent event) {
        if (current() == null || event.getEntity() != Minecraft.getInstance().player) return;
        var input = event.getInput();
        input.leftImpulse = 0;
        input.forwardImpulse = 0;
        input.jumping = false;
    }

    public static boolean ownsBeacon(net.minecraft.world.level.block.entity.BeaconBlockEntity beacon) {
        Scene active = current();
        return active != null && beacon.getLevel() == active.level
                && beacon.getBlockPos().equals(active.start.altar().below(12));
    }

    public static double bossAge(KtuluMomo boss, float partialTick) {
        Scene active = current();
        return active != null && boss.level() == active.level && boss.getId() == active.bossId
                ? active.age(partialTick) : -1;
    }

    public static Vec3 entryOffset(KtuluMomo boss, double age) {
        double distance = entryDistance(age);
        double yaw = Math.toRadians(boss.getYRot());
        return new Vec3(-Math.sin(yaw) * distance, 0, Math.cos(yaw) * distance);
    }

    static double entryDistance(double age) {
        return -ENTRY_DISTANCE * (1 - ease((age - PacketStarwellIntro.REVEAL) / (STEP_END - PacketStarwellIntro.REVEAL)));
    }

    public static int bossLight(KtuluMomo boss, int packedLight) {
        Scene s = current();
        if (s == null || s.bossId != boss.getId()) return packedLight;
        double age = s.age(0);
        int block = age < STEP_END ? 5 : age < FACE ? 10 : age < WIDE ? 15 : 11;
        return net.minecraft.client.renderer.LightTexture.pack(block,
                net.minecraft.client.renderer.LightTexture.sky(packedLight));
    }

    @SubscribeEvent
    public static void beams(RenderLevelStageEvent event) {
        Scene s = current();
        if (s == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        double age = s.age(event.getPartialTick());
        Vec3 camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (int i = 0; i < 5 && age < PacketStarwellIntro.REVEAL; i++) {
            double radius = i == 0 ? 0 : 6.5;
            double angle = (i - 1) * Math.PI / 2;
            double strength = ease((age - 18 - i * 13) / 9) * ease((PacketStarwellIntro.REVEAL - age) / 18);
            if (strength <= 0) continue;
            pose.pushPose();
            try {
                pose.translate(s.altar.x - camera.x - .5 + radius * Math.cos(angle),
                        s.altar.y - camera.y, s.altar.z - camera.z - .5 + radius * Math.sin(angle));
                float beam = (float) strength * (i == 0 ? .19F : .12F);
                BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION,
                        event.getPartialTick(), 1F, s.level.getGameTime(), 0, (int) (18 * strength) + 1,
                        BEAM_COLOR, beam, beam * 1.45F);
            } finally {
                pose.popPose();
            }
        }
        StarwellIntroEffects.gates(pose, buffers, s.altar.subtract(camera), age);
        buffers.endBatch();
    }

    public static float ambientGain() {
        Scene s = current();
        return s == null ? 1F : (float) (1 - .78 * ease(s.age(0) / 4)
                * ease((PacketStarwellIntro.END - s.age(0)) / 14));
    }

    private static final class Undertone extends AbstractTickableSoundInstance {
        private final Scene source;

        Undertone(Scene source) {
            super(SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, RandomSource.create());
            this.source = source;
            this.looping = true;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.pitch = .57F;
            this.volume = .015F;
        }

        @Override
        public void tick() {
            if (current() != source) {
                stop();
                return;
            }
            double tick = source.age(0);
            volume = (float) Math.max(.015, .58 * ease(tick / 38)
                    * ease((PacketStarwellIntro.END - tick) / 26));
        }
    }
}
