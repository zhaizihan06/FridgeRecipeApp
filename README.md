> 选题：**B6 菜谱 / 冰箱管理（B 档 · 进阶级）**
> 伴生模块：**P3 通知提醒中心**（独立 Module：`module_reminder`）
> 技术栈：Kotlin 原生 Android · MVVM + ViewModel + 协程 + Room + WorkManager

---

# 冰箱小管家 FridgeRecipeApp

一个“冰箱有什么，就能做什么菜”的本地菜谱应用：食材入库记录到期时间并自动标记过期状态，按现有食材本地打分推荐菜谱，并可调用 DeepSeek 大模型生成专属菜谱，收藏喜欢的菜谱，每天定时收到临期提醒。

## 一、功能清单

| 编号 | 要求 | 实现状态 | 说明 |
| --- | --- | --- | --- |
| 必做① | 食材库存管理：入库日期、过期时间、过期状态标记 | ✅ | Room 持久化；按“入库日期 + 保质期天数”自动推算到期日；三色状态标签（新鲜 / 临期 / 已过期）与顶部统计卡；**统计卡可点击直接筛选（“在库食材”→全部、“临期/已过期”→对应筛选项），与筛选 chip 双向联动并高亮当前项**；支持新增、编辑、搜索、分类过滤、状态过滤、记录使用、删除、一键清空；筛选或搜索无结果时给出对应空态文案（冰箱真空 / 无临期 / 无过期 / 搜不到关键词） |
| 必做② | 本地智能推荐：按现有食材筛选可做的菜谱 | ✅ | 内置 18 道菜谱（assets/recipes.json）；主料命中率打分 + 常备调料豁免 + 同义词归一 + 收藏加权；展示“已有 x/y 种主料、还缺 xx”与匹配进度条；“只看能做的”开关；**菜谱详情弹窗把主料拆成「家里已有（绿）/ 还差（红）」两行，顶部给出“食材齐全，现在就能做”结论，缺料时按钮直接显示「把 N 样缺料加清单」** |
| 加分 | 接入 AI 大模型生成推荐 | ✅ | 接入 **DeepSeek**（`/chat/completions`，`deepseek-chat`）；把冰箱现有食材 + 口味偏好写入提示词，强制返回 JSON 菜谱数组；失败有中文错误提示，未配置 Key 自动降级为纯本地推荐 |
| 自选 A | 菜谱收藏功能 | ✅ | 星标收藏 / 取消收藏，独立收藏页，收藏菜谱在推荐列表置顶并加权 |
| 自选 B | 使用记录 / 消耗统计 | ✅ | 每次「记录使用」自动写入 `food_used_record`；「我的」页可查看最近 20 条记录，并统计今日次数、本周次数与最常消耗的食材 |
| 自选 B+ | 一键清理过期食材 | ✅ | 「我的 → 数据管理」新增「清理过期食材（N 项）」，按过期数自动启用/置灰，二次确认后按 `expireTime < 今日零点` 批量删除，菜谱/收藏/使用记录不受影响 |
| 自选 B++ | 可调临期判定天数 | ✅ | 「我的 → 每日过期提醒」新增「临期判定：N 天内（点这里修改）」，可选 1/3/5/7 天；阈值存在 SharedPreferences（`Prefs.urgentDays`），通过单例 `UrgentDays` 的 StateFlow 全局共享，改完冰箱页统计卡、临期筛选、卡片三色标签、每日通知的巡检范围同时生效，无需重启 |
| 自选 C | 买菜清单（缺料 → 买入库闭环） | ✅ | 菜谱详情「缺料加清单」一键把缺失主料写入 `shopping_item`；冰箱页右上角「清单 N」打开清单，可手输添加（同名自动去重）、勾选已买到、单条移除、清除已买；「把已买到的放进冰箱」按名称自动推断分类与保质期天数直接入库 |
| 自选 D | 冰箱健康度评分 | ✅ | 冰箱页头部新增评分条：按 `100 − 过期×20 − 临期×8`（下限 0）把在库 / 临期 / 过期折成一个 0~100 分，配进度条、等级（状态良好 / 基本正常 / 该清理了 / 情况不妙）和一句可执行建议；点评分条自动跳到有问题的那一类食材（有过期先看过期，否则看临期） |
| 自选 E | 分类 → 保质期建议 | ✅ | 新增/编辑食材时按填写的分类实时给出建议天数（蔬菜 5 / 肉类 3 / 水产 2 / 蛋奶 7 / 水果 7 / 主食调料 180 / 冷冻 90），提示行「「蔬菜」通常可存 5 天 · 点这里填入」点一下即填；新增食材且未手动改过天数时自动预填，手动改过就不再覆盖；分类识别不了则回退为默认提示 |
| 自选 F | 入库查重 · 同名合并 | ✅ | 新增食材时若冰箱里已有同名同单位食材，弹「冰箱里已有「Milk」」确认框，列出双方数量与到期日并算出合并结果；「合并数量」把库存相加、到期日取较早的一天（不会因为新买的多而把快坏的推后），「分开保存」仍保留两条，单位不同视为不同规格不打扰 |
| 自选 G | 删除可撤销 | ✅ | 删除食材后底部 Snackbar 给出「撤销」，点一下把原记录连同原入库时间、到期日一起写回，误删不用重新录入；同时把原来“已删除”的 Toast 收进 Snackbar，反馈只出现一次 |
| 自选 H | 左滑删除（手势） | ✅ | 用 `ItemTouchHelper` 给列表加左右滑动删除，滑走即删除并弹出同一个「撤销」Snackbar，右键「⋮ → 删除」（带二次确认）和左滑两条入口最终走同一条删除/撤销链路 |
| 自选 I | 食材排序切换 | ✅ | 搜索框右侧排序按钮，点一下在「到期优先（默认）/ 最近入库 / 名称排序」间循环，Toast 提示当前规则；排序在筛选与搜索结果内部生效（不影响顶部统计与健康度），三种规则都用 `sortedBy` 在 ViewModel 里算，UI 只负责转发点击 |
| 自选 J | 搜索框一键清空 | ✅ | 搜索框里一有内容，末尾就浮出 × 清空按钮；点一下清空关键词、收起键盘、列表回到全部，空态文案（“没有找到与「zzz」相关的食材”）随关键词实时刷新 |
| 自选 K | 筛选标签带数量 | ✅ | 「全部 / 临期 / 已过期 / 新鲜」四个 chip 直接显示各自数量（如「已过期 2」），数量来自同一个 `summary` 流，随新增、删除、改临期阈值实时变化；筛选逻辑与点击统计卡跳转不受影响 |
| 伴生 P3 | 通知提醒中心（独立 Module） | ✅ | `module_reminder` 不依赖 app，通过 `ReminderRegistry` 由宿主注入数据源；WorkManager 每日巡检，把临期/过期食材汇总成一条通知，点击跳回应用；提供“立即生成一条提醒（测试）” |
| 额外 | 工程可交付性 | ✅ | 双模块 Gradle 工程、Material 3 主题、ViewBinding、APK 可直接安装到模拟器 |

