import json
import os
import re
import zipfile
from pathlib import Path

BASE = Path("/working_dir/c_21ea969abea0a864/artifacts/file_generation/ttl=63d/intermediate/WeirdChronicles-1.20.1-Forge-Port")
ORIG_ZIP = Path("/working_dir/c_21ea969abea0a864/user_uploaded_files/ttl=63d/user_uploaded/怪异录_全解密.zip")

def write_text(rel_path: str, content: str):
    p = BASE / rel_path
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(content, encoding="utf-8")
    print(f"WROTE {rel_path}")

# 1. Fix OverworldFeatureService.java exact block IDs
ofs_path = BASE / "src/main/java/com/weirdchronicles/dimension/OverworldFeatureService.java"
ofs = ofs_path.read_text(encoding="utf-8")
replacements = [
    ('new ResourceLocation(WeirdChroniclesMod.MOD_ID, "berry")',
     'new ResourceLocation(WeirdChroniclesMod.MOD_ID, "weird_chronicles_berry")'),
    ('new ResourceLocation(WeirdChroniclesMod.MOD_ID, "gravel")',
     'new ResourceLocation(WeirdChroniclesMod.MOD_ID, "weird_chronicles_gravel")'),
    ('placeOreVein(sl, rand, "cinnabar_ore", baseX, baseZ, 4, 96, 4);',
     'placeOreVein(sl, rand, "weird_chronicles_cinnabar_ore", baseX, baseZ, 4, 96, 4);'),
    ('placeOreVein(sl, rand, "tungsten_steel_ore", baseX, baseZ, -16, 56, 3);',
     'placeOreVein(sl, rand, "weird_chronicles_tungsten_steel_ore", baseX, baseZ, -16, 56, 3);'),
    ('placeOreVein(sl, rand, "jade_ore", baseX, baseZ, -48, 16, 2);',
     'placeOreVein(sl, rand, "weird_chronicles_jade_ore", baseX, baseZ, -48, 16, 2);\n'
     '            placeOreVein(sl, rand, "weird_chronicles_black_iron_ore", baseX, baseZ, -48, 24, 2);\n'
     '            placeOreVein(sl, rand, "weird_chronicles_blood_jade_ore", baseX, baseZ, -48, 16, 2);'),
]
for old, new in replacements:
    assert old in ofs, f"Missing expected snippet in OverworldFeatureService.java: {old}"
    ofs = ofs.replace(old, new, 1)
ofs_path.write_text(ofs, encoding="utf-8")
print("FIXED OverworldFeatureService.java block IDs")

# 2. Create WeirdBowItem.java and wire all 7 bows in ModItems.java
weird_bow_java = """package com.weirdchronicles.item;

import com.weirdchronicles.config.ConfigManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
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
 * Enforces each bow's dedicated custom arrow (hunter_arrow .. rebirth_arrow)
 * and applies exact [minDamage, maxDamage] scaling by draw charge.
 */
public class WeirdBowItem extends BowItem {
    public WeirdBowItem(Properties properties) {
        super(properties);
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

        boolean infinite = player.getAbilities().instabuild
                || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.INFINITY_ARROWS, bowStack) > 0;
        ItemStack ammoStack = player.getProjectile(bowStack);

        int charge = this.getUseDuration(bowStack) - timeLeft;
        charge = ForgeEventFactory.onArrowLoose(bowStack, level, player, charge, !ammoStack.isEmpty() || infinite);
        if (charge < 0) return;

        if (ammoStack.isEmpty() && !infinite) return;

        float power = getPowerForTime(charge);
        if (power < 0.1F) return;

        ConfigManager.BowDef def = getBowDef();
        double minDmg = def != null ? def.minDamage() : 2.0;
        double maxDmg = def != null ? def.maxDamage() : 7.0;
        double scaledDamage = minDmg + (maxDmg - minDmg) * Math.min(1.0, power);

        if (!level.isClientSide) {
            Arrow arrow = new Arrow(level, player);
            arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, power * 3.0F, 1.0F);
            if (power >= 1.0F) {
                arrow.setCritArrow(true);
            }
            // Convert configured damage to AbstractArrow baseDamage (vanilla multiplies by velocity ~3.0)
            double velocityScale = Math.max(0.5, power * 3.0);
            arrow.setBaseDamage(scaledDamage / velocityScale);

            int powerLvl = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.POWER_ARROWS, bowStack);
            if (powerLvl > 0) {
                arrow.setBaseDamage(arrow.getBaseDamage() + (double) powerLvl * 0.5 + 0.5);
            }
            int punchLvl = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.PUNCH_ARROWS, bowStack);
            if (punchLvl > 0) {
                arrow.setKnockback(punchLvl);
            }
            if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.FLAMING_ARROWS, bowStack) > 0) {
                arrow.setSecondsOnFire(100);
            }

            bowStack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(player.getUsedItemHand()));
            if (infinite || player.getAbilities().instabuild) {
                arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            }
            level.addFreshEntity(arrow);
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0F,
                1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + power * 0.5F);

        if (!infinite && !ammoStack.isEmpty()) {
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
"""
write_text("src/main/java/com/weirdchronicles/item/WeirdBowItem.java", weird_bow_java)

