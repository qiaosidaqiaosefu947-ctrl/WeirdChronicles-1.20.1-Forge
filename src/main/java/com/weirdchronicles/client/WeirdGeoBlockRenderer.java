package com.weirdchronicles.client;

import com.weirdchronicles.block.WeirdGeoBlock;
import com.weirdchronicles.block.WeirdGeoBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * GeckoLib 4 renderer for all 54 complex 3D blocks (statues, altars, lanterns, oversized props).
 */
public class WeirdGeoBlockRenderer extends GeoBlockRenderer<WeirdGeoBlockEntity> {
    public WeirdGeoBlockRenderer(BlockEntityRendererProvider.Context context) {
        super(new WeirdGeoBlockModel());
    }

    @Override
    protected Direction getFacing(WeirdGeoBlockEntity block) {
        BlockState state = block.getBlockState();
        if (state.hasProperty(WeirdGeoBlock.FACING)) {
            return state.getValue(WeirdGeoBlock.FACING);
        }
        return Direction.NORTH;
    }

    @Override
    public RenderType getRenderType(WeirdGeoBlockEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override
    public boolean shouldRenderOffScreen(WeirdGeoBlockEntity blockEntity) {
        // Large statues and boss altars extend well beyond a single 1x1x1 block cell.
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