## 二、技术架构

```
UI 层（Fragment + ViewBinding + Adapter）
        │  StateFlow 收集
ViewModel 层（FridgeViewModel / RecipeViewModel + AppViewModelFactory）
        │  suspend / Flow
Repository 层（FridgeRepository / RecipeRepository）
        │                    │
Room（5 张表）          DeepSeekClient（HttpURLConnection + org.json）
        │
module_reminder（ReminderRegistry ← FridgeApp 注入数据源 → WorkManager → Notification）
```

- **MVVM**：Fragment 只做渲染与事件转发，业务状态全部在 ViewModel 中，UI 通过 `StateFlow` 驱动。
- **协程**：Room 的 `Flow` 查询 + `viewModelScope` + `Dispatchers.IO`；AI 请求、Worker 巡检均在 IO 线程。
- **Room**：`AppDatabase`（`fridge_recipe.db`，5 实体，version 2，单例 + `fallbackToDestructiveMigration`）。
- **WorkManager**：唯一周期任务 `expiry_reminder_daily`，`ExistingPeriodicWorkPolicy.UPDATE`，按用户设定的小时计算 `initialDelay`。
- **模块解耦**：`module_reminder` 只声明契约 `ReminderDataSource`，由 app 的 `FridgeApp` 注册实现，避免 `app ↔ module` 循环依赖。

### 目录结构

