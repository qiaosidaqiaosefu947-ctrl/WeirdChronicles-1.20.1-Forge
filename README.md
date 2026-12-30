# 《怪异录》WeirdChronicles (1.20.1 Forge)

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-brightgreen)
![Forge](https://img.shields.io/badge/Forge-47.2.20-orange)
![GeckoLib](https://img.shields.io/badge/GeckoLib-4.4.9-blue)
![License](https://img.shields.io/badge/License-MIT-yellow)

**《怪异录》（WeirdChronicles）** 是一款面向 **Minecraft Java Edition 1.20.1 (Forge)** 的中式志怪修仙冒险模组。本项目将原版基岩/网易端《怪异录》核心玩法、数据表、模型动画与建筑结构系统性地重构并移植为模块化 Java + GeckoLib 4 源码工程，现以 **MIT 协议** 开源，欢迎学习、游玩与共同完善。

---

## 核心特色

- **10 个中式志怪自定义维度 & 128 座结构建筑**
  - 完整重构 10 个自定义维度、独立天空盒与噪声配置，包含 **源界、野猪林、景阳冈、桃花岛、剑冢、封魔（封魔塔）、鬼火之森、寂静平原、酆都废墟、奈何桥畔**。
  - 128 座原版结构经无损转换并内置分片持久化去重放置机制。
- **15 名独立技能 Boss & 105 种自定义实体**
  - 全部接入 **GeckoLib 4** 模型与动画驱动，Boss 具备专属技能组与半血二阶段狂暴机制。
  - 特色触发仪式：野猪林诱饵引出 **封豕**、景阳冈巨石饮酒召 **赤虎**、桃花岛破桃核刷 **桃灵妖**、寂静平原六色魂灯阵召 **灾祸妖狐**、酆都废墟灭灵符雷击转化 **真身钟馗**。
  - 完整 Boss 阵容：封豕、赤虎、桃灵妖、岛主、剑魔、邪剑仙、守门人、链铁兽、仙玉影龙、陨星凋零、年兽、旱魃、灾祸妖狐、钟馗、重伤的钟馗。
- **12 层封魔塔挑战系统**
  - 贯通天地的高塔副本，包含原生结界墙开关、第 10 层八卦心魔随机考验与第 12 层 600 秒限时挑战。
- **修为、法宝、灵宠与符箓战斗体系**
  - **五阶修为体系**：侠阶 → 灵阶 → 仙阶 → 神阶 → 圣阶，配合三级货币、脱战回复护盾与自定义 HUD 覆盖层。
  - **49 件法宝 + 鉴定增幅系统**：支持 3 法宝槽、随机品质鉴定、增幅强化（含保护卷轴规则）与吸收见闻值异变。
  - **14 种魂兽灵宠**：使用空白魂符收服夜鸡、録天雀、剑犀、封豕、赤虎、灾祸妖狐、钟馗等怪物并肩作战。
  - **17 种符箓投射物 + 20 把武器 + 7 把弓 + 8 套套装**：涵盖破敌、火海、御风、遁行、镇灵、灭灵等多样战斗流派。
- **完整主线任务推进**
  - 从源界破庙乞丐启程，一路推进至奈何桥畔孟婆三阶段交付获取轮回汤（`main0`–`main28`）。

---

## 环境要求

| 组件 | 版本要求 |
| :--- | :--- |
| **Minecraft Java Edition** | `1.20.1` |
| **Minecraft Forge** | `47.2.20`（或兼容 `47.x`） |
| **前置模组（必装）** | `GeckoLib 4.4.9` (Forge 1.20.1) |
| **开发构建 JDK** | `JDK 17`（推荐 Eclipse Temurin 17） |

---

## 本地构建与运行

1. 克隆本仓库：
   ```bash
   git clone https://github.com/qiaosidaqiaosefu947-ctrl/WeirdChronicles-1.20.1-Forge.git
   cd WeirdChronicles-1.20.1-Forge
   ```
2. 使用本地 **Gradle 8.x**（配合 `JDK 17`）执行构建：
   ```bash
   gradle build
   ```
   > 如本地使用 Gradle Wrapper，也可先执行 `gradle wrapper` 生成 `gradlew` 后运行 `./gradlew build` 或 `./gradlew runClient`。
3. 构建完成后，在 `build/libs/` 中取得生成的 `.jar` 文件，与 **GeckoLib 4.4.9 (1.20.1 Forge)** 一同放入 `.minecraft/mods/` 目录启动即可。

---

## 工程结构

```text
WeirdChronicles-1.20.1-Forge/
├── src/main/java/com/weirdchronicles/   # 核心 Java 源码（114 个类：维度/Boss/法宝/灵宠/任务/网络/UI）
├── src/main/resources/                  # 13 张 JSON 配置表、128 座 NBT 建筑、GeckoLib 模型/贴图/动画与 27 份音效
├── docs/                                # 移植架构对照、主线可达性、Boss AI、封魔塔与兼容性技术报告
├── scripts/                             # 结构转换与自动化校验脚本
├── PORTING_GUIDE.md                     # 完整移植架构说明
├── build.gradle                         # ForgeGradle 构建脚本
└── gradle.properties                    # 模组与依赖版本元数据
```

更多底层架构细节与模块映射请查阅 [PORTING_GUIDE.md](./PORTING_GUIDE.md) 与 `docs/` 目录下的专项报告。

---

## 当前版本状态（v1.0）

- 本仓库为 **1.0 初始开源版**，所有核心玩法、配置表、模型、建筑与主线逻辑均已完成重构，欢迎社区在本地环境进一步测试、调优与提交 PR。
- 如在实机运行、特定光影/模组兼容性或 UI 缩放适配中遇到问题，欢迎提交 [Issue](../../issues) 附带日志与复现步骤。

---

## 参与贡献

欢迎任何形式的贡献（Bug 修复、数值平衡、光影兼容、文档完善等）：

1. Fork 本仓库并创建你的特性分支（`git checkout -b feat/your-feature`）
2. 提交清晰的改动说明（`git commit -m "fix: describe your change"`）
3. 推送分支并提交 Pull Request

---

## 开源协议

本项目基于 **[MIT License](./LICENSE)** 开源。
