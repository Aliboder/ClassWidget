# 课表组件（ClassWidget）

把课表变成 Android 桌面小组件的小 App：导入教务导出的 ICS（或小程序的 6 位配对码），桌面上直接看今天上什么课、还有多久下课。

- **只支持 Android**（依赖 App Widget）
- **数据只存本机**：没有账号、没有云端存储；配对码只是一次性的搬运通道（5 分钟过期、取走即删）
- **首页、桌面组件和编辑预览**沿用微信小程序时间线的玻璃卡片、时间胶囊和主题色。
- **深浅色**可以跟随系统或手动选择。组件在桌面进程中加载，由 `WidgetPalette` 显式指定颜色。

## 功能

### 桌面小组件

- **日期和周次**。今天的日期栏使用主题色。周次从 ICS 顶层的 `X-CW-SEMESTER-START` 开始计算，旧文件缺少该字段时用最早一节课所在周的周一。
- **现在标线**。按当前时间显示距上课或下课的时长。手动日程用「距下一项日程」和「距结束」，全天日程不参与倒计时。
- **课程卡**。沿用小程序的渐变底、玻璃卡片、时间胶囊、虚线和身份标签。进行中的课程有课程色描边，填充宽度随进度变化。考试采用红色衬底，日程用紫色标签。
- **未来课程**。默认显示今天剩余的课程。启用后按剩余高度接续未来的课，跨天时补日期栏，最多显示六张完整卡片。
- **尺寸**。375dp 宽对应小程序 750rpx，基准卡片宽 343dp、高 55.95dp。按启动器给出的各组宽高独立布局，首卡放不下时才按高度缩小。
- **预览**。编辑器和桌面共用 `WidgetRenderer`。系统添加面板使用 `widget_preview.xml` 的静态样例，随系统切换深浅色。

调整外观时，对照小程序的 `components/views/timeline`、`components/ui/glass`、`components/ui/time-pills` 和 `styles/tokens.wxss`。尺寸在 `WidgetTokens`，色值在 `WidgetPalette`。渐变、投影、进度和描边由 `TimelineSurface` 绘制，标题、时间和地点仍由 Android 原生文字控件排版。

### App 内

- **时间线首页**同时展示当前课程、下课倒计时和下一节的时间、名称与地点。课间突出即将开始的课程，跨天时带日期。「过去 N 天」按学期开始日至昨天的自然日计数，周末和空课日也计入，展开时无课日期标注「无安排」。从今天起可查看两周内的安排。
- **组件样式**固定显示预览，横屏时把预览放到左侧。可以切换真实和示例课表，分组调整外观、内容、字号和尺寸。在「尺寸」里可以手动校准或恢复自动适配。点「保存并应用」后同步桌面，主题模式与主题色也会应用到首页。
- **添加与刷新**可在样式页右上角申请添加组件。手动刷新入口在首页右上角「更多」菜单里。
- **导入**：6 位配对码（自动读剪贴板）或本机 `.ics` 文件；也可以从文件管理器「用其他应用打开」
- **写入系统日历**：自建本地日历「袁同学课表」，三阶段向导（选提醒 → 确认 → 结果）
- **检查更新**每次打开 App 或从后台返回时读取 `apk?meta=1`。发现新版本会弹窗，切换页面和旋转屏幕不会重复弹。点「稍后」后可通过首页右上角「升级」或「更多 → 检查更新」再次查看。自动检查失败时保留之前的升级提示。只有点「立即更新」才下载并调用系统安装器。

## 从源码构建

需要 JDK 17 与 Android SDK（compileSdk 36）。

```sh
./gradlew testDebugUnitTest      # JVM 单元测试
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease        # 生成未签名的发布包
```

Release 构建已开启 DEX 压缩。分发前，用 Android SDK Build Tools 的 `zipalign` 对未签名包做 Zopfli 压缩与对齐，再用原证书签名。以下命令假设 Build Tools 已加入 PATH。

```sh
zipalign -z 4 app/build/outputs/apk/release/app-release-unsigned.apk app/build/classwidget-aligned.apk
# 设置 KEYSTORE 和 SIGNED_APK 分别指向原密钥库和签名包输出路径
apksigner sign --ks "$KEYSTORE" --out "$SIGNED_APK" app/build/classwidget-aligned.apk
zipalign -c 4 "$SIGNED_APK"
apksigner verify --print-certs "$SIGNED_APK"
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