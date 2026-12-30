# 08. Boss 技能与 AI 执行报告


> **8 级验证状态分级说明（严格标注，不夸大、不混用）**
> - **A**：实际游戏验证通过
> - **B**：真实工程编译及自动化测试通过
> - **C**：独立单元测试通过
> - **D**：静态代码检查通过
> - **E**：已实现但尚未运行验证
> - **F**：部分实现
> - **G**：未实现
> - **H**：原版未开放或原始资料不足

## 全部 15 名技能 Boss 核验
`BossSkillRegistry` 注册的 15 名 Boss 在 R3 中已 **15/15 全部注册为 `WeirdBossEntity`**（修复了 R2 中 `chain_iron_man` 与 `zhongkui_s` 误注册为 `WeirdMonsterEntity` 导致 `BossSkillGoal` 从未挂载的问题，**D**）：
- `boar_king`, `chain_iron_beast`, **`chain_iron_man`（R3 修复）**, `disaster_fox`, `drought_demon`, `evil_sworder`, `island_master`, `jade_ender_dragon`, `meteor_wither`, `nianshow`, `peach_fairy`, `red_tiger`, `sworder`, `zhongkui`, **`zhongkui_s`（R3 修复）**。

## AI 狂暴与技能动画同步（D）
- `BossSkillGoal` 改用 `EntityHealthService.getEffectiveHealthRatio(boss) <= 0.5` 判定半血狂暴，避免高血量 Boss 在虚拟血量未过半时错误触发二阶段。
- 每次施法时直接使用 `boss.playAttackAnim(chosenIdx)` 与 `skills.get(chosenIdx)` 一一对应，并已补齐 `zhongkui` / `zhongkui_s`（4 段攻击）与 `drought_demon`（2 段攻击）的动画列表。
