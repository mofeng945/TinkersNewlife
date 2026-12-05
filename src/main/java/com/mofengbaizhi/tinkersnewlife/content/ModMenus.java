package com.mofengbaizhi.tinkersnewlife.content;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.storage.BagContainer;
import com.mofengbaizhi.tinkersnewlife.content.storage.SilentGloveContainer;
import com.mofengbaizhi.tinkersnewlife.content.storage.SilentGloveHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.network.IContainerFactory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.UUID;

public class ModMenus {

    private static final Logger LOGGER = LoggerFactory.getLogger(ModMenus.class);

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, TinkersNewlife.MOD_ID);

    // ===== 量子背包 =====
    /** 墨默三选项菜单（对话/交易/雇佣 ✓ 用户口径 §455）：data = 实体 id + 好感度 ✓ */
    public static final RegistryObject<MenuType<com.mofengbaizhi.tinkersnewlife.content.menu.MomoMenu>> MOMO_MENU =
            MENUS.register("momo_menu",
                    () -> IForgeMenuType.create(com.mofengbaizhi.tinkersnewlife.content.menu.MomoMenu::new));

    public static final RegistryObject<MenuType<com.mofengbaizhi.tinkersnewlife.content.menu.LivingFurnaceMenu>> LIVING_FURNACE =
            MENUS.register("living_furnace", () -> IForgeMenuType.create(
                    com.mofengbaizhi.tinkersnewlife.content.menu.LivingFurnaceMenu::new));

    public static final RegistryObject<MenuType<com.mofengbaizhi.tinkersnewlife.content.menu.PortableTankMenu>> PORTABLE_TANK =
            MENUS.register("portable_tank", () -> IForgeMenuType.create(
                    com.mofengbaizhi.tinkersnewlife.content.menu.PortableTankMenu::new));

    public static final RegistryObject<MenuType<BagContainer>> BAG_CONTAINER =
            MENUS.register("bag_container",
                    () -> IForgeMenuType.create((windowId, inv, data) -> {
                        UUID uuid = data.readUUID();
                        int level = data.readInt();
                        byte[] bytes = data.readByteArray();
                        CompoundTag tag = readNBT(bytes);
                        if (tag != null) {
                            return new BagContainer(windowId, inv, uuid, level, tag);
                        }
                        return new BagContainer(windowId, inv, uuid, level);
                    })
            );

    // ===== 量子背包 6 级：按数量存放的界面（客户端只收快照 ✓） =====
    public static final RegistryObject<MenuType<com.mofengbaizhi.tinkersnewlife.content.storage.QuantumVaultMenu>> QUANTUM_VAULT =
            MENUS.register("quantum_vault",
                    () -> IForgeMenuType.create((windowId, inv, data) ->
                            new com.mofengbaizhi.tinkersnewlife.content.storage.QuantumVaultMenu(windowId, inv, data.readUUID()))
            );
    // ===== 噤默手套（客户端使用临时 Handler） =====
    public static final RegistryObject<MenuType<SilentGloveContainer>> SILENT_GLOVE_CONTAINER =
            MENUS.register("silent_glove_container",
                    () -> IForgeMenuType.create((windowId, inv, data) -> {
                        UUID vaultUUID = data.readUUID();
                        byte[] bytes = data.readByteArray();

                        CompoundTag tag = readNBT(bytes);

                        // 客户端创建临时 Handler，不缓存、不持久化
                        SilentGloveHandler handler = SilentGloveHandler.createClient(vaultUUID, tag);
                        return new SilentGloveContainer(windowId, inv, vaultUUID, handler);
                    })
            );

    // ===== §558 EE 抽取方块的 GUI（数据 = 方块坐标 ✓） =====
    /**
     * EE 抽取方块的菜单。
     * <p>附加数据只有 <b>一个 {@code BlockPos}</b> ✓ —— 它是 {@code ServerPlayer#openMenu(provider, pos)}
     * 自动写进去的 ✓（不是我们手写的 ✓）⇒ 客户端拿它 {@code level.getBlockEntity(pos)} 就能找回
     * 那个方块实体 ✓（客户端的 BE 数据本来就有同步 ✓ 见 {@code EeExtractorBlockEntity#getUpdatePacket}）✓。
     */
    public static final RegistryObject<MenuType<com.mofengbaizhi.tinkersnewlife.content.menu.EeExtractorMenu>> EE_EXTRACTOR =
            MENUS.register("ee_extractor",
                    () -> IForgeMenuType.create((windowId, inv, data) ->
                            new com.mofengbaizhi.tinkersnewlife.content.menu.EeExtractorMenu(
                                    windowId, inv, data.readBlockPos()))
            );

    /**
     * 从字节数组读取 NBT；失败时记录日志（不再静默吞掉，便于排查数据损坏问题）。
     *
     * @return 读取到的 NBT，或 null（数据为空/损坏）
     */
    private static CompoundTag readNBT(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        try (DataInputStream dis = new DataInputStream(new ByteArrayInputStream(bytes))) {
            return NbtIo.read(dis);
        } catch (IOException e) {
            LOGGER.error("[TinkersNewlife] 读取容器数据 NBT 失败（数据可能损坏）: {}", e.toString());
            return null;
        }
    }
}
