package com.mofengbaizhi.tinkersnewlife.integration.twilightforest;

import com.mofengbaizhi.starall_lib.api.util.LockedRandomSource;

public final class SynchronizedRandomSource extends LockedRandomSource {

    public SynchronizedRandomSource(net.minecraft.util.RandomSource delegate) {
        super(delegate);
    }
}
