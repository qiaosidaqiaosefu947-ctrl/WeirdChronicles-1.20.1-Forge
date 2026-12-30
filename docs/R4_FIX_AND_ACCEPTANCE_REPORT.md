# 《怪异录》Minecraft 1.20.1 Forge R4 修复与验收报告

## 一、基线与版本核对
- **唯一改动基线**：`WeirdChronicles-1.20.1-Forge-Fixed-R3.zip`（SHA-256: `2ADFB5095FFE769E3DC53B7B77E126CFF16D9A15F544D539C1FD64185884DF70`）
- **原版功能对照**：`怪异录_全解密.zip`（`DimensionManager.py`、`EventManager.py`、`BlockManager.py`、`modUtils.py`、`entities/demon.json`、`entities/taoist_lin.json`、`entities/mengpo.json`）
- **目标环境保持不变**：Minecraft 1.20.1 / Forge 47.2.20 / Java 17 / GeckoLib 4.4.9 / 命名空间 `weird_chronicles` / 既有存档键与资源路径

## 二、R3 → R4 改动与新增文件清单
### 修改文件（14 个）
1. `build.gradle` — 接入 `mavenCentral()`、JUnit 5 (`junit-jupiter:5.10.2`) 与 `useJUnitPlatform()`，支持 `./gradlew test` 运行真实 Java 单元测试。
2. `src/main/java/com/weirdchronicles/entity/WeirdMonsterEntity.java` — 新增同步且持久化（`DATA_FZ_MODE` / `WeirdFzMode`）的十层心魔 `fz` 模式：禁止追击/漫游/攻击、碰撞与活塞不可推动（`PushReaction.IGNORE`）、免疫击退、`0.6x2.0` 碰撞箱、空掉落表与无原版经验球，同时保持可击杀且不影响 2 层及野生心魔。
3. `src/main/java/com/weirdchronicles/dimension/DemonSealTowerData.java` — 新增持久化 `ActiveBatchId`、`ChallengeActive`、`ActiveChallengeFloor` 及 `beginNewBatch` / `advanceBatchKeepingCount` / `endChallenge` / `resetAll` 批次失效机制。
4. `src/main/java/com/weirdchronicles/entity/EntityRankService.java` — 新增 `applyFixedTowerRank(...)` 与 `wc_rank_locked` 标记，严格按原版 `set_ranks -> set_max_health` 顺序绑定 3–12 层固定品阶与锁定血量，防止区块重载二次缩放。
5. `src/main/java/com/weirdchronicles/dimension/DemonSealTowerService.java` — 补齐 10 层 8 只 `fz` 心魔（0..7 精确坐标/血量/4..11 可见位次名牌）、权威 `wc_bagua_index`（移除按血量猜索引兜底）、防 AoE 连过与跨回合串批的 `wc_tower_batch_id` + `wc_tower_counted`、3–12 层固定品阶、2 层保留原版无固定品阶且可移动、2 层中途离场重入清零计数、原子生成回滚、统一 `resetTower()` 与未加载区块重载自动清理（`onTowerEntityJoin`）。
6. `src/main/java/com/weirdchronicles/network/WeirdActionPacket.java` — 梳理封魔塔入塔与塔内切层权限校验，保留创造/管理员权限与传送石/《怪异录》入口。
7. `src/main/java/com/weirdchronicles/entity/EntityHealthService.java` — 虚拟血量扣减迁移至 `LivingDamageEvent`（`EventPriority.LOWEST`，位于护甲/抗性/吸收与可取消事件之后），移除 `0.001f` 与 `+100f` hack，抽取纯静态计算方法 `computeVirtualDamage` / `computeVirtualHeal` / `computeSyncedVanillaHealth`，并在区块重载时保留残血进度。
8. `src/main/java/com/weirdchronicles/combat/CombatEventHandler.java` — 移除 `LivingHurtEvent` 中过早执行的 `applyVirtualDamage` 调用。
9. `src/main/java/com/weirdchronicles/entity/WeirdProjectileEntity.java` — 通过 `SynchedEntityData` (`DATA_SOURCE_ITEM_ID`) 同步源物品 ID 至客户端以渲染真实符箓物品；新增 `resolveTrailParticle(...)` 精确对齐 `projectile_config.json` 中 8 个真实投射物物品的飞行拖尾，移除 4 个不存在物品与瞬发 `talisman_soul_suppress` 分支。
10. `src/main/java/com/weirdchronicles/combat/WorldGameplayEventHandler.java` — 统一 `seal_demon_scroll` 调用 `DemonSealTowerService.resetTower(...)`；将年兽 5% 触发重构为 `EntityJoinLevelEvent` 监听 `FireworkRocketEntity`（排除 `loadedFromDisk()` 与 `demon_seal`），1:1 对齐原版 `EventManager.py` L1199。
11. `src/main/java/com/weirdchronicles/block/BlockEventHandler.java` — 六色魂灯大阵改为先校验并成功 `addFreshEntity(fox)` 后再替换 6 盏魂灯，任何方块替换失败即完整回滚魂灯与实体。
12. `src/main/java/com/weirdchronicles/block/BossAltarBlock.java` — `use()` 与 `entityInside()` 统一走 `summonAllAtomic(...)`：先全部创建并加入世界（任一失败则 `DISCARDED` 回滚全部已生成目标），全部成功后才扣除献祭物品。
13. `src/main/java/com/weirdchronicles/combat/ActiveItemAndProjectileService.java` — 投射物符箓改为仅在 `addFreshEntity(proj)` 返回 `true` 后才扣除物品。
14. `src/main/java/com/weirdchronicles/entity/WeirdNpcEntity.java` — 孟婆第 3 阶段与林道长暗魂晶置换在扣材料/设冷却/重置阶段前先校验奖励物品已注册；林道长 `jiaxue` 对齐原版 `entities/taoist_lin.json`（`instant_health` amp=50，等价回满 25000 虚拟血量）。