```
FridgeRecipeApp/
├── app/                                  # 主应用（UI + 业务 + 数据）
│   └── src/main/
│       ├── java/com/example/fridgerecipeapp/
│       │   ├── FridgeApp.kt               # Application：注册提醒数据源、按开关调度 Worker
│       │   ├── ai/DeepSeekClient.kt       # DeepSeek 调用与 JSON 解析
│       │   ├── dao/                       # 5 个 DAO
│       │   ├── database/                  # AppDatabase、Converters
│       │   ├── entity/                    # FridgeFood / Recipe / FavoriteRecipe / FoodUsedRecord / ShoppingItem
│       │   ├── repository/                # FridgeRepository（含清单入库）、RecipeRepository（含匹配打分）
│       │   ├── ui/                        # MainActivity + 4 个 Fragment + 2 个 Adapter
│       │   ├── util/                      # DateUtils、Expiry、IngredientMatcher、Prefs、Usage、ShelfLife
│       │   └── viewmodel/                 # AppViewModelFactory、FridgeViewModel、RecipeViewModel
│       ├── assets/recipes.json            # 内置 18 道菜谱
│       └── res/                           # layout / drawable / values / menu
└── module_reminder/                       # 伴生模块 P3（library）
    └── src/main/java/com/example/module_reminder/
        ├── ReminderContract.kt            # 数据源契约 + 注册表
        ├── ReminderManager.kt             # 通知渠道、通知发送/取消
        ├── ExpiryReminderWorker.kt        # 每日巡检 Worker
        └── ReminderScheduler.kt           # 周期任务调度 / 取消 / 立即执行
```

## 三、数据库表结构

| 表 | 主键 | 关键字段 |
| --- | --- | --- |
| `foods`（FridgeFood） | `id` | `foodName`、`category`、`stockNum`、`unit`、`inTime`（入库日期）、`expireTime`（到期日期）、`remark`、`addedTime` |
| `recipes`（Recipe） | `id` | `name`、`category`、`ingredients`（List<String>，`\u001F` 拼接）、`amounts`、`steps`、`minutes`、`difficulty`、`fromAi`、`aiReason` |
| `favorite_recipes`（FavoriteRecipe） | `recipeId` | `recipeName`、`savedAt` |
| `food_used_records`（FoodUsedRecord） | `recordId` | `foodId`、`foodName`、`useNum`、`useTime`、`remark` |
| `shopping_item`（ShoppingItem） | `id` | `name`、`done`（是否已买到）、`source`（手动添加 / 来自菜谱）、`addedTime`；同名唯一（加入时查重） |

> 到期状态不落库，由 `Expiry` 按 `expireTime` 与“今天”实时计算，避免数据过期问题。

## 四、两个核心算法

### 1. 过期状态（util/Expiry.kt）

| 剩余天数 | 状态 | 标签 |
| --- | --- | --- |
| `daysLeft < 0` | `EXPIRED` | 红色“已过期 N 天” |
| `0 ≤ daysLeft ≤ 3` | `URGENT` | 橙色“临期 · 还剩 N 天” |
| `daysLeft > 3` | `FRESH` | 绿色“新鲜 · 还剩 N 天” |

### 2. 本地匹配打分（RecipeRepository.localMatches）

1. 菜名主料逐个比对冰箱现有食材（`IngredientMatcher`）。
2. **常备调料豁免**：盐、生抽、油、蒜、葱、姜等视为家里常备，缺失不计入扣分。
3. **同义词归一**：番茄/西红柿、土豆/马铃薯/洋芋、鸡蛋/蛋、青椒/尖椒、包菜/卷心菜、黄瓜/青瓜、花菜/西兰花等映射到同一组，避免“有西红柿却推荐番茄炒蛋失败”。
4. 打分排序：`命中率` 优先，能全做的菜谱置顶；命中率相同时，收藏菜谱加权、烹饪时间短的优先。

### 3. AI 推荐（ai/DeepSeekClient.kt）