mi_path = BASE / "src/main/java/com/weirdchronicles/registry/ModItems.java"
mi = mi_path.read_text(encoding="utf-8")
if "import com.weirdchronicles.item.WeirdBowItem;" not in mi:
    mi = mi.replace("import net.minecraft.world.item.BowItem;",
                    "import com.weirdchronicles.item.WeirdBowItem;\nimport net.minecraft.world.item.BowItem;", 1)
bow_count = mi.count("new BowItem(")
assert bow_count == 7, f"Expected 7 new BowItem( occurrences, found {bow_count}"
mi = mi.replace("new BowItem(", "new WeirdBowItem(")
mi_path.write_text(mi, encoding="utf-8")
print("WIRED all 7 bows to WeirdBowItem in ModItems.java")

# 3. Dedicated-server safe SyncPlayerDataPacket + ClientPacketHandler + Quest HUD sync
client_hud_java = """package com.weirdchronicles.client;

import com.weirdchronicles.config.ConfigManager;

/**
 * Client-side mirror of player progression synced via SyncPlayerDataPacket.
 */
public final class ClientHudState {
    public static int rankTier = 0;
    public static int rankLevel = 1;
    public static int rankExp = 0;
    public static int copper = 0;
    public static int silver = 0;
    public static int gold = 0;
    public static int shieldNow = 0;
    public static int shieldMax = 0;
    public static String activeQuestId = "";
    public static String activeQuestTitle = "暂无进行中的主线任务";
    public static String activeQuestDesc = "";

    private ClientHudState() {}

    public static String getRankTitle() {
        if (ConfigManager.RANKS.isEmpty()) return "侠阶";
        int idx = Math.max(0, Math.min(rankTier, ConfigManager.RANKS.size() - 1));
        return ConfigManager.RANKS.get(idx).title();
    }
}
"""
write_text("src/main/java/com/weirdchronicles/client/ClientHudState.java", client_hud_java)

client_pkt_handler_java = """package com.weirdchronicles.client;

import com.weirdchronicles.network.SyncPlayerDataPacket;

/**
 * Client-only packet handler kept in com.weirdchronicles.client to prevent
 * dedicated servers from loading client classes when registering network packets.
 */
public final class ClientPacketHandler {
    private ClientPacketHandler() {}

    public static void handleSyncPlayerData(SyncPlayerDataPacket pkt) {
        ClientHudState.rankTier = pkt.rankTier;
        ClientHudState.rankLevel = pkt.rankLevel;
        ClientHudState.rankExp = pkt.rankExp;
        ClientHudState.copper = pkt.copper;
        ClientHudState.silver = pkt.silver;
        ClientHudState.gold = pkt.gold;
        ClientHudState.shieldNow = pkt.shieldNow;
        ClientHudState.shieldMax = pkt.shieldMax;
        ClientHudState.activeQuestId = pkt.activeQuestId;
        ClientHudState.activeQuestTitle = pkt.activeQuestTitle;
        ClientHudState.activeQuestDesc = pkt.activeQuestDesc;
    }
}
"""
write_text("src/main/java/com/weirdchronicles/client/ClientPacketHandler.java", client_pkt_handler_java)