### 新增文件（5 个）
1. `src/test/java/com/weirdchronicles/entity/EntityHealthServiceTest.java` — JUnit 5 单元测试（1023/1024/1025/50000/1000000 边界、单次扣血、零伤害免疫、致死交接、上限治疗）。
2. `src/test/java/com/weirdchronicles/dimension/DemonSealTowerServiceTest.java` — JUnit 5 单元测试（2 层可移动 vs 10 层 `fz`、3–12 层固定品阶/血量、批次/野生/已计数/取消击杀校验、10 层回合与非法索引拒绝）。
3. `src/test/java/com/weirdchronicles/entity/WeirdProjectileEntityTest.java` — JUnit 5 单元测试（8 个真实投射物拖尾与粒子注册核对、9 个瞬发与 4 个无效 ID 返回 `null`）。
4. `scripts/verify_r4_comprehensive.py` — R4 综合静态校验与 R3 SHA-256 回归脚本。
5. `docs/R4_FIX_AND_ACCEPTANCE_REPORT.md` — 本验收报告。

## 三、逐项修复明细（触发条件 / 原版行为 / R3 现状 / R4 修复 / 验证证据）

| 编号 | 模块 | 触发条件 | 原版行为 | R3 实际行为 | R4 修复点 | 验证状态 |
|---|---|---|---|---|---|---|
| R4-01 | 封魔塔第 10 层 `fz` 心魔 | 进入封魔塔 10 层生成 8 只心魔 | `DimensionManager.py` L155/249-277 + `entities/demon.json` `fz`：`movement:0`、不可推动、免疫击退、不追击不攻击、`0.6x2.0`、空掉落、位次提示 `4..11`、`ranks=[1,1]` | 8 只心魔按普通怪物移动追击攻击、无 `fz` 行为、无位次标识、缺失标签时按血量猜索引 | `WeirdMonsterEntity` 新增持久化 `DATA_FZ_MODE`；`DemonSealTowerService` 10 层刷出可见名牌 `[心魔·4..11位]` 与精确 0..7 坐标/血量，移除血量猜索引；2 层与野生心魔保持 `fz=false`；保留原版 `EventManager.py` L1227-1233 见闻值路径（`point=41`） | 静态校验通过 + JUnit 5 单测已编写（待本地 `./gradlew test` 与实机验证） |
| R4-02 | 封魔塔 3–12 层固定品阶、批次防刷与重置 | 挑战 2–12 层、多人加入、中途离场、使用 `seal_demon_scroll` | 3–12 层固定 `(ranks_class, ranks_level, health)`（2 层无固定覆盖）；单批计数；重置清塔并传回 `(32,5,32)` | 未绑定固定品阶、无批次号、2 层离场重入保留 `2/3`、重置不清理残留挑战怪与结界、生成失败仍关结界 | 新增 `EntityRankService.applyFixedTowerRank` + `wc_rank_locked`；`DemonSealTowerData` 持久化 `ActiveBatchId`；`resetTower()` 统一清怪撤墙并利用 `onTowerEntityJoin` 清理未加载区块旧批；原子回滚生成失败 | 静态校验通过 + JUnit 5 单测已编写（待本地 `./gradlew test` 与实机验证） |
| R4-03 | 虚拟血量与伤害结算 | 攻击或治疗 >1024 HP 实体（含 32 个高血实体、品阶缩放、封魔塔、重载存档） | 每次有效受击仅扣一次最终伤害，取消/吸收不扣血，致死走正常死亡链 | 在 `LivingHurtEvent` 提前扣血并改写为 `0.001f` / `+100f`，与护甲抗性吸收冲突 | 移至 `LivingDamageEvent`（`LOWEST`）权威扣血，非致死同步血条并置事件伤害 `0.0f`，致死交还精确原版残血；重载保留 `wc_virtual_hp`；抽取纯函数供单测 | 静态校验通过 + JUnit 5 单测已编写（待本地 `./gradlew test` 与实机验证） |
| R4-04 | 投射物拖尾、客户端同步与年兽触发 | 投掷 8 种投射物符箓/鞭炮、发射烟花 | 8 个投射物带各自 `*_projectile` 粒子；客户端显示源物品；`minecraft:fireworks_rocket` 生成（非 `demon_seal`）5% 刷年兽 | `sourceItemId` 未同步（客户端回退火焰弹）；拖尾漏 4 个真实项含 5 个无效/瞬发项；年兽绑定在 `RightClickBlock` | `WeirdProjectileEntity` 用 `SynchedEntityData` 同步 `DATA_SOURCE_ITEM_ID`；`resolveTrailParticle` 精确覆盖 8 项；`WorldGameplayEventHandler.onFireworkSpawn` 监听 `FireworkRocketEntity` 生成并排除 `loadedFromDisk()` 与 `demon_seal` | 静态校验通过 + JUnit 5 单测已编写（待本地 `./gradlew test` 与实机验证） |
| R4-05 | 召唤与兑换原子材料保护 | 六灯阵摆成、祭坛献祭（含幽冥祭坛 4 Boss）、掷符、孟婆 3 阶段、林道长换物 | 生成或奖励失败不应吞材料或提前重置进度 | 祭坛、符箓、孟婆 3 阶段、林道长均先扣材料再生成/检查奖励；六灯阵未校验 `addFreshEntity` 返回值 | 全部改为“先校验/先全部生成（失败 `DISCARDED` 回滚），全部成功后再扣材料/改状态”；林道长 `jiaxue` 对齐 `instant_health amp=50` 回满 25000 虚拟血量 | 静态校验通过（待本地 `./gradlew build` 与实机验证） |

