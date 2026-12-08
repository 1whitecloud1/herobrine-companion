回声弓移植说明

物品：herobrine_companion:echo_bow
实体：herobrine_companion:echo_arrow

获得与操作
每次挑战模式胜利，返回原维度后自动发放一把。背包放不下时，在玩家返程后的脚边生成仅限本人优先拾取的掉落物。
同一场挑战的计时器与结束回执重复到达时，不会重复结算胜利奖励。失败不发放。
创造模式物品栏也可以取出；调试可使用 /give @s herobrine_companion:echo_bow。
主手持弓，点击攻击键或使用键射击；每次点击触发一个动作，可以缓存一次后续点击。
不消耗箭矢、不消耗耐久，生成的箭不能拾取。潜行射击暂存一条回声；下一次射击释放，30 秒未使用会自动释放。

已迁移的内容
八段攻击与其真实发射帧、瞄准/闲置/走路/奔跑/蹲伏等共十四段动画，宽臂/细臂模型、第一人称手臂、护甲分件和独立弓模型。
64 格准星锥形选敌，敌对生物优先；回声保留原始位置、方向和附魔快照，不重新索敌。
主箭 1 秒后回放；回声命中生物时继续，最多三代，倍率为 100% / 60% / 30%。主箭提前撞墙时第一代从墙面向原发射点回射。
命中点 1 秒后结算半径 6 格的球形范围伤害：生物命中取箭伤一半，碰墙取四分之一，最低 1 点。范围伤害不再次应用直接命中的附魔。
主箭基础伤害 6，初速 3 格/tick。力量、冲击和火矢按代数叠层，再应用回声伤害倍率；目标燃烧最长 20 秒。
连续星轨、双音弦、星芒、释放共振环、命中闪光与落点星爆均使用迁移的原始 shader 公式；特效参与深度测试。
活动 Blockbench 源文件位于 art_source/echo_bow，运行资源位于 assets/herobrine_companion/echo_bow。

职责划分
item 只负责物品能力和使用入口。combat/echo 负责输入时序、快照、瞄准、回声队列及球形伤害；由 EchoBowServer 协调。
entity/projectile 通过原生 Arrow 执行碰撞与伤害。client/echo 负责动画、网格和特效；network/echo 只负责有方向约束的同步。
挑战管理器负责胜负与防重复结算，ChallengeVictoryRewards 只负责奖励交付。通用服务端逻辑不引用 Minecraft 客户端类。

其他模组附魔接口
完整 ItemStack 会在点击时复制，回声使用同一快照；换物品后不改变已经记录的附魔。
标准箭矢碰撞、护甲/盾牌、无敌帧、伤害事件与命中后的附魔回调保留。
可在相应平台的事件总线上监听 EchoBowEnchantmentEvent.Snapshot / Launch / Impact。
Snapshot.add(damage, knockback, fireSeconds) 的加成为每层附魔贡献；Launch 提供实际箭实体，Impact 只对直接命中生物发出。
需要按回声代数叠层或保存自定义状态时，调用 EchoBowEnchantments.register(enchantmentId, adapter)。
Adapter.snapshot(ItemStack weapon, int level, double baseDamage) 返回 Bonus；可把任意自定义 CompoundTag 放进 Bonus.state。
Adapter.onHit(EchoArrowEntity arrow, Entity target, int level, CompoundTag state) 读取发射时冻结的等级与状态。
EchoArrowEntity.sourceWeapon() 返回快照的防御性副本；recordedShot().generation() 返回 0（主箭）至 3。
原生事件或原生附魔回调已经实现的效果无需重复注册；同时用两个入口实现同一效果会叠加。
硬编码只接受 minecraft:bow 或特定模组物品类的附魔，仍需要在该模组的白名单/物品标签中允许回声弓，或编写对应适配。

资源导入
在本项目运行：python tools/echo_bow/import_bedrock.py <基岩附加包根目录>
导入器只读取原附加包；保留原资源校验清单与源 shader，可重复生成 Java 资源。

平台：Minecraft 1.21.1 / NeoForge 21.1.219 / Java 21。
Java API 包名：com.whitecloud233.herobrine_companion.api.echo。
支持 minecraft:enchantable/bow 与 c:tools/bow 标签，允许正常的弓类数据驱动附魔。
快照保留自定义数据组件，通过当前注册表保存和读取，不丢弃其他模组的组件。
原生 damage / post_attack / hit_block / projectile_spawned / projectile_piercing / projectile_count / projectile_spread / knockback 效果继续由原版 EnchantmentHelper 计算。
力量、冲击的迁移数值已包含在逐代快照中，仅在各自原生数值计算时排除重复加成；其他效果仍读取完整快照。
多发弹幕中的每支箭保留各自方向并独立回声；潜行仅暂存第一支，额外箭正常延时回放。单次发射上限 64 支。

验证命令
.\gradlew.bat build verifyEchoBowShaders verifyEchoBowModels --offline
.\gradlew.bat runGameTestServer -x downloadAssets --offline -PechoBowGameTests=true -PwithCompat=false -PwithPatchouli=false -PwithKubeJS=false
只有显式启用 echoBowGameTests 时才将测试附魔和结构挂入开发运行；它们不进入发行 JAR。

客户端加载与离屏渲染检查：
.\gradlew.bat runClient -x downloadAssets --offline -PechoBowClientSmoke=true -PwithCompat=false -PwithPatchouli=false -PwithKubeJS=false
此检查使用独立运行目录，加载后隐藏窗口，输出 build/reports/echo-bow/client-items.png 并自动退出。

史诗战斗兼容
通过可选边界接入史诗战斗，未安装时仍使用回声弓原有行为。
战斗模式下按史诗战斗的攻击键射击，支持独立重绑；使用键仍可射击。攻击由回声弓的八段动作与服务端时序执行，不触发普通近战或共享蓄力技能。
保留史诗战斗的战斗模式、闪避、移动、锁定与模式切换。硬直、闪避及其他禁止使用物品的动作期间，服务端拒绝新射击。
正常持弓使用回声弓的独立模型；硬直与闪避期间交回史诗战斗显示原生动作，动作结束后恢复回声弓。
原生武器能力通过 compat_packs/epicfight/data/herobrine_companion/capabilities/weapons/echo_bow.json 条件声明为 epicfight:bow。
输入、渲染 Mixin 仍由项目已有兼容预检与禁用开关管理，不在通用战斗类中直接引用史诗战斗类型。
目标版本：21.17.2（NeoForge 1.21.1）。

史诗战斗实测命令
.\gradlew.bat runClient -x downloadAssets --offline -PechoBowEpicFightSmoke=true -PwithCompat=false -PwithPatchouli=false -PwithKubeJS=false
此运行只额外加载目标史诗战斗基础模组，在独立测试存档中验证重绑攻击键、八次主箭、伤害、闪避状态和两种视角，完成后退出。