sync_pkt_java = """package com.weirdchronicles.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SyncPlayerDataPacket {
    public final int rankTier;
    public final int rankLevel;
    public final int rankExp;
    public final int copper;
    public final int silver;
    public final int gold;
    public final int shieldNow;
    public final int shieldMax;
    public final String activeQuestId;
    public final String activeQuestTitle;
    public final String activeQuestDesc;

    public SyncPlayerDataPacket(int rankTier, int rankLevel, int rankExp,
                                int copper, int silver, int gold,
                                int shieldNow, int shieldMax,
                                String activeQuestId, String activeQuestTitle, String activeQuestDesc) {
        this.rankTier = rankTier;
        this.rankLevel = rankLevel;
        this.rankExp = rankExp;
        this.copper = copper;
        this.silver = silver;
        this.gold = gold;
        this.shieldNow = shieldNow;
        this.shieldMax = shieldMax;
        this.activeQuestId = activeQuestId == null ? "" : activeQuestId;
        this.activeQuestTitle = activeQuestTitle == null ? "" : activeQuestTitle;
        this.activeQuestDesc = activeQuestDesc == null ? "" : activeQuestDesc;
    }

    public SyncPlayerDataPacket(FriendlyByteBuf buf) {
        this.rankTier = buf.readInt();
        this.rankLevel = buf.readInt();
        this.rankExp = buf.readInt();
        this.copper = buf.readInt();
        this.silver = buf.readInt();
        this.gold = buf.readInt();
        this.shieldNow = buf.readInt();
        this.shieldMax = buf.readInt();
        this.activeQuestId = buf.readUtf(64);
        this.activeQuestTitle = buf.readUtf(128);
        this.activeQuestDesc = buf.readUtf(256);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(rankTier);
        buf.writeInt(rankLevel);
        buf.writeInt(rankExp);
        buf.writeInt(copper);
        buf.writeInt(silver);
        buf.writeInt(gold);
        buf.writeInt(shieldNow);
        buf.writeInt(shieldMax);
        buf.writeUtf(activeQuestId, 64);
        buf.writeUtf(activeQuestTitle, 128);
        buf.writeUtf(activeQuestDesc, 256);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.weirdchronicles.client.ClientPacketHandler.handleSyncPlayerData(this)));
        ctx.get().setPacketHandled(true);
    }
}
"""
write_text("src/main/java/com/weirdchronicles/network/SyncPlayerDataPacket.java", sync_pkt_java)

# Update PlayerAttributeService.java to pass active quest info into SyncPlayerDataPacket
pas_path = BASE / "src/main/java/com/weirdchronicles/service/PlayerAttributeService.java"
pas = pas_path.read_text(encoding="utf-8")
if "import com.weirdchronicles.quest.QuestSavedData;" not in pas:
    pas = pas.replace("import com.weirdchronicles.network.SyncPlayerDataPacket;",
                      "import com.weirdchronicles.network.SyncPlayerDataPacket;\nimport com.weirdchronicles.quest.QuestSavedData;", 1)

old_sync_call = """            // Sync HUD packet to client
            int[] money = data.getMoney();
            ModNetwork.sendToPlayer(new SyncPlayerDataPacket(
                data.getRankTier(), data.getRankLevel(), data.getRankExp(),
                money[0], money[1], money[2],
                (int) data.getCurrentShield(), (int) data.getMaxShield()
            ), player);"""

