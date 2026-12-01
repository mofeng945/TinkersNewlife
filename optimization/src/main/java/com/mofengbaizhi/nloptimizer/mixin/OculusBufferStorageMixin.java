package com.mofengbaizhi.nloptimizer.mixin;

import com.mofengbaizhi.nloptimizer.OculusBufferStorage;
import com.mojang.blaze3d.vertex.BufferBuilder;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = BufferBuilder.class, remap = false)
abstract class OculusBufferStorageMixin implements OculusBufferStorage {
    @Shadow(aliases = "f_85648_") private ByteBuffer buffer;
    @Shadow(aliases = "f_231156_") private int renderedBufferCount;

    @Override
    public void nloptimizer$releaseStorage() {
        if (((BufferBuilder) (Object) this).building() || renderedBufferCount != 0 || buffer == null) return;
        ByteBuffer storage = buffer;
        buffer = null;
        long address = MemoryUtil.memAddress0(storage);
        if (address == 0) return;
        MemoryUtil.getAllocator(false).free(address);
        org.apache.logging.log4j.LogManager.getLogger("nloptimizer.buffer").debug(
                "Released Oculus fullscreen quad staging storage ({} bytes)", storage.capacity());
    }
}
