package com.mofengbaizhi.tinkersnewlife.network;

import com.mofengbaizhi.starall_lib.api.PacketRegistrar;
import com.mofengbaizhi.tinkersnewlife.content.astral.AstralProjection;
import com.mofengbaizhi.tinkersnewlife.content.handler.DragonViltrum;
import com.mofengbaizhi.tinkersnewlife.content.modifier.PixieTreasureModifier;
import com.mofengbaizhi.tinkersnewlife.content.modifier.SandSeaHunterModifier;
import com.mofengbaizhi.tinkersnewlife.content.modifier.SoulBodyModifier;
import com.mofengbaizhi.tinkersnewlife.content.modifier.WitherGazeModifier;
import com.mofengbaizhi.tinkersnewlife.content.modifier.events.DreadsteelHandler;
import com.mofengbaizhi.tinkersnewlife.content.unlock.FlyingSwordUnlock;
import com.mofengbaizhi.tinkersnewlife.network.compendium.PacketCompendiumAbsorb;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketBlackBirdCamera;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketBlackBirdInput;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketConstructSelect;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketCursedSpeechSelect;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketDropWardenBars;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketMobDisguise;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketNueInput;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenConstructScreen;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenCursedSpeechScreen;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenPlantScreen;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenPuppetScreen;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenShikigamiScreen;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenSpiritScreen;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenWuWeiScreen;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketPlantSelect;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketProjectionStun;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketPuppetInput;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketPuppetSelect;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketQueryCurseVault;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketScrollCast;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketSpiritSelect;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketSpiritState;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketSummonShikigami;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketSwitchTechnique;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncCurse;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncCurseVault;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncCursedChant;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncForge;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketTitlesSelect;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketTitlesSync;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketToggleDomain;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketUseReverseTechnique;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketUseTechnique;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiDisguise;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiOpenGui;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiSelect;
import com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards;
import com.mofengbaizhi.tinkersnewlife.network.dragon.DragonManualStudyView;
import com.mofengbaizhi.tinkersnewlife.network.dragon.DragonStaffAction;
import com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar;
import com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoBossMusic;
import com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoBuy;
import com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoHire;
import com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoHireState;
import com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoMenuAction;
import com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoMenuOpen;
import com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoOpen;
import com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoSoldState;
import com.mofengbaizhi.tinkersnewlife.network.portal.PacketCreatePortal;
import com.mofengbaizhi.tinkersnewlife.network.portal.PacketOpenDimensionPassScreen;
import com.mofengbaizhi.tinkersnewlife.network.rate.PacketOpenPioneerRates;
import com.mofengbaizhi.tinkersnewlife.network.rate.PacketRequestPioneerRates;
import com.mofengbaizhi.tinkersnewlife.network.starfall.PacketKtuluShieldFlash;
import com.mofengbaizhi.tinkersnewlife.network.starfall.PacketStarfallHit;
import com.mofengbaizhi.tinkersnewlife.network.starfall.PacketStarfallShoot;
import com.mofengbaizhi.tinkersnewlife.network.stuck.PacketPullArrow;
import com.mofengbaizhi.tinkersnewlife.network.stuck.PacketStuckArrow;
import com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordFlightPackets;
import com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordGuardView;
import com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordMeleeView;
import com.mofengbaizhi.tinkersnewlife.network.tools.PacketAeonianTicks;
import com.mofengbaizhi.tinkersnewlife.network.tools.PacketDragonStaffUse;
import com.mofengbaizhi.tinkersnewlife.network.tools.PacketOpenBag;
import com.mofengbaizhi.tinkersnewlife.network.tools.PacketPortableRecipe;
import com.mofengbaizhi.tinkersnewlife.network.tools.PacketSortBag;
import com.mofengbaizhi.tinkersnewlife.network.tools.PacketSwingOffhand;
import com.mofengbaizhi.tinkersnewlife.network.tools.PacketThrustGhost;
import com.mofengbaizhi.tinkersnewlife.network.tools.PacketVaultAction;
import com.mofengbaizhi.tinkersnewlife.network.tools.PacketVaultSync;
import net.minecraftforge.network.simple.SimpleChannel;