new_sync_call = """            // Sync HUD & active quest packet to client
            int[] money = data.getMoney();
            String qId = "";
            String qTitle = "暂无进行中的主线任务";
            String qDesc = "";
            if (player.getServer() != null) {
                QuestSavedData qSaved = QuestSavedData.get(player.getServer().overworld());
                for (String active : qSaved.getActiveQuests()) {
                    ConfigManager.QuestDef qDef = ConfigManager.QUESTS.get(active);
                    if (qDef != null) {
                        qId = active;
                        qTitle = qDef.title();
                        qDesc = qDef.content().isEmpty() ? "" : qDef.content().get(0);
                        break;
                    }
                }
            }
            ModNetwork.sendToPlayer(new SyncPlayerDataPacket(
                data.getRankTier(), data.getRankLevel(), data.getRankExp(),
                money[0], money[1], money[2],
                (int) data.getCurrentShield(), (int) data.getMaxShield(),
                qId, qTitle, qDesc
            ), player);"""

assert old_sync_call in pas, "Could not find old_sync_call in PlayerAttributeService.java"
pas = pas.replace(old_sync_call, new_sync_call, 1)
pas_path.write_text(pas, encoding="utf-8")
print("UPDATED PlayerAttributeService.java with active quest sync")

# Update WeirdChroniclesInfoScreen.java to display live quest panel in-GUI
info_screen_path = BASE / "src/main/java/com/weirdchronicles/client/screen/WeirdChroniclesInfoScreen.java"
info_screen = info_screen_path.read_text(encoding="utf-8")
old_render_tail = """        gfx.drawCenteredString(this.font,
            "§e" + ClientHudState.getRankTitle() + " Lv." + ClientHudState.rankLevel +
            " §7| 见闻: §f" + ClientHudState.rankExp +
            " §7| 货币: §6" + ClientHudState.gold + "金 §7" + ClientHudState.silver + "银 §c" + ClientHudState.copper + "铜",
            cx, 34, 0xFFFFFF);
        super.render(gfx, mouseX, mouseY, partialTick);"""

new_render_tail = """        gfx.drawCenteredString(this.font,
            "§e" + ClientHudState.getRankTitle() + " Lv." + ClientHudState.rankLevel +
            " §7| 见闻: §f" + ClientHudState.rankExp +
            " §7| 货币: §6" + ClientHudState.gold + "金 §7" + ClientHudState.silver + "银 §c" + ClientHudState.copper + "铜",
            cx, 34, 0xFFFFFF);
        String questLine = "§b当前主线: §f" + ClientHudState.activeQuestTitle
                + (ClientHudState.activeQuestDesc.isEmpty() ? "" : " §7(" + ClientHudState.activeQuestDesc + ")");
        gfx.drawCenteredString(this.font, questLine, cx, 218, 0xFFFFFF);
        super.render(gfx, mouseX, mouseY, partialTick);"""

assert old_render_tail in info_screen, "Could not find old_render_tail in WeirdChroniclesInfoScreen.java"
info_screen = info_screen.replace(old_render_tail, new_render_tail, 1)
info_screen_path.write_text(info_screen, encoding="utf-8")
print("UPDATED WeirdChroniclesInfoScreen.java with live quest display")

# 4. DemonSealTowerService.java anti-skip floor lock
dst_path = BASE / "src/main/java/com/weirdchronicles/dimension/DemonSealTowerService.java"
dst = dst_path.read_text(encoding="utf-8")
old_join = """        DemonSealTowerData data = DemonSealTowerData.get(player.getServer().overworld());
        int yBase = -18 + floor * 20;"""
new_join = """        DemonSealTowerData data = DemonSealTowerData.get(player.getServer().overworld());
        if (floor > 1 && floor > data.getClearedFloor() + 1) {
            player.sendSystemMessage(Component.literal("§c尚未解锁第 " + floor + " 层，请先通关第 " + (data.getClearedFloor() + 1) + " 层。"));
            return;
        }
        int yBase = -18 + floor * 20;"""