- 请求：`POST https://api.deepseek.com/chat/completions`，`model=deepseek-chat`，`temperature=0.6`，`max_tokens=2000`。
- 提示词：把“冰箱现有食材 + 口味偏好”写入，要求返回**纯 JSON 数组**，字段固定为 `name/category/ingredients/amounts/steps/minutes/difficulty/reason`。
- 解析容错：剥离 ```json 围栏、截取首个 `[ ... ]`；解析失败或 HTTP 非 200 时抛出中文错误信息，卡片上直接显示，不影响本地推荐。
- 写入：AI 菜谱 `fromAi=true`，id 从 20000 起，重复生成时先清理旧 AI 菜谱。
- Key 配置两种方式：App 内「我的 → DeepSeek 大模型」填写（存 SharedPreferences），或在 `local.properties` 写 `DEEPSEEK_API_KEY=sk-xxx` 由 `BuildConfig` 注入。

## 五、通知提醒中心（P3）

- 渠道：`fridge_expiry_channel`，“食材过期提醒”，`IMPORTANCE_DEFAULT`，通知 id `2001`。
- Worker：`ExpiryReminderWorker` 取 3 天内到期与已过期食材，汇总成一条 BigText 通知（“已过期 X 项，临期 Y 项：A、B、C”）；无临期食材则主动取消通知；无通知权限时静默跳过。
- 调度：`ReminderScheduler.scheduleDaily(hour)` 创建唯一周期任务 `expiry_reminder_daily`，`initialDelay` 计算到下个整点；关闭开关即 `cancel`；`runOnceNow()` 供演示/测试。
- 解耦：宿主 `FridgeApp` 在 `onCreate` 中 `ReminderRegistry.dataSource = ...`，模块本身不认识 Room。

## 六、构建与运行

前置：Android Studio（自带 JBR 25 即可，无需额外 JDK）、Android SDK（compileSdk 36 自动下载）、一个 API 34+ 模拟器。

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
cd D:\FridgeRecipeApp
.\gradlew.bat :app:assembleDebug --console=plain
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.example.fridgerecipeapp/.ui.MainActivity
```

模拟器排查（画面全黑但 app 其实在跑时）：

- 先确认 app 活着：`adb shell pidof com.example.fridgerecipeapp`，有 PID 就说明没崩。
- 黑屏多半是设备灭屏/锁屏：`adb shell input keyevent KEYCODE_WAKEUP` 再 `adb shell input keyevent 82`，画面立刻恢复。
- 渲染用 `-gpu host` 最稳（AVD `config.ini` 已固定 `hw.gpu.mode=host`）；`swiftshader_indirect` 在 CPU 吃紧时容易出现黑屏/白屏。
- Studio 构建报 `AAPT2 Daemon startup failed / Process unexpectedly exit` 是内存不足，把 `gradle.properties` 的 `-Xmx` 降到 512m、关掉模拟器再构建即可。

工程约定（改版本前务必看）：

- `AGP 9.3.0` 内置 Kotlin，**不要再 apply `org.jetbrains.kotlin.android`**，也不要写 `kotlin { compilerOptions }`，否则报 `Cannot add extension with name 'kotlin'`。
- 因 AGP 内置 Kotlin，必须保留 `gradle.properties` 中的 `android.disallowKotlinSourceSets=false`，KSP 才允许使用 `kotlin.sourceSets` DSL（构建会打 experimental 警告，属正常）。
- `compileSdk = 36`：`recyclerview 1.4.0 / work 2.10.2 / core 1.16.0 / activity 1.10.1` 要求 ≥35。
- 依赖仓库使用 aliyun + tencent-nexus + google + mavenCentral；`mirrors.tencent.com/maven/google` 是失效路径，别用。

## 七、实测记录（模拟器 Medium_Phone · 1080×2400 · API 36）

> 过程截图见 `docs/screenshots/`；设计说明与验收对照见 `docs/项目方案说明书.md`。

