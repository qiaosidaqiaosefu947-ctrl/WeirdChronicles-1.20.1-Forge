package com.weirdchronicles.client.renderer;

import com.weirdchronicles.item.WeirdGeoArmorItem;
import net.minecraft.world.entity.EquipmentSlot;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

public class WeirdGeoArmorRenderer extends GeoArmorRenderer<WeirdGeoArmorItem> {
    public WeirdGeoArmorRenderer() {
        super(new WeirdGeoArmorModel());
    }

    @Override
    protected void applyBoneVisibilityBySlot(EquipmentSlot currentSlot) {
        setAllVisible(false);
        switch (currentSlot) {
            case HEAD -> setBoneVisible(this.head, true);
            case CHEST -> {
                setBoneVisible(this.body, true);
                setBoneVisible(this.rightArm, true);
                setBoneVisible(this.leftArm, true);
            }
            case LEGS -> {
                // Bedrock leggings include waist/belt/tasset cubes inside armorBody
                setBoneVisible(this.body, true);
                setBoneVisible(this.rightLeg, true);
                setBoneVisible(this.leftLeg, true);
            }
            case FEET -> {
                setBoneVisible(this.rightBoot, true);
                setBoneVisible(this.leftBoot, true);
            }
            default -> {}
        }
    }
}
