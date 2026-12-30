package com.weirdchronicles.item;

import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.entity.WeirdProjectileEntity;
import com.weirdchronicles.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * Custom bow implementation backed by data/weird_chronicles/config/bow_config.json.
 * Strict Bedrock parity:
 * - Infinite durability (original 7 bows have no max_damage and never break).
 * - Requires dedicated custom arrow in survival (no Infinity enchantment bypass).
 * - Spawns ModEntities.COMMON_ARROW (WeirdProjectileEntity rendered with 3D common_arrow.geo.json + 7 arrow textures).
 * - No vanilla setCritArrow(true) random 0-50% bonus crit; uses exact Bedrock draw curve.
 */
public class WeirdBowItem extends BowItem {
    public WeirdBowItem(Properties properties) {
        super(properties.durability(0));
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return false;
    }

    @Nullable
    private ConfigManager.BowDef getBowDef() {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(this);
        if (key == null) return null;
        return ConfigManager.BOWS.get(key.toString());
    }

    @Nullable
    private Item getConfiguredAmmoItem() {
        ConfigManager.BowDef def = getBowDef();
        if (def == null || def.ammoId() == null || def.ammoId().isEmpty()) return null;
        ResourceLocation ammoLoc = ResourceLocation.tryParse(def.ammoId());
        if (ammoLoc == null) return null;
        return ForgeRegistries.ITEMS.getValue(ammoLoc);
    }

    @Override
    public Predicate<ItemStack> getAllSupportedProjectiles() {
        Item ammo = getConfiguredAmmoItem();
        if (ammo != null) {
            return stack -> stack.is(ammo);
        }
        return ARROW_ONLY;
    }

    @Override
    public void releaseUsing(ItemStack bowStack, Level level, LivingEntity living, int timeLeft) {
        if (!(living instanceof Player player)) return;

        boolean creative = player.getAbilities().instabuild;
        ItemStack ammoStack = player.getProjectile(bowStack);

        int charge = this.getUseDuration(bowStack) - timeLeft;
        charge = ForgeEventFactory.onArrowLoose(bowStack, level, player, charge, !ammoStack.isEmpty() || creative);
        if (charge < 0) return;
        if (ammoStack.isEmpty() && !creative) return;

        double heldSec = charge / 20.0;
        if (heldSec < 0.1) return;
        double progress = Math.max(0.15, Math.min(1.0, (heldSec * heldSec + heldSec * 3.0) / 4.0));

        ConfigManager.BowDef def = getBowDef();
        double minDmg = def != null ? def.minDamage() : 2.0;
        double maxDmg = def != null ? def.maxDamage() : 7.0;
        double scaledDamage = minDmg + (maxDmg - minDmg) * progress;

        int powerLvl = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.POWER_ARROWS, bowStack);
        if (powerLvl > 0) {
            scaledDamage += powerLvl * 2.5;
        }

        if (!level.isClientSide) {
            WeirdProjectileEntity arrow = ModEntities.COMMON_ARROW.get().create(level);
            if (arrow != null) {
                arrow.setOwner(player);
                arrow.setPos(player.getX(), player.getEyeY() - 0.1, player.getZ());
                ResourceLocation bowKey = ForgeRegistries.ITEMS.getKey(this);
                arrow.configure(bowKey != null ? bowKey.toString() : "weird_chronicles:hunter_bow", (float) scaledDamage);
                if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.FLAMING_ARROWS, bowStack) > 0) {
                    arrow.setSecondsOnFire(100);
                }
                arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, (float) (3.2 * progress), 1.0F);
                level.addFreshEntity(arrow);
            }
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0F,
                1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + (float) progress * 0.5F);

        if (!creative && !ammoStack.isEmpty()) {
            ammoStack.shrink(1);
            if (ammoStack.isEmpty()) {
                player.getInventory().removeItem(ammoStack);
            }
        }
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        ConfigManager.BowDef def = getBowDef();
        if (def != null) {
            tooltip.add(Component.literal("蓄力伤害: " + (int) def.minDamage() + " - " + (int) def.maxDamage())
                    .withStyle(ChatFormatting.GOLD));
            Item ammo = getConfiguredAmmoItem();
            if (ammo != null) {
                tooltip.add(Component.literal("专用箭矢: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.translatable(ammo.getDescriptionId()).withStyle(ChatFormatting.AQUA)));
            }
        }
    }
}
