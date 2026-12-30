# 《怪异录》WeirdChronicles — Minecraft 1.20.1 Forge + GeckoLib 4 完整移植工程

本工程已将原版网易/基岩版《怪异录》（v0.3.3，24 个 Python 脚本约 1.2 万行逻辑 + 全量行为包/资源包）重构为清晰、模块化、易维护的 **Minecraft 1.20.1 Forge + GeckoLib 4** 源码工程。

## 架构总览（54 个 Java 类 / 5355 行源码）

- `config/ConfigManager.java`：无损加载从 `modConfig.py` 拆出的 13 张独立 JSON 数据表（境界、30 个任务、10 维度、71 实体、14 灵宠、20 武器、7 弓、33 护甲、49 法宝、25 食物、17 投射物、8 套装、3 石凳）。
- `capability/WeirdPlayerData.java` & `service/PlayerAttributeService.java`：标准 Forge Capability 替代原版全局字典，包含 3 级货币（修掉原版满 200 进位 bug）、5 阶修为体系、3 法宝槽 + 1 灵宠槽、护盾脱战回复、套装加成、二阶维度瘴气判定。
- `combat/`：策略注册表替代原版面条式分派——`ArtifactEffectRegistry`（全法宝被动 + 怪物阶级校验 + 法宝吸收见闻值异变）、`PetSkillRegistry`（12 灵宠技能 + 复用冲撞/剑气抽象）、`ActiveItemAndProjectileService`（17 种符箓投射物、魂符捉魂兽、灭魂符雷击钟馗变真钟馗、灾狐剑气、八卦罗盘、7 种自定义弓）、`CombatCooldowns`（统一冷却与延时调度）、`WorldGameplayEventHandler`（食物回血、红包、景阳冈烈酒召赤虎、击杀见闻值、石凳清理）。
- `entity/` & `entity/ai/`：105 个实体全量注册 + GeckoLib 4 自动渲染，`EntityRankService`（怪物阶级与 5% 烟花召年兽），`BossSkillRegistry` + `BossSkillGoal`（13+ 个 BOSS 独立技能与半血二阶段狂暴）。
- `dimension/`：10 个自定义维度 JSON + 封魔塔 12 层完整挑战系统（`DemonSealTowerData` / `DemonSealTowerService`，含第 10 层八卦心魔随机考验、第 12 层 600 秒限时倒计时、原生结界墙开关）。
- `block/`：117 个方块、BOSS 祭坛召唤（`BossAltarBlock`）、七彩魂灯阵召灾狐、封魔维度防破坏、封魔三件套自动熔炼、法宝增幅台入口。
- `quest/`：世界级 `QuestSavedData` + `QuestService`（5 类触发条件、主线推进与补发《怪异录》书）。
- `service/IncreaseAndAppraisalService.java`：法宝鉴定随机品质、增幅强化（含保护卷轴与失败降级/归零/碎裂规则）、分解、NPC 商店交易、位面传送。
- `network/` & `client/`：统一枚举 C2S 包 `WeirdActionPacket` + S2C 同步包 `SyncPlayerDataPacket`；Forge `IGuiOverlay` 修为/货币/护盾 HUD + 5 套原生 1.20.1 界面（怪异录主界面、法宝增幅台、10 位面传送、封魔塔 1-12 层传送、NPC 商店）。
- `data/weird_chronicles/structures/`：**128 个建筑结构已全部由基岩版 `.mcstructure` 二进制无损转为 Java 1.20.1 Gzip `.nbt`**（`DataVersion 3465`）。

## 本地编译运行

1. 解压本工程，用 IntelliJ IDEA 打开（JDK 17）。
2. 联网等待 Gradle 同步 Forge 1.20.1 (47.2.20) 与 GeckoLib 4 (4.4.9)。
3. 运行 `./gradlew runClient` 启动测试，或 `./gradlew build` 在 `build/libs/` 生成成品 `.jar`。