| 用例 | 操作 | 结果 |
| --- | --- | --- |
| 冷启动 | 安装后启动 MainActivity | 正常进入“我的冰箱”，无崩溃 |
| 必做① 入库 | 新增 Tomato，蔬菜 1 份，入库 2026-11-19，保质期 7 天 | 自动显示预计到期 2026-11-26；列表出现卡片，绿色“新鲜 · 还剩 7 天”，在库食材=1 |
| 必做① 临期 | 新增 Milk，保质期 2 天 | 橙色“临期 · 还剩 2 天”，临期统计=1 |
| 必做① 记录使用 | Milk → 记录使用 → 全部用完 | 库存扣减并自动移除，统计归零 |
| 必做② 本地推荐 | 进入“推荐”页 | 共 18 道菜谱，每张卡显示“已有 x/y 种主料、还缺 …”与匹配进度条 |
| 必做② 过滤 | 打开“只看能做的” | 无全命中菜谱时展示空态提示，关闭后恢复 |
| 自选 A 收藏 | 星标“凉拌黄瓜” → 打开详情 → “取消收藏” | 收藏页立即出现该菜谱，星标转为实心 |
| 自选 C 缺料加清单 | 推荐页打开「蛋炒饭」→「缺料加清单」 | 提示“已加入 2 项到买菜清单”，冰箱页角标变「清单 2」 |
| 自选 C 清单管理 | 冰箱页「清单」→ 勾选已买到 | 勾选项自动沉到下方并加删除线，统计变“待买 1 项 · 已买到 1 项”，入库按钮由灰变绿 |
| 自选 C 一键入库 | 点「把已买到的放进冰箱」 | 提示“已把 1 项买到的东西放进冰箱”；冰箱出现「鸡蛋 · 蛋类 · 1 份 · 到期 2027-01-08（30 天）」，在库食材 1 |
| 自选 C 去重 / 移除 | 手输 milk 两次 → 点条目 X | 第二次提示“这些食材已经在清单里了”；移除提示“已从清单移除「milk」” |
| 自选 B++ 阈值联动 | 「我的」把临期判定从 3 天改为 5 天 | 提示“已改为：5 天内算临期”，数据信息变“临期 2”；回到冰箱页西红柿（还剩 4 天）由绿色“新鲜”变橙色“临期”，统计卡临期=2 |
| 自选 B++ 阈值回落 | 同一会话内把 5 天改回 1 天 | 回到冰箱页立即恢复：临期=1，西红柿变回“新鲜 · 还剩 4 天”，无需重启应用 |
| 自选 D 健康度 | 在库 2 项、临期 2 项时看冰箱页 | 评分 84「基本正常」，提示“有 2 样临期，这两天安排掉”，进度条 84% |
| 自选 D 分数联动 | 把「西红柿」保质期从 5 天改为 30 天 | 临期降到 1 项，评分实时变 92「状态良好」，提示改为“继续保持，优先吃掉快到期的” |
| 自选 D 点击跳转 | 点健康度评分条 | 自动选中「临期」chip、统计卡临期高亮，列表只剩临期食材（有过期时优先跳「已过期」） |
| 自选 E 建议自动填 | 点 FAB 新增食材，分类保持「蔬菜」 | 保质期自动变 5，提示行显示「「蔬菜」通常可存 5 天 · 点这里填入」，预览“2026-12-20” |
| 自选 E 一键填入 | 把保质期手改成 30，再点提示行 | 保质期回到 5，预览变 2026-12-20 |
| 自选 E 不覆盖手改值 | 编辑 Milk 把保质期改成 20 保存，再打开编辑 | 仍显示 20、预览 2027-01-04，不被建议值改回 |
| 自选 E 分类空回退 | 编辑食材清空分类框 | 提示行变回灰色默认文案「填写分类后这里会给出建议（蔬菜 5 / 肉类 3 / 蛋奶 7）」 |
| 自选 F 同名提示 | 已有「Milk 2 份 / 到期 12-21」，再新增 Milk 3 份保存 | 弹「冰箱里已有「Milk」」：现有 2 份、本次 3 份、合并后 5 份，到期按较早的 12-21 计算 |
| 自选 F 合并数量 | 点「合并数量」 | 提示“已合并：Milk 共 5 份”，列表仍只有一条 Milk「蔬菜 · 5 份」，在库条数不变 |
| 自选 F 分开保存 | 再新增 Milk 1 份，在确认框点「分开保存」 | 提示“已添加「Milk」”，列表出现两条 Milk（5 份 + 1 份），在库 4 |
| 自选 G 撤销恢复 | 删除「西红柿」后点 Snackbar 的「撤销」 | 提示“已恢复「西红柿」”，列表回来一条西红柿（2 个，入库 12-12 / 到期 12-17），在库恢复 3 |
| 自选 G 不撤销则真删 | 删除后什么都不点等 Snackbar 消失 | 记录确实被删除，在库条数减少 1 |
| 自选 H 左滑删除 | 把「西红柿」卡片从右往左滑走 | 条目立即消失，在库 3→2、已过期 2→1，底部弹「已删除「西红柿」· 撤销」 |
| 自选 H 滑动撤销 | 左滑删掉后点 Snackbar 的「撤销」 | 提示“已恢复「西红柿」”，条目带原入库 12-12 / 到期 12-17 回到原位，在库恢复 3 |
| 自选 H Studio 运行 | 在 Android Studio 点 Run 部署到 Medium Phone | Gradle 构建通过、DeltaInstall 成功、app 自动启动；再左滑「西红柿」同样在库 3→2、健康度 52→72、弹「已删除「西红柿」· 撤销」 |
| 自选 I 默认到期排序 | 打开冰箱页 | 顺序为酸奶（到期 12-14）→ 西红柿（12-17）→ Milk（12-21），最早到期排最前 |
| 自选 I 最近入库 | 点搜索框右侧排序按钮 | Toast「排序：最近入库」，Milk（入库 12-16）升到第一，酸奶与西红柿（均 12-12）保持原相对顺序 |
| 自选 I 名称排序 | 再点一次排序按钮 | Toast「排序：名称排序」，顺序变为 Milk → 西红柿 → 酸奶（按名称字母/字符升序） |
| 自选 I 循环回落 | 第三次点排序按钮 | Toast「排序：到期优先」，列表回到酸奶 → 西红柿 → Milk；排序在「已过期」筛选下也不影响筛选结果本身 |
| 自选 I Studio 运行 | Studio 点 Run 部署到 Medium Phone（`-gpu host`） | Gradle 构建成功、Deploy APK 成功，模拟器窗口内界面完整显示，排序按钮位于搜索框右侧，三次点击顺序与 Toast 均正确 |
| 自选 J 出现清空键 | 搜索框输入「m」 | 框内末尾浮出 × 按钮，列表只剩 Milk；清空（空框）时 × 自动隐藏 |
| 自选 J 一键清空 | 点 × | 关键词清空、键盘收起、× 消失，列表回到三条且顺序不变 |
| 自选 J 空态跟随 | 输入「zzz」 | 显示“没有找到与「zzz」相关的食材 / 换个关键词试试”，继续改字符时文案同步更新（曾出现只显示首个字符的问题，已修） |
| 自选 J 回归 | 清空后点排序按钮 | 排序仍正常循环，Toast 与上一次功能一致，未受影响 |
| 自选 K 初始计数 | 打开冰箱页 | chip 显示「全部 3 / 临期 1 / 已过期 2 / 新鲜 0」，与顶部统计卡一致 |
| 自选 K 筛选联动 | 点「已过期 2」 | chip 高亮、顶部「已过期」卡同步高亮，列表只剩酸奶与西红柿（2 条） |
| 自选 K 数量联动 | 左滑删掉「酸奶」 | 「全部 3→2」「已过期 2→1」实时变化，健康度 52→72；恢复数据后回到 3/1/2/0 |
| AI 无 Key | 未配置 Key 点“用 AI 生成菜谱” | 弹窗提示去「我的」填写，本地推荐仍可用 |
| AI 有 Key | 填测试 Key 调 DeepSeek | 真实请求发出，返回 HTTP 401 并在卡片中文提示“Authentication Fails…”，未崩溃（换成有效 Key 即出菜谱） |
| P3 通知 | 我的 → 立即生成一条提醒（测试） | 通知栏出现“有 1 种食材即将过期：已过期 0 项，临期 1 项：Milk…” |
| 主题一致性 | 全页面巡检 | Chip、底部导航选中态为绿色系，对话框白底 |