assert old_join in dst, "Could not find old_join in DemonSealTowerService.java"
dst = dst.replace(old_join, new_join, 1)
dst_path.write_text(dst, encoding="utf-8")
print("UPDATED DemonSealTowerService.java with anti-skip floor lock")

# 5. Add all 15 missing zh_cn.json translations
lang_path = BASE / "src/main/resources/assets/weird_chronicles/lang/zh_cn.json"
lang = json.loads(lang_path.read_text(encoding="utf-8"))
missing_zh = {
    "item.weird_chronicles.branches_spawn_egg": "枯枝树妖刷怪蛋",
    "entity.weird_chronicles.branches": "枯枝树妖",
    "entity.weird_chronicles.chain_knockback_roar": "锁链震波",
    "entity.weird_chronicles.common_projectile": "灵力弹体",
    "entity.weird_chronicles.disaster_fox_sword_effect": "灾狐剑气",
    "entity.weird_chronicles.drought_demon_skill": "旱魃烈焰",
    "entity.weird_chronicles.evil_sworder_knockback_roar": "邪剑震波",
    "entity.weird_chronicles.evil_sworder_sword": "邪剑飞刃",
    "entity.weird_chronicles.knockback_roar": "震退咆哮",
    "entity.weird_chronicles.nianshow_jn": "年兽爆裂波",
    "entity.weird_chronicles.sword_soul_knockback_roar": "剑魂震波",
    "entity.weird_chronicles.sword_sparrow_effect": "剑雀剑气",
    "entity.weird_chronicles.sworder_effect": "剑魔剑气",
    "entity.weird_chronicles.sworder_knockback_roar": "剑魔震波",
    "entity.weird_chronicles.soul_fire": "幽魂鬼火",
}
added_lang = 0
for k, v in missing_zh.items():
    if k not in lang:
        lang[k] = v
        added_lang += 1
