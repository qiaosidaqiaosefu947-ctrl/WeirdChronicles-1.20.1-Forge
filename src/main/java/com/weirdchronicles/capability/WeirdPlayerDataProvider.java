package com.weirdchronicles.capability;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class WeirdPlayerDataProvider implements ICapabilityProvider, INBTSerializable<CompoundTag> {
    public static final Capability<WeirdPlayerData> PLAYER_DATA = CapabilityManager.get(new CapabilityToken<>() {});

    private WeirdPlayerData data = null;
    private final LazyOptional<WeirdPlayerData> optional = LazyOptional.of(this::createData);

    private WeirdPlayerData createData() {
        if (data == null) {
            data = new WeirdPlayerData();
        }
        return data;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        return cap == PLAYER_DATA ? optional.cast() : LazyOptional.empty();
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        createData().saveNBT(tag);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        createData().loadNBT(nbt);
    }
}
