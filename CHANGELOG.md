## 1.3.3 - 2026-12-21

- 修复轮盘关闭动画卡住：附加界面淡入进度的推进改为只在界面未关闭时进行，
  不再抵消 SkillSlots 自身的关闭淡出（低帧率或界面暂停时尤其明显）。
- 修复技能读条结束后界面自动关闭、无法连续加点：完成一个技能后保持轮盘打开并重置使用状态，
  ESC 与点击空白处关闭不受影响。

## 1.3.2 - 2026-12-21

- 技能点与效果等级的读取更稳：`playerData()` 依次尝试 KubeJS 的 `kjs$getRawPersistentData`
  与 `kjs$getPersistentData`，拿到空 tag 时继续回退到存档快照，最后才用 Forge 的持久数据。
  避免个别 KubeJS 构建上只试一个方法名就读不到 `all_effect`、等级继续显示 0。

## 1.3.1 - 2026-12-20

- 修复技能等级一直显示 0：addon 读取技能点与效果等级时改用 KubeJS 的 `kjs$getRawPersistentData()`，
  直接拿运行时数据。此前用 `saveWithoutId()` 只能拿到上次存档的快照，运行时写入的 `all_effect` 读不到，
  于是槽位永远显示 `[0/x]`、满级技能也不会从抽取池里移除。
- 修复护盾生效期间 Brain 系怪物（猪灵、猪灵蛮兵、疣猪兽等）尝试锁定玩家时服务端 NPE 崩溃：
  `LivingChangeTargetEvent` 改为取消事件，不再写入 null，避免 Forge 的 `StartAttacking` 把 null 塞进脑记忆。

## 1.3.0 - 2026-12-14

- 打开技能轮盘时获得可配置（默认 30 秒）的无仇恨倒计时：轮盘底部画同风格的倒计时进度条，
  走完即解除，关闭界面也立刻解除；怪物丢失目标、期间无法重新锁定，非玩家生物的伤害被取消。
  - 移除旧 KJS 的开菜单浮空位移（抬到 y+100 再落回），改为原地由无仇恨窗口保护。
- 使用技能后若还有技能点，服务端原地重抽全部槽位，轮盘保持打开不再关闭重开；
  抽取表改为数据包 `data/skillslots_addon/skill_pools.json`。
- 新增 KubeJS 服务端绑定 `SkillSlotsAddonApi`、Forge 事件 `SkillSlotRefreshEvent`
  与调试命令 `/skillslotsaddon refresh|peace`。
- 修复附加界面（倒计时条、额外按钮、按键提示）因淡入进度字段从未赋值而完全不显示的问题。
- 修复关闭轮盘时无仇恨不立即解除：`ScreenEvent.Closing` 在程序化关闭时不触发，
  改为每客户端 tick 轮询界面状态，关闭后下一 tick 内即解除。
- 修复没有技能、也没有技能点时打开轮盘会卡死：可见槽位数量改为按玩家实际解锁数计算，
  避免绘制越界导致渲染中断、按 ESC 无法关闭。
- 修复技能点与技能等级读不到：KubeJS 的 `player.persistentData` 实际存在 `KubeJSPersistentData`，
  addon 此前读的是 Forge 的 `getPersistentData()`，导致扣点与等级上限长期失效。

## 1.0.20

- Skill button names now support line breaks using `\n` in custom item names.