## 四、R3 未改动资源回归校验（SHA-256）
- R3 原始文件总数：`2900`
- **SHA-256 100% 一致的未改动文件**：`2886`（涵盖全部 128 个 `.nbt` 结构、17 份实体掉落表、10 个维度/群系/噪声配置、131 对地物、全部模型/贴图/动画/音效/语言/配置文件及未修改源码）
- **改动文件**：`14`（均为 R4 预期清单内文件）
- **缺失文件 / 意外改动文件**：`0` / `0`

## 五、环境检查日志与受限/未验证项
### 沙箱环境实测命令与返回码
- `java -version` -> `rc=0` (`openjdk version "17.0.21.1"`, JRE)
- `javac -version` -> `rc=127` (`NOT FOUND`)
- `gradle -version` -> `rc=127` (`NOT FOUND`)
- 网络访问：离线沙箱，无法下载 Forge / GeckoLib / JUnit 依赖或生成真实 `gradle-wrapper.jar`。

### 明确未在当前环境完成的验证项（需本地 JDK 17 + Gradle + 网络执行）
1. `./gradlew test`（运行 3 个 JUnit 5 测试类）
2. `./gradlew build`（完整编译并产出可安装 `.jar`；本轮未伪造 `.jar` 或 `gradle-wrapper.jar`）
3. Minecraft 1.20.1 + Forge 47.2.20 客户端/服务端实机游玩验收（含 10 层 `fz` 静止与名牌、AoE 同时击杀、多人中途加入、2 层离场重入、`seal_demon_scroll` 跨区块重置、虚拟血量护甲/吸收/致死掉落、远程客户端投射物渲染、发射器烟花 5% 刷年兽、祭坛与六灯阵原子回滚）。