## 八、演示脚本（约 4 分钟）

1. 「我的冰箱」空态 → 讲解入库要填的三件事（入库日期 / 保质期 / 自动算到期）。
2. 新增“西红柿 + 鸡蛋 + 牛奶（保质期 2 天）”→ 展示绿/橙两色状态与顶部统计。
3. 切「推荐」：先讲本地匹配（有西红柿鸡蛋 → 番茄炒蛋 100% 命中，牛奶不参与）。
4. 点「用 AI 生成菜谱」，选口味“清淡少油”→ 生成 3 道 AI 菜谱，卡片带 AI 徽标与推荐理由。
5. 星标一道菜 → 切「收藏」展示。
6. 返回推荐页打开「蛋炒饭」→「缺料加清单」→ 回冰箱页点「清单」，勾选已买到 → 「把已买到的放进冰箱」，展示缺料→入库闭环（分类和保质期自动带出）。
7. 切「我的」：开关每日提醒 → 点“立即生成一条提醒（测试）”，下拉通知栏看汇总通知。
8. 收尾讲架构：MVVM 分层 + Room 5 表 + WorkManager + 模块解耦（P3 独立 Module）。

## 九、已知限制 / 可扩展

- DeepSeek 需要有效 API Key；无 Key 时仅本地推荐（不影响必做项）。
- 菜谱库为 18 道内置数据，可继续扩充 `assets/recipes.json`（同结构即可追加）。
- 提醒时间为每天一个整点，可按需扩展为多个时段或“到期当天额外提醒”。
- 食材数量为小数 + 单位字符串（份/个/克），换算规则可按业务再细化。