/** Append new messages at the end. Indices are part of the existing network protocol. */
public final class ModPackets {
    private ModPackets() {}

    public static void register(SimpleChannel channel) {
        PacketRegistrar packets = new PacketRegistrar(channel);
        // 注册网络包
        packets.toServer(PacketDragonStaffUse.class, PacketDragonStaffUse::toBytes, PacketDragonStaffUse::new, PacketDragonStaffUse::handle);
        packets.toServer(PacketOpenBag.class, PacketOpenBag::toBytes, PacketOpenBag::new, PacketOpenBag::handle);
        packets.toServer(PacketVaultAction.class,
                PacketVaultAction::toBytes,
                PacketVaultAction::new,
                PacketVaultAction::handle);
        packets.toClient(PacketVaultSync.class,
                PacketVaultSync::toBytes,
                PacketVaultSync::new,
                PacketVaultSync::handle);
        packets.toClient(PacketAeonianTicks.class,
                PacketAeonianTicks::toBytes,
                PacketAeonianTicks::new,
                PacketAeonianTicks::handle);
        // 呪蔵存量查询（C2S）与回包（S2C）：准星对准时显示
        packets.toServer(PacketQueryCurseVault.class,
                PacketQueryCurseVault::toBytes,
                PacketQueryCurseVault::new,
                PacketQueryCurseVault::handle);
        packets.toClient(PacketSyncCurseVault.class,
                PacketSyncCurseVault::toBytes,
                PacketSyncCurseVault::new,
                PacketSyncCurseVault::handle);
        packets.toServer(PacketSortBag.class, PacketSortBag::toBytes, PacketSortBag::new, PacketSortBag::handle);
        // 保留已删除的飞剑切换包编号，避免现有通道将新旧版本的后续包解码成不同类型。
        packets.reserve();
        packets.toServer(PacketToggleDomain.class, PacketToggleDomain::toBytes, PacketToggleDomain::new, PacketToggleDomain::handle);
        packets.toServer(PacketUseTechnique.class, PacketUseTechnique::toBytes, PacketUseTechnique::new, PacketUseTechnique::handle);
        packets.toClient(PacketTitlesSync.class, PacketTitlesSync::toBytes, PacketTitlesSync::new, PacketTitlesSync::handle);
        packets.toServer(PacketTitlesSelect.class, PacketTitlesSelect::toBytes, PacketTitlesSelect::new, PacketTitlesSelect::handle);
        packets.toServer(PacketScrollCast.class, PacketScrollCast::toBytes, PacketScrollCast::new, PacketScrollCast::handle);
        // §744 工业开拓之证：客户端"刷新产率界面"的请求（每 5 秒一次；服务端会复核玩家是否真带着绑定该维度的饰品 ✓）
        packets.toServer(PacketRequestPioneerRates.class,
                PacketRequestPioneerRates::toBytes,
                PacketRequestPioneerRates::new,
                PacketRequestPioneerRates::handle);        // §742 工业开拓之证：服务端把"绑定维度的物品产率"发过来并开屏（只读列表 ✓）
        packets.toClient(PacketOpenPioneerRates.class,
                PacketOpenPioneerRates::toBytes,
                PacketOpenPioneerRates::new,
                PacketOpenPioneerRates::handle);
        // 墨默菜单三选项（自建显式包，不走容器按钮包）
        packets.toServer(PacketMomoMenuAction.class, PacketMomoMenuAction::toBytes, PacketMomoMenuAction::new, PacketMomoMenuAction::handle);
        // §910 百宝书吞噬一本书（客户端识别【拖着百宝书 + 右键帕秋莉书】的手势后发过来 ✓ 服务端校验后写 NBT ✓）
        packets.toServer(PacketCompendiumAbsorb.class,
                PacketCompendiumAbsorb::toBytes,
                PacketCompendiumAbsorb::new,
                PacketCompendiumAbsorb::handle);
        packets.toClient(PacketMomoSoldState.class,
                PacketMomoSoldState::toBytes,
                PacketMomoSoldState::new,
                PacketMomoSoldState::handle);
        packets.toClient(PacketMomoMenuOpen.class,
                PacketMomoMenuOpen::toBytes,
                PacketMomoMenuOpen::new,
                PacketMomoMenuOpen::handle);
        packets.toServer(PacketUseReverseTechnique.class,
                PacketUseReverseTechnique::toBytes,
                PacketUseReverseTechnique::new,
                PacketUseReverseTechnique::handle);
        packets.toServer(PacketSwitchTechnique.class, PacketSwitchTechnique::toBytes, PacketSwitchTechnique::new, PacketSwitchTechnique::handle);
        packets.toServer(PacketSummonShikigami.class, PacketSummonShikigami::toBytes, PacketSummonShikigami::new, PacketSummonShikigami::handle);
        packets.toServer(PacketBlackBirdInput.class,
                PacketBlackBirdInput::toBytes,
                PacketBlackBirdInput::new,
                PacketBlackBirdInput::handle);
        packets.toServer(PacketPuppetInput.class,
                PacketPuppetInput::toBytes,
                PacketPuppetInput::new,
                PacketPuppetInput::handle);
        packets.toServer(PacketNueInput.class,
                PacketNueInput::toBytes,
                PacketNueInput::new,
                PacketNueInput::handle);
        packets.toServer(PacketPuppetSelect.class,
                PacketPuppetSelect::toBytes,
                PacketPuppetSelect::new,
                PacketPuppetSelect::handle);
        packets.toServer(PacketPlantSelect.class,
                PacketPlantSelect::toBytes,
                PacketPlantSelect::new,
                PacketPlantSelect::handle);
        packets.toServer(PacketSpiritSelect.class,
                PacketSpiritSelect::toBytes,
                PacketSpiritSelect::new,
                PacketSpiritSelect::handle);
        packets.toServer(PacketWuWeiSelect.class,
                PacketWuWeiSelect::toBytes,
                PacketWuWeiSelect::new,
                PacketWuWeiSelect::handle);
        packets.toServer(PacketWuWeiOpenGui.class,
                PacketWuWeiOpenGui::toBytes,
                PacketWuWeiOpenGui::new,
                PacketWuWeiOpenGui::handle);
        packets.toServer(PacketMomoBuy.class,
                PacketMomoBuy::toBytes,
                PacketMomoBuy::new,
                PacketMomoBuy::handle);
        packets.toServer(PacketMomoHire.class,
                PacketMomoHire::toBytes,
                PacketMomoHire::new,
                PacketMomoHire::handle);
        packets.toServer(PacketConstructSelect.class,
                PacketConstructSelect::toBytes,
                PacketConstructSelect::new,
                PacketConstructSelect::handle);
        packets.toServer(PacketCursedSpeechSelect.class,
                PacketCursedSpeechSelect::toBytes,
                PacketCursedSpeechSelect::new,
                PacketCursedSpeechSelect::handle);
        // 服务端→客户端
        packets.toClient(PacketSyncCurse.class, PacketSyncCurse::toBytes, PacketSyncCurse::new, PacketSyncCurse::handle);
        packets.toClient(PacketOpenShikigamiScreen.class, PacketOpenShikigamiScreen::toBytes, PacketOpenShikigamiScreen::new, PacketOpenShikigamiScreen::handle);
        packets.toClient(PacketBlackBirdCamera.class, PacketBlackBirdCamera::toBytes, PacketBlackBirdCamera::new, PacketBlackBirdCamera::handle);
        packets.toClient(PacketOpenWuWeiScreen.class,
                PacketOpenWuWeiScreen::toBytes,
                PacketOpenWuWeiScreen::new,
                PacketOpenWuWeiScreen::handle);
        packets.toClient(PacketOpenPuppetScreen.class,
                PacketOpenPuppetScreen::toBytes,
                PacketOpenPuppetScreen::new,
                PacketOpenPuppetScreen::handle);
        packets.toClient(PacketOpenPlantScreen.class,
                PacketOpenPlantScreen::toBytes,
                PacketOpenPlantScreen::new,
                PacketOpenPlantScreen::handle);
        packets.toClient(PacketOpenSpiritScreen.class,
                PacketOpenSpiritScreen::toBytes,
                PacketOpenSpiritScreen::new,
                PacketOpenSpiritScreen::handle);
        // 咒灵操术回执：个体"是否在场上"的权威状态（服务端决定成败后同步，客户端只照着改 UI）
        packets.toClient(PacketSpiritState.class,
                PacketSpiritState::toBytes,
                PacketSpiritState::new,
                PacketSpiritState::handle);
        packets.toClient(PacketWuWeiDisguise.class,
                PacketWuWeiDisguise::toBytes,
                PacketWuWeiDisguise::new,
                PacketWuWeiDisguise::handle);
        // 猸?鏃犱负杞彉锛氬彲鎿嶆帶鍗曚綅锛堝個鍎℃搷鏈殑鍌€鍎?/ 榛戦笩鎿嶆湳鐨勯粦楦燂級"鍘熷湴鎹㈠舰鎬?鐨勫鎴风娓叉煋鍚屾
        packets.toClient(PacketMobDisguise.class,
                PacketMobDisguise::toBytes,
                PacketMobDisguise::new,
                PacketMobDisguise::handle);
        packets.toClient(PacketDropWardenBars.class,
                PacketDropWardenBars::toBytes,
                PacketDropWardenBars::new,
                PacketDropWardenBars::handle);
        packets.toClient(PacketMomoOpen.class,
                PacketMomoOpen::toBytes,
                PacketMomoOpen::new,
                PacketMomoOpen::handle);
        packets.toClient(PacketMomoHireState.class,
                PacketMomoHireState::toBytes,
                PacketMomoHireState::new,
                PacketMomoHireState::handle);
        packets.toClient(PacketProjectionStun.class,
                PacketProjectionStun::toBytes,
                PacketProjectionStun::new,
                PacketProjectionStun::handle);
        packets.toClient(PacketOpenConstructScreen.class,
                PacketOpenConstructScreen::toBytes,
                PacketOpenConstructScreen::new,
                PacketOpenConstructScreen::handle);
        packets.toClient(PacketSyncForge.class,
                PacketSyncForge::toBytes,
                PacketSyncForge::new,
                PacketSyncForge::handle);
        packets.toClient(PacketOpenCursedSpeechScreen.class,
                PacketOpenCursedSpeechScreen::toBytes,
                PacketOpenCursedSpeechScreen::new,
                PacketOpenCursedSpeechScreen::handle);
        packets.toClient(PacketSyncCursedChant.class,
                PacketSyncCursedChant::toBytes,
                PacketSyncCursedChant::new,
                PacketSyncCursedChant::handle);

        // §660 伟大白色空间：C2S 确认开门 / S2C 打开「选维度 + 填坐标」界面
        packets.toServer(PacketCreatePortal.class,
                PacketCreatePortal::toBytes,
                PacketCreatePortal::new,
                PacketCreatePortal::handle);
        packets.toClient(PacketOpenDimensionPassScreen.class,
                PacketOpenDimensionPassScreen::toBytes,
                PacketOpenDimensionPassScreen::new,
                PacketOpenDimensionPassScreen::handle);
        // ⭐ §1135 长短刃「交替挥动 —— 副手那一挥」：⚠ 物品 NBT 大约每秒才同步一次 ✗
        //   ⇒ 改用**只发给本人**的 S2C 空包 ✓（收包即播左臂 ✓ 零延迟 ✓）
        packets.toClient(PacketSwingOffhand.class,
                PacketSwingOffhand::toBytes,
                PacketSwingOffhand::new,
                PacketSwingOffhand::handle);
        // ⭐ §1166 突刺残影：服务端每 2 tick 广播位置＋朝向（位置＋朝向 ✗ 客户端据此画残影 ✓）
        packets.toClient(PacketThrustGhost.class,
                PacketThrustGhost::toBytes,
                PacketThrustGhost::new,
                PacketThrustGhost::handle);
        packets.toClient(PacketPortableRecipe.class,
                PacketPortableRecipe::toBytes,
                PacketPortableRecipe::new,
                PacketPortableRecipe::handle);   // TNL831
        packets.toClient(PacketStarfallHit.class, PacketStarfallHit::encode, PacketStarfallHit::new, PacketStarfallHit::handle);   // TNL879
        packets.toServer(PacketStarfallShoot.class, PacketStarfallShoot::encode, PacketStarfallShoot::new, PacketStarfallShoot::handle);   // TNL891
        packets.toClient(PacketKtuluShieldFlash.class, PacketKtuluShieldFlash::encode, PacketKtuluShieldFlash::new, PacketKtuluShieldFlash::handle);   // TNL907
        packets.toClient(PacketStuckArrow.class, PacketStuckArrow::encode, PacketStuckArrow::new, PacketStuckArrow::handle);   // TNL927
        packets.toServer(PacketPullArrow.class, PacketPullArrow::encode, PacketPullArrow::new, PacketPullArrow::handle);   // TNL927

        packets.toServer(SoulBodyModifier.Swing.class,
                SoulBodyModifier.Swing::encode,
                SoulBodyModifier.Swing::new,
                SoulBodyModifier.Swing::handle);
        packets.toServer(DreadsteelHandler.EmptySwing.class,
                DreadsteelHandler.EmptySwing::encode,
                DreadsteelHandler.EmptySwing::new,
                DreadsteelHandler.EmptySwing::handle);

        packets.toClient(AstralProjection.Sync.class,
                AstralProjection.Sync::encode,
                AstralProjection.Sync::new,
                AstralProjection.Sync::handle);

        packets.toClient(SandSeaHunterModifier.Sync.class,
                SandSeaHunterModifier.Sync::encode,
                SandSeaHunterModifier.Sync::new,
                SandSeaHunterModifier.Sync::handle);

        packets.toClient(WitherGazeModifier.Sync.class,
                WitherGazeModifier.Sync::encode,
                WitherGazeModifier.Sync::new,
                WitherGazeModifier.Sync::handle);

        packets.toClient(PacketMomoBossMusic.class,
                PacketMomoBossMusic::encode,
                PacketMomoBossMusic::new,
                PacketMomoBossMusic::handle);

        packets.toClient(PixieTreasureModifier.Glow.class,
                PixieTreasureModifier.Glow::encode,
                PixieTreasureModifier.Glow::new,
                PixieTreasureModifier.Glow::handle);

        packets.toServer(PacketWhipLash.class,
                PacketWhipLash::encode,
                PacketWhipLash::new,
                PacketWhipLash::handle);

        packets.toClient(FlyingSwordUnlock.Sync.class,
                FlyingSwordUnlock.Sync::encode,
                FlyingSwordUnlock.Sync::new,
                FlyingSwordUnlock.Sync::handle);

        packets.toClient(DragonTameVisual.class,
                DragonTameVisual::encode,
                DragonTameVisual::new,
                DragonTameVisual::handle);

        packets.toClient(DragonCards.Open.class,
                DragonCards.Open::encode, DragonCards.Open::new, DragonCards.Open::handle);
        packets.toServer(DragonCards.Release.class,
                DragonCards.Release::encode, DragonCards.Release::new, DragonCards.Release::handle);

        packets.toClient(DragonCards.PitView.class,
                DragonCards.PitView::encode, DragonCards.PitView::new, DragonCards.PitView::handle);
        packets.toServer(DragonCards.StartPit.class,
                DragonCards.StartPit::encode, DragonCards.StartPit::new, DragonCards.StartPit::handle);

        packets.toServer(DragonViltrum.Use.class,
                DragonViltrum.Use::encode,
                DragonViltrum.Use::new,
                DragonViltrum.Use::handle);

        packets.toServer(DragonWar.Begin.class, DragonWar.Begin::encode, DragonWar.Begin::new, DragonWar.Begin::handle);
        packets.toServer(DragonWar.Command.class, DragonWar.Command::encode, DragonWar.Command::new, DragonWar.Command::handle);
        packets.toClient(DragonWar.View.class, DragonWar.View::encode, DragonWar.View::new, DragonWar.View::handle);

        packets.toClient(DragonWar.SpellMenu.class,
                DragonWar.SpellMenu::encode,
                DragonWar.SpellMenu::new,
                DragonWar.SpellMenu::handle);
        packets.toClient(DragonStaffAction.class,
                DragonStaffAction::encode,
                DragonStaffAction::new,
                DragonStaffAction::handle);
        packets.toClient(DragonManualStudyView.class,
                DragonManualStudyView::encode,
                DragonManualStudyView::new,
                DragonManualStudyView::handle);
        packets.toServer(DragonCards.Rename.class,
                DragonCards.Rename::encode,
                DragonCards.Rename::new,
                DragonCards.Rename::handle);
        packets.toClient(CultivationManualStudyView.class,
                CultivationManualStudyView::encode,
                CultivationManualStudyView::new,
                CultivationManualStudyView::handle);
        packets.toServer(FlyingSwordFlightPackets.Request.class,
                FlyingSwordFlightPackets.Request::encode,
                FlyingSwordFlightPackets.Request::new,
                FlyingSwordFlightPackets.Request::handle);
        packets.toClient(FlyingSwordFlightPackets.View.class,
                FlyingSwordFlightPackets.View::encode,
                FlyingSwordFlightPackets.View::new,
                FlyingSwordFlightPackets.View::handle);
        packets.toClient(FlyingSwordMeleeView.class,
                FlyingSwordMeleeView::encode,
                FlyingSwordMeleeView::new,
                FlyingSwordMeleeView::handle);
        packets.toClient(FlyingSwordGuardView.class,
                FlyingSwordGuardView::encode,
                FlyingSwordGuardView::new,
                FlyingSwordGuardView::handle);
        packets.toServer(PacketSpearLunge.class,
                PacketSpearLunge::encode,
                PacketSpearLunge::new,
                PacketSpearLunge::handle);
        packets.toClient(PacketSpearHitFeedback.class,
                PacketSpearHitFeedback::encode,
                PacketSpearHitFeedback::new,
                PacketSpearHitFeedback::handle);
        packets.toClient(PacketStarwellIntro.class,
                PacketStarwellIntro::encode,
                PacketStarwellIntro::new,
                PacketStarwellIntro::handle);
        packets.toClient(PacketPortableTank.class,
                PacketPortableTank::encode,
                PacketPortableTank::new,
                PacketPortableTank::handle);
        packets.toClient(PacketMeltingHell.class,
                PacketMeltingHell::encode,
                PacketMeltingHell::new,
                PacketMeltingHell::handle);
        packets.toServer(SlimeTrapStruggle.class,
                SlimeTrapStruggle::encode,
                SlimeTrapStruggle::new,
                SlimeTrapStruggle::handle);
        packets.toClient(ClayTauntFeedback.class,
                ClayTauntFeedback::encode,
                ClayTauntFeedback::new,
                ClayTauntFeedback::handle);
        packets.toClient(PacketArtificeLearningConfig.class,
                PacketArtificeLearningConfig::encode,
                PacketArtificeLearningConfig::new,
                PacketArtificeLearningConfig::handle);
        packets.toClient(PacketArtificeWard.class,
                PacketArtificeWard::encode,
                PacketArtificeWard::new,
                PacketArtificeWard::handle);
        packets.toServer(SlimeCannonLaunch.class,
                SlimeCannonLaunch::encode,
                SlimeCannonLaunch::new,
                SlimeCannonLaunch::handle);
    }
}
