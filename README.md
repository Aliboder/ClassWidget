# 课表组件（ClassWidget）

把课表变成 Android 桌面小组件的小 App：导入教务导出的 ICS（或小程序的 6 位配对码），桌面上直接看今天上什么课、还有多久下课。

- **只支持 Android**（依赖 App Widget）
- **数据只存本机**：没有账号、没有云端存储；配对码只是一次性的搬运通道（5 分钟过期、取走即删）
- **深浅色同源**：颜色只定义在 `values/` 与 `values-night/`，组件与页面都靠资源切换，代码里没有 `if (isDark)`

## 功能

### 桌面小组件

- 今天的时间线：左轴竖线串起节点，节点颜色 = 课程色（与小程序同一套哈希）
- **只有进行中的那节课亮着**：淡色底 + 进度条 + 右上角「距下课 23 分」——倒计时由系统 `Chronometer` 自己走，**不需要每分钟唤醒**
- 尺寸 2×2 / 4×2 / 4×4 / 平板四档，行数与字号自动分档；考试项用红色节点并在副行标「考试」
- 今天没课 / 上完了 → 空态 + 「下一节 明天 8:30 数据结构」

### App 内

- **时间线首页**：Hero 卡（日期 / 第几周 / 距上课或距下课 / 进行中摘要）+ 按天分组的课程卡
- **样式编辑器**：预览尺寸 / 主题（跟随系统·浅·深 + 8 色强调色）/ 内容（地点·教师·未来课程·身份标签）/ 外观（圆角 4 档 + 不透明度 4 档）；预览用的就是桌面上那套渲染代码
- **导入**：6 位配对码（自动读剪贴板）或本机 `.ics` 文件；也可以从文件管理器「用其他应用打开」
- **检查更新**：`apk?meta=1` 取版本元数据，下载后走系统安装器

## 从源码构建

需要 JDK 17 与 Android SDK（compileSdk 36）。

```sh
./gradlew testDebugUnitTest      # 49 条单测
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease        # R8 后约 250 KB
```

### 版本号规则

`versionCode = YYMMDD × 100 + 当天序号`（自动按日期算，可用 `-PbuildSeq=2` 当天发第二版、`-PversionCode=` 固定）；`versionName` 在 `version.properties`。

## 目录结构

```text
app/src/main/java/com/aliboder/classwidget/
├─ core/     纯逻辑：模型 / 日期 / 倒计时（无 android.*，可 JVM 单测）
├─ design/   设计系统：Theme / Rpx / 课程色 / 圆角资源
├─ ics/      ICS 解析（折行 / 时区 / RRULE / 文本兜底）
├─ sync/     配对码协议 / 版本检查 / 下载安装
├─ data/     课表与样式存储（原子写 + schema 迁移）
├─ widget/   组件：State(纯) → Builder(纯) → Binder(RemoteViews) + 刷新计划 + 闹钟
└─ ui/       页面：timeline / style / pair / common
```

## 文档

- `docs/重做计划.md` —— 本次重做的目标、阶段与验收
- 主仓库 `docs/课表组件App重做方案.md` —— 目录架构与视觉规范（含设计稿）
- 主仓库 `docs/课表组件发版清单.md` —— 发版与更新检查的部署步骤

## 声明

个人自用工具，非官方。课表数据只存在手机本地；配对码通道为临时传输，5 分钟自动销毁、取走即删。
