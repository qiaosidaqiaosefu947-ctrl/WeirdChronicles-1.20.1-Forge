# 06. NPC 特殊交互映射表


> **8 级验证状态分级说明（严格标注，不夸大、不混用）**
> - **A**：实际游戏验证通过
> - **B**：真实工程编译及自动化测试通过
> - **C**：独立单元测试通过
> - **D**：静态代码检查通过
> - **E**：已实现但尚未运行验证
> - **F**：部分实现
> - **G**：未实现
> - **H**：原版未开放或原始资料不足

| NPC 实体 ID | 特殊交互机制 | 冷却 / 持久化 | 掉落 / 任务联动 | 状态分级 |
|---|---|---|---|---|
| `weird_chronicles:mengpo` | 无敌（拦截非穿透伤害）；3 阶段顺序交付 `rebirth_water` -> `rebirth_flower` -> `rebirth_stone` -> `chapter_dim9` | 1.0 秒冷却；`WeirdPlayerData.MengpoStage` 每玩家独立 NBT 持久化 | 清空击杀掉落；产出 `chapter_dim9` 时推进 `QuestService` `pickup` 进度 | **D** |
| `weird_chronicles:taoist_lin` | 手持 `dark_soul_crystal` 右键置换（50% `wrong_soul_fruit` / 25% `ethereal_fruit` / 15% `talisman_soul_damage` / 9% `talisman_soul_suppress` / 1% `talisman_soul_annihilate`）+ `jiaxue` 回血 2500 | 2.0 秒冷却（持久化冷却键 `npc_taoist_lin`） | 产出物品时推进 `QuestService` `pickup` 进度（`main25`） | **D** |
| `weird_chronicles:beggar` | 右键触发 `QuestService.triggerTag(sp, "7")` 完成 `main7` 并展示剧情对话，随后开放商店 | 世界级 `QuestSavedData` | 推进 `main7` | **D** |
| 其余商铺 NPC（`hunter`, `islander`, `waiter`, `sword_idiot`, `secret_woman`, `weird_traveler`） | 未潜行右键打开 `WeirdStoreScreen`（8 格距离校验），潜行打开对话 | 无 | `WeirdActionPacket.SHOP_BUY/SHOP_SELL` | **D** |
