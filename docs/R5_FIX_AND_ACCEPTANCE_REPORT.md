# 《怪异录》Minecraft 1.20.1 Forge R5 修复报告（响应 R4 复核清单）

## 一、基线与复核依据
- **改动基线**：`WeirdChronicles-1.20.1-Forge-Fixed-R4.zip`（SHA-256: `48CB1F0A5B2E9B8C1B29DA7B55BC78E7453306990CB5B26DD6769524AD833A35`）
- **复核依据**：`WeirdChronicles-R4-复核材料.zip`（含 `WeirdChronicles-R4-审核报告.txt`、`base-test.log`、`api-test.log`、`custom.log`、`trail-check.txt`）与 `怪异录_全解密.zip`

## 二、逐项修复清单（覆盖 R4 审核报告全部 4 项优先问题 + 6 项风险/差异）

### 优先事项（4/4 已修）
1. **R3 旧档迁移导致 12 层无挑战误杀**（`DemonSealTowerData.java`、`DemonSealTowerService.java`）
   - `DemonSealTowerData.load` 识别缺新字段（`ActiveBatchId` / `ChallengeActive` / `ActiveChallengeFloor`）的 R3 旧档，保留 `ClearedFloor` 与 `BaguaOrder`，清零未证实的临时计数与 `Floor12Countdown`，并将 `2..12` 层加入持久化 `PendingBarrierCleanupFloors`。
   - 新增 `isFloor12CountdownValid()`（校验 `countdown > 0 && challengeActive && activeChallengeFloor == 12 && clearedFloor == 11 && activeBatchId > 0`），`onServerTick` 每刻复核并在 `cd == 1` 先调用 `endChallenge()` 确保超时只执行一次。
2. **冥府祭坛更正为原版四选一 + 掉落物独立 60 刻计时器**（`BossAltarBlock.java`）
   - 对照原版 `BlockManager.py` L37–49、L123–163：`boss_altar_gloomy` + `dark_soul_essence` 改为 `pickBossForAltar` 等概率随机选 1 只（牛头/马面/白无常/黑无常）；`wrong_soul_essence` 仍固定钟馗；手持与掉落入口共用同一规则且失败不扣材料。
   - `entityInside` 改为记录实体独立 `wc_altar_ticks` / `wc_altar_last_gt` / `wc_altar_pos`（`advanceRitualTicks`），旧物入坛从 0 起计、移出重进清零、整叠每次只扣 1 件并重置剩余堆叠计时。
3. **封魔塔未加载区块补清结界 + 生成失败清墙与重试**（`DemonSealTowerData.java`、`DemonSealTowerService.java`）
   - `resetTower` 与 `rollbackSpawned` 对四角已加载楼层立即撤墙，未加载楼层记入 `PendingBarrierCleanupFloors`，并在 `ChunkEvent.Load`（`onTowerChunkLoad`）及 `joinFloor` 时补清。
   - `joinFloor` 改为按有效活跃挑战（`playerAlreadyInside && challengeActive && activeChallengeFloor == floor && activeBatchId > 0`）判定是否跳过刷怪，上一轮生成失败后场内玩家可直接安全重试。
4. **修复 2 项投射物 JUnit 5 单测 `Not bootstrapped` 失败**（`ProjectileTrailRegistry.java`、`WeirdProjectileEntity.java`、`WeirdProjectileEntityTest.java`）
   - 抽取零 Minecraft 静态初始化依赖的 `ProjectileTrailRegistry` 供 `WeirdProjectileEntity` 与 `WeirdProjectileEntityTest` 共用，彻底消除独立 JUnit 触发 `EntityDataSerializers` / `BuiltInRegistries` 静态初始化的问题。

### 其余差异与风险（6/6 已修）
5. **10 层五轮越界与排列校验**（`DemonSealTowerService.evaluateFloor10Kill`）：要求 `0 <= currentRound < targetRounds <= 8` 且 `baguaOrder` 为 `0..7` 无重复排列；`currentRound = 5`（目标 5 轮）现返回 `IGNORE`。
6. **品阶体型比例对齐原版**（`EntityRankService.java`）：对齐 `modUtils.py` L329 `1.0f + level * 0.01f`（如 25 级封豕为 `1.25x`，上限 `2.0f`，保留 `ignore_scale` 豁免）。
7. **心魔基础血量与第 2 层去锁血**（`ModEntities.java`、`DemonSealTowerService.java`）：`DEMON` 基础 `MAX_HEALTH` 对齐原版 `entities/demon.json` `general` 的 `200.0D`（原 R3/R4 为 `20.0D`）；第 2 层移除人为 `300` 锁血，改走自然基础血量 + `EntityRankService` 品阶成长。
8. **孟婆与林道长满背包且掉落受阻保护**（`WeirdNpcEntity.java`）：新增 `deliverRewardSafely`，先尝试入包或确认 `sp.drop(...)` 非空存活；若均失败则中止且不扣材料、不设冷却、不重置阶段、不计任务进度。
9. **六灯阵 `LOWEST` 优先级与完整六格快照回滚**（`BlockEventHandler.java`）：`onBlockPlace` 设为 `EventPriority.LOWEST`，且任一格写入或回读校验失败时按完整 6 格快照（含当前失败格 N）全部恢复并移除实体。
10. **虚拟血量致死保护 / 取消死亡同步**（`EntityHealthService.java`）：新增 `computeRescuedVirtualHealth` 与 `onLivingDeathCanceledResync`（`LivingDeathEvent`, `LOWEST`, `receiveCanceled = true`），并在 `onLivingDamage` 中对存活但 `wc_virtual_hp <= 0` 的实体自动按原版残血比例回补，防止不死图腾或外部取消死亡后虚拟血量卡 0。

## 三、待本地 JDK 17 + Forge 47.2.20 环境执行项
本离线沙箱仅预装 JRE 17（无 `javac`、无 `gradle`、无外网），以下项仍需在本地执行：
1. `./gradlew test`（运行 4 个测试类，共 15 项 JUnit 5 用例）
2. `./gradlew build`（完整编译、重映射并产出可安装 `.jar`）
3. Minecraft 1.20.1 + Forge 47.2.20 隔离存档实机验收。