lang_path.write_text(json.dumps(lang, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print(f"ADDED {added_lang} missing zh_cn.json translations (total={len(lang)})")

# 6A. Parse all 41 original particle JSONs -> WeirdParticleEffects.java
particle_defs = []
with zipfile.ZipFile(ORIG_ZIP) as zf:
    pfiles = sorted(n for n in zf.namelist() if "/particles/" in n and n.endswith(".json"))
    for pf in pfiles:
        raw = zf.read(pf).decode("utf-8", errors="ignore")
        clean = re.sub(r'//.*', '', raw)
        clean = re.sub(r',\s*([}\]])', r'\1', clean)
        stem = Path(pf).stem
        pid = f"weird_chronicles:{stem}"
        r, g, b, scale = 0.85, 0.85, 0.95, 1.0
        secondary = "ENCHANT"
        try:
            obj = json.loads(clean)
            eff = obj.get("particle_effect", {})
            desc = eff.get("description", {})
            if isinstance(desc.get("identifier"), str) and desc["identifier"]:
                pid = desc["identifier"]
            comps = eff.get("components", {})
            tint = comps.get("minecraft:particle_appearance_tinting", {}).get("color")
            if isinstance(tint, list) and len(tint) >= 3:
                try:
                    vals = [float(x) for x in tint[:3]]
                    if max(vals) > 1.0:
                        vals = [v / 255.0 for v in vals]
                    r, g, b = [max(0.0, min(1.0, v)) for v in vals]
                except Exception:
                    pass
            elif isinstance(tint, str) and tint.startswith("#") and len(tint) >= 7:
                hx = tint.lstrip("#")
                if len(hx) == 8:
                    hx = hx[2:]
                r = int(hx[0:2], 16) / 255.0
                g = int(hx[2:4], 16) / 255.0
                b = int(hx[4:6], 16) / 255.0
        except Exception:
            pass
        low = stem.lower()
        if any(k in low for k in ["fire", "flame", "huo", "hong", "chi", "red", "hanba"]):
            if (r, g, b) == (0.85, 0.85, 0.95):
                r, g, b = 0.95, 0.28, 0.12
            secondary = "FLAME"
        elif any(k in low for k in ["soul", "gui", "you", "lan", "qing", "blue", "jian"]):
            if (r, g, b) == (0.85, 0.85, 0.95):
                r, g, b = 0.25, 0.85, 0.95
            secondary = "SOUL_FIRE_FLAME"
        elif any(k in low for k in ["du", "poison", "lv", "green", "miasma"]):
            if (r, g, b) == (0.85, 0.85, 0.95):
                r, g, b = 0.28, 0.82, 0.25
            secondary = "SNEEZE"
        elif any(k in low for k in ["jin", "gold", "huang", "yellow"]):
            if (r, g, b) == (0.85, 0.85, 0.95):
                r, g, b = 0.98, 0.82, 0.22
            secondary = "CRIT"
        elif any(k in low for k in ["hei", "dark", "black", "chain", "mo", "evil"]):
            if (r, g, b) == (0.85, 0.85, 0.95):
                r, g, b = 0.22, 0.08, 0.28
            secondary = "SMOKE"
        elif any(k in low for k in ["tao", "pink", "fen", "peach"]):
            if (r, g, b) == (0.85, 0.85, 0.95):
                r, g, b = 1.0, 0.62, 0.72
            secondary = "CHERRY_LEAVES"
        particle_defs.append((pid, stem, r, g, b, scale, secondary))

assert len(particle_defs) == 41, f"Expected 41 original particles, got {len(particle_defs)}"

entries_code = []
for pid, stem, r, g, b, scale, sec in particle_defs:
    entries_code.append(
        f'        register("{pid}", "{stem}", {r:.3f}f, {g:.3f}f, {b:.3f}f, {scale:.2f}f, ParticleTypes.{sec});'
    )

particle_java = f"""package com.weirdchronicles.effect;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3f;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Color-matched Java 1.20.1 native particle registry covering all 41 original
 * Bedrock RP particles/weird_chronicles/*.json effects.
 */
public final class WeirdParticleEffects {{
    public record ParticleProfile(String id, float r, float g, float b, float scale, ParticleOptions secondary) {{}}

    private static final Map<String, ParticleProfile> PROFILES = new LinkedHashMap<>();

    static {{
{chr(10).join(entries_code)}
    }}

    private WeirdParticleEffects() {{}}

    private static void register(String fullId, String shortName, float r, float g, float b, float scale, ParticleOptions secondary) {{
        ParticleProfile profile = new ParticleProfile(fullId, r, g, b, scale, secondary);
        PROFILES.put(fullId, profile);
        PROFILES.put(shortName, profile);
    }}

    public static Map<String, ParticleProfile> getAllProfiles() {{
        return Collections.unmodifiableMap(PROFILES);
    }}

    public static void spawn(ServerLevel level, String particleId, double x, double y, double z, int count, double spread) {{
        ParticleProfile p = PROFILES.get(particleId);
        if (p == null) {{
            level.sendParticles(ParticleTypes.ENCHANT, x, y, z, Math.max(1, count), spread, spread, spread, 0.05);
            return;
        }}
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(p.r(), p.g(), p.b()), p.scale());
        level.sendParticles(dust, x, y, z, Math.max(1, count), spread, spread, spread, 0.02);
        int secCount = Math.max(1, count / 3);
        level.sendParticles(p.secondary(), x, y, z, secCount, spread * 0.7, spread * 0.7, spread * 0.7, 0.03);
    }}
}}
"""
write_text("src/main/java/com/weirdchronicles/effect/WeirdParticleEffects.java", particle_java)

# 6B. Parse original biomes_client.json fog colors for all 10 NetEase dimensions -> DimensionClientEffects.java
dim_id_map = {
    "168704030": "BOAR_FOREST",
    "169126609": "JINGYANG_RIDGE",
    "1551336042": "PEACH_ISLAND",
    "174387273": "SWORD_TOMB",
    "182807940": "DEMON_SEAL",
    "696058471": "GHOSTFIRE_FOREST",
    "303327100": "SILENT_PLAIN",
    "154185337": "FENGDU_RUINS",
    "1238166703": "NAIHE_BRIDGE",
    "382184126": "UNDERWORLD",
}
dim_fog_hex = {}
with zipfile.ZipFile(ORIG_ZIP) as zf:
    bc_raw = zf.read("decrypted_packs/resource_packs/4643682169380159866_resource_packs_WeirdChroniclesRes/biomes_client.json").decode("utf-8", errors="ignore")
    bc_clean = re.sub(r'//.*', '', bc_raw)
    bc_clean = re.sub(r',\s*([}\]])', r'\1', bc_clean)
    bc = json.loads(bc_clean).get("biomes", {})
    for bk, bv in bc.items():
        m = re.match(r"dm(\d+)_", bk)
        if m and m.group(1) in dim_id_map and m.group(1) not in dim_fog_hex:
            hx = bv.get("water_fog_color", "#667788")
            dim_fog_hex[m.group(1)] = hx

dim_entries = []
for netease_id, field_name in dim_id_map.items():
    hx = dim_fog_hex.get(netease_id, "#445566").lstrip("#")
    r = int(hx[0:2], 16) / 255.0
    g = int(hx[2:4], 16) / 255.0
    b = int(hx[4:6], 16) / 255.0
    # Slightly darker atmospheric fog density for Tier 2 underworld dimensions
    near_mul = 0.55 if field_name in {"GHOSTFIRE_FOREST", "FENGDU_RUINS", "NAIHE_BRIDGE", "UNDERWORLD", "DEMON_SEAL"} else 0.78
    dim_entries.append(
        f"        FOG_PROFILES.put(ModDimensions.{field_name}, new FogProfile({r:.3f}f, {g:.3f}f, {b:.3f}f, {near_mul:.2f}f)); // dm{netease_id} #{hx}"
    )

dim_client_java = f"""package com.weirdchronicles.client;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.registry.ModDimensions;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * Client-side atmospheric fog color and distance rendering for all 10 custom
 * WeirdChronicles dimensions, ported from original biomes_client.json palettes.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID, value = Dist.CLIENT)
public final class DimensionClientEffects {{
    public record FogProfile(float r, float g, float b, float distanceScale) {{}}

    private static final Map<ResourceKey<Level>, FogProfile> FOG_PROFILES = new HashMap<>();

    static {{
{chr(10).join(dim_entries)}
    }}

    private DimensionClientEffects() {{}}

    @SubscribeEvent
    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {{
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        FogProfile profile = FOG_PROFILES.get(mc.level.dimension());
        if (profile == null) return;
        // Blend 55% dimension palette with 45% sky ambient so day/night shifts remain readable
        event.setRed(event.getRed() * 0.45f + profile.r() * 0.55f);
        event.setGreen(event.getGreen() * 0.45f + profile.g() * 0.55f);
        event.setBlue(event.getBlue() * 0.45f + profile.b() * 0.55f);
    }}

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {{
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        FogProfile profile = FOG_PROFILES.get(mc.level.dimension());
        if (profile == null) return;
        event.scaleNearPlaneDistance(profile.distanceScale());
        event.scaleFarPlaneDistance(profile.distanceScale());
        event.setCanceled(true);
    }}
}}
"""
write_text("src/main/java/com/weirdchronicles/client/DimensionClientEffects.java", dim_client_java)

# 7. Add gradle/wrapper/gradle-wrapper.properties
wrapper_props = """distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\\://services.gradle.org/distributions/gradle-8.5-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
"""
write_text("gradle/wrapper/gradle-wrapper.properties", wrapper_props)

print("M13 ALL FIXES APPLIED SUCCESSFULLY")
