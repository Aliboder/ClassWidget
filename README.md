# 课表组件（ClassWidget）

把课表变成 Android 桌面小组件的小 App：导入教务导出的 ICS（或小程序的 6 位配对码），桌面上直接看今天上什么课、还有多久下课。

- **只支持 Android**（依赖 App Widget）
- **数据只存本机**：没有账号、没有云端存储；配对码只是一次性的搬运通道（5 分钟过期、取走即删）
- **视觉口径 = 小程序时间线的等比例放缩**：组件画的就是「时间线视图的一个日期段」，所有尺寸 = 小程序 rpx ÷ 2 × s（s = 组件宽 / 375），改数字前先看 `WidgetTokens` 里的出处注释
- **深浅色**：App 跟随系统 / 可选浅深（`design/ThemeMode`）；组件在桌面进程 inflate，`values-night` 不管用 ⇒ 颜色由 `design/WidgetPalette` 显式下发

## 功能

### 桌面小组件

一个日期段，布局结构沿用原来的段头 / 现在标线 / 课程卡；**视觉样式唯一基准是课表组件 App 主页面时间线（`TimelineAdapter` + `cw_colors`）**：

- **段头**：`12月8日 | 周二 ……… 第12周`，今天那行走主色。周次 = `(本地零点(日期) − 本地零点(semesterStart)) / 7 天 + 1`；`semesterStart` **取 ICS 顶层的 `X-CW-SEMESTER-START`**（VCALENDAR 级，不是 VEVENT 内）。旧文件缺该属性时才退回最早一节课所在周的周一。
- **现在标线**：`● ────── [距下节课 38 分钟] 现在 7:51`（进行中时换成「距下课」）
- **课程卡（实色时间线，7.37）**：纯白 / 深色 `surface` 卡面 + 1dp `card_ring`；开始胶囊 = 课程色 30% 与 surface 的实色混色、结束胶囊 = `cw_sunken` 实色；课名 + 状态标/来源标（`surface` 实色底 + 身份色描边）+ 地点·教师
- **进行中**：整卡保持 `surface` 实底，**只换成 1dp 主色描边**；不画进度填充、不画课程色环、没有玻璃渐变 / sheen / 模糊等额外高亮
- **考试**：`danger_container` 实色整卡 + 红字红标 + `card_ring`；**日程**用紫色身份标
- 今天没课 / 上完了 → 一行居中灰字；开「未来课程」时**按剩余高度往下接**（跨天补一个段头，与主页面的按天分节一致）
- 卡宽高比恒定（343 : 56.45 dp，与主页面一致），高度只决定能放几张整卡，**绝不拉伸**

### App 内

- **时间线首页**：Hero 卡（日期 / 第几周 / 距上课或距下课 / 进行中摘要）+ 与小程序同款的按天分段
  （段头 = `12月8日 | 周二 ……… 第2周`，今天段里插一条「现在」标线，卡片带状态标 + 来源标、地点/教师图标）
- **样式编辑器**：预览尺寸 / 主题（跟随系统·浅·深 + 8 色强调色）/ 内容（未来课程·身份标签）/ 外观（不透明度）/ 字号（统一或五类分别调）；预览用的就是桌面上那套渲染代码
- **导入**：6 位配对码（自动读剪贴板）或本机 `.ics` 文件；也可以从文件管理器「用其他应用打开」
- **写入系统日历**：自建本地日历「袁同学课表」，三阶段向导（选提醒 → 确认 → 结果）
- **检查更新**：`apk?meta=1` 取版本元数据，下载后走系统安装器

## 从源码构建

需要 JDK 17 与 Android SDK（compileSdk 36）。

```sh
./gradlew testDebugUnitTest      # 90 条单测
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease        # R8 后约 250 KB
```

### 版本号规则

`versionCode = YYMMDD × 100 + 当天序号`（自动按日期算，可用 `-PbuildSeq=2` 当天发第二版、`-PversionCode=` 固定）；`versionName` 在 `version.properties`。

## 目录结构

```text
app/src/main/java/com/aliboder/classwidget/
├─ core/     纯逻辑：模型 / 日期 / 倒计时（无 android.*，可 JVM 单测）
├─ design/   设计系统：Theme / WidgetPalette（组件配色）/ CourseColors / 圆角资源
├─ ics/      ICS 解析（折行 / 时区 / RRULE / 文本兜底）
├─ sync/     配对码协议 / 版本检查 / 下载安装
├─ data/     课表与样式存储（原子写 + schema 迁移）
├─ widget/   闹钟与刷新计划（RefreshPlanner 纯函数 + AlarmScheduler）
├─ widget2/  组件渲染：Controller(编排) → Metrics(尺寸) → Builder(纯状态) → Renderer(RemoteViews) + Tokens(唯一尺寸表)
├─ calendar/ 写入系统日历（增量 insert/update/delete + sessionKey 映射）
└─ ui/       页面：timeline / style / pair / calendar / update / common
```

## 文档

- `docs/重做计划.md` —— 重做的目标、阶段与验收（含视觉对齐这一轮）
- `docs/组件调试指南.md` —— 模拟器闭环、尺子、三条不变量
- 主仓库 `docs/课表组件App重做方案.md` —— 目录架构与视觉规范（含设计稿）
- 主仓库 `docs/课表组件发版清单.md` —— 发版与更新检查的部署步骤

## 声明

个人自用工具，非官方。课表数据只存在手机本地；配对码通道为临时传输，5 分钟自动销毁、取走即删。