# 0.4.0 完成记录（2026-12-16）

任务：① 自动对齐；② 界面重设计，平台切换更方便、房间号输入更方便。

## 关于子代理

运行环境实际提供 subagent / subagent_fork 调度工具（位于 globalThis.tools；直接写 tools.subagent 时曾被本地同名变量 tools="D:\\Android\\tools" 遮蔽，导致误判为不可用）。0.4.0 前端优化是在误判期间由主代理直接完成的；后续可正常委派子代理。

## 界面改动（DualLiveUi.kt 全量重写）

- 新深色主题：渐变头部、品牌色、圆角玻璃卡片、统一间距；首页主按钮改为渐变胶囊。
- 平台 Chip：每路来源卡有 B站/斗鱼/虎牙/抖音/直链 五个可选 Chip（水平滚动兼容窄屏），选中态品牌色；切平台后提示、前缀徽标、键盘类型随之变化（数字键盘用于房间号）。
- 房间号输入：单行大输入框，仅显示短前缀徽标；右侧一键清空；下方“粘贴”按钮读取剪贴板并自动识别平台（检测 live.bilibili.com / douyu.com / huya.com / douyin.com / http(s)），输入/粘贴链接也会自动切 Chip；保留“填入测试直链”。
- 平台选择持久化：ViewModel 新增 AppUiState.pictureKind/commentaryKind 与 setSourceKind(slot, kind)；clearInputs 重置为 BILIBILI；SourceCard 通过 LaunchedEffect(pane.input, kind) 与外部输入同步，避免清空后仍停留在旧平台（真机曾出现该 bug，已修复并验证）。
- 播放页：新顶栏（返回、标题、分屏徽标、弹幕开关及条数、重新载入）；新增 AlignmentBar（“自动对齐”按钮 + 进度百分比/进度条 + 状态文字/图标）；PaneView 在 AndroidView factory/update 调用 vm.attachPlayerView(slot, view) 供 PixelCopy 采样；保留弹幕飘屏、全屏、音量、手动延迟。

## 自动对齐实现

- 新文件 AutoAligner.kt：dHash（64 位，中央 68% 区域 9×8 灰度水平梯度）+ estimate() 在 ±10s、500ms 步长搜索最佳匹配时差，要求匹配≥3帧、置信度≥25%，并列候选判不可靠。
- LiveViewModel：attachPlayerView、startAutoAlign、captureHash（PixelCopy 取 Surface 到 64×64 Bitmap）、applyAlignment；AppUiState 新增 alignmentBusy/alignmentStatus/alignmentProgress；HLS 通过 LiveConfiguration 调整延迟，FLV 临时降速。
- 关键修正：HLS 直播始终显式设置 targetOffsetMs = BASE_LIVE_OFFSET_MS(6000) + delaySec*1000，max 70000。之前 0.0s 时未设置 LiveConfiguration（走 HLS 默认偏移），>0 时又显式给较小偏移，导致手动延迟方向不线性（真机曾观察到解说反而领先 2.5s）。加基准后真机验证：解说 3.5s、画面 0.0s 时，自动对齐正确报告“画面快约 3.0 秒，已延后画面 3.0 秒并重新缓冲”，画面延迟变为 3.0s；第二次点击报告“两路已基本对齐（偏差约 0.0 秒）”。
- 单元测试 AutoAlignerTest 5 项全部通过；修复了量化负数舍入 bug（用 Math.round）及测试中汉明距离期望值笔误。

- 鲁棒性增强：AutoAligner 在画面哈希去重数 <5 时判为不可靠（拒绝静态预告卡误报），新增 mostlyStaticContentIsRejected 测试，AutoAlignerTest 共 6 项；DouyuDanmakuClient 抽出纯 STT chatmsg 解析函数并新增离线单测，斗鱼联网测试改为断言握手连接（避免午间冷场误报），全套 25 项通过（另将虎牙测试拆为离线 Tars 聊天体解析 + 联网注册握手两项，避免冷场偶发失败）。

## 真机验证（平板 DBY-W09，HarmonyOS 4.2.0.213）

- 0.4.0 安装/冷启动正常，首页显示 MVP 0.4，无崩溃。
- 平台切换与数字输入：解说卡点“斗鱼”→提示“输入斗鱼房间号”，输入 9999 成功；画面卡点“抖音”→提示变化；清空地址后复位 B站。
- 自动对齐：B站房间 545068（德云色，实时游戏直播）两路同房间；解说手动 3.5s；第一次对齐：画面快约 3.0s → 画面延迟 3.0s；第二次：两路已基本对齐（偏差约 0.0 秒）。截图 tools/align-gaming.png、tools/align-gaming-second.png。
- 注意：房间 6（预告静态卡）或 31372993（画面变化小）等低运动内容在旧构建曾误报“已基本对齐 0.0 秒”；最终构建已加入静态场景拒绝（哈希去重数 <5 返回不可靠），建议在真实动态直播上使用自动对齐。
- 当前平板已清空数据回到干净首页。

## 文件

- dist/DualLive-0.4.0.apk（13.37 MB）、DualLive-0.4.0-debug.apk（19.63 MB）；旧 0.3.0 包已移除。
- README.md 已更新为 0.4.0 说明；install-via-adb.bat 指向 0.4.0。
- 新截图：dist/screenshots/home.png、home-platforms.png、auto-align.png、auto-align-aligned.png；四平台弹幕截图保留。


---

# 0.5.0 增量记录（2026-12-16）

任务：① 画面/解说两个模块改成可缩放的小按钮卡片，点击展开、再点收起；② 新增收藏直播间与收藏栏。

## 实现

- ViewModel：新增 FavoriteRoom(id, platform, room, label)；AppUiState.favorites；从 SharedPreferences 键 favorites_json 读写 JSONArray；draftFrom 解析当前输入为平台+房间；toggleFavorite / removeFavorite / applyFavorite / favoriteIdFor；直播源解析成功后 updateFavoriteTitle 用直播间标题更新收藏显示名（截断 18 字）。
- DualLiveUi：HomeScreen 增加 pictureExpanded/commentaryExpanded（默认 false）与 favoriteTarget；FavoritesBar（收藏栏标题、数量、填入到 画面/解说 切换、横向收藏 Chip、× 移除、空状态提示）；SourceCard 改为头部小按钮 + AnimatedVisibility(expandVertically/shrinkVertically + fade) 展开内容；头部显示来源摘要与展开/收起图标；展开卡片底部新增 ☆ 收藏/已收藏 按钮。点击收藏栏 Chip 调用 vm.applyFavorite 并自动展开对应模块。
- 版本：versionCode 5 / versionName 0.5.0，首页徽标 MVP 0.5。
- 注意：调试中发现自动化点击 Chip 偶发未切换（坐标因软键盘滚动变化）；后续重测在正确坐标下 Chip 切换正常，属测试脚本坐标问题，不是功能 bug。

## 真机验证（DBY-W09 / HarmonyOS 4.2.0.213）

- 折叠/展开：默认收起；点画面展开（出现 Chip/输入框/粘贴/填入测试直链/收藏），点收起后摘要显示“斗鱼 · 9999”。
- 收藏：斗鱼 9999 加入收藏栏；B站 9999 也曾加入，点 × 可移除；强制停止重启后收藏保留；切换填入目标为画面/解说分别点收藏 Chip，能自动展开对应模块并填入 douyu:9999，均显示“已收藏”。测试后已移除收藏、清空地址，平板停在干净首页。
- 截图：tools/home-0.5.0-clean.png、home-0.5.0-collapsed-fav.png、home-0.5.0-applied.png；已复制到 dist/screenshots。

## 文件

- dist/DualLive-0.5.0.apk（13.38 MB）、DualLive-0.5.0-debug.apk（19.66 MB）；旧 0.4.0 包已移除。
- README.md 已更新至 0.5.0；install-via-adb.bat 指向 0.5.0。


---

# 0.6.0 增量记录（2026-12-16）

任务：界面太臃肿，参考 Fy1Sync 桌面应用重做界面，可启动子代理修改。

## 参考调研
- 通过 CUA 启动 Fy1Sync（D:\xiazai\Fy1Sync\Fy1Sync.exe），读取可访问性树（实际结构：顶部浮层胶囊 chip“画面：未载入/解说：未载入”、底部紧凑 dock、居中 640px 的“添加直播间”窄列、单输入自动识别、恢复上次/收藏夹按钮），并用 Python ImageGrab+OCR 辅助确认。
- 分析其 CSS 令牌：ink #0D0D0F、panel #18181B、panel-2 #212125、smoke #161619C7、chalk #F3F0EA、ash #9A9893、ash2 #64635F、line 白 8%/15%、lock #6FD3A8、drift #F0B03F、tally #FF4D4D；r=10/7px；按钮 solid=chalk 底+ink 字、quiet=白 7% 底、glass=smoke；chip 高 34px 全圆角带状态点。只借鉴设计语言，未复制代码/素材/品牌字样。
- 调研后已关闭我们启动的 Fy1Sync 进程。

## 子代理修改
- 使用 globalThis.tools.subagent 派发 ui-slim，仅修改 DualLiveUi.kt（重写为约 1400 行），父代理未并发改该文件。
- 新界面：纯 Ink 背景居中窄列（≤780dp）；极简顶栏 + 0.6.0 小胶囊；收藏栏紧凑单行+横向胶囊；画面/解说 40dp 全圆角状态胶囊，默认收起，手风琴展开单个 #18181B 细边编辑面板；平台为 32dp 小胶囊（选中 chalk 实底）；单行 52dp 输入框；quiet 小按钮粘贴/测试直链/收藏；主按钮 44dp chalk 实底。播放页 smoke 顶栏、44dp 扁平自动对齐行、10dp 圆角视频面板、紧凑单色 dock 控件；保留全部 ViewModel 接线与 attachPlayerView、DanmakuLayer。
- 删除旧 Header/FeatureStrip/大渐变/彩色大卡片/长文案。

## 验证
- versionCode 6 / versionName 0.6.0；编译一次通过（kotlinc 独立编译+工程 Gradle 编译均通过）。
- 真机：首页极简布局正常；展开画面面板选斗鱼输入 9999 成功并收藏（收藏栏出现斗鱼 9999、按钮变已收藏）；切到解说胶囊自动收起画面并展开解说，选 B站输入 545068，开始同屏观看后两路（斗鱼 yyf + B站 德云色）均播放中，弹幕已连接·19 条；播放页自动对齐按钮触发进度并在不同内容时正确提示“两路画面差异过大或匹配不可靠，请手动微调延迟”；无崩溃。
- 测试后清空数据回到干净首页。截图 tools/home-0.6.0-final.png、home-0.6.0-expanded.png、home-0.6.0-favorite.png、player-0.6.0.png，已复制到 dist/screenshots。
- 文件：dist/DualLive-0.6.0.apk（13.38 MB）、DualLive-0.6.0-debug.apk（19.64 MB）；旧 0.5.0 已移除；install-via-adb.bat 指向 0.6.0；README 重写为 0.6.0。


---

# 0.7.0 增量记录（2026-12-16）

任务：0.6.0 参考 Fy1Sync 做得过于素/空，用户觉得“太丑了”，要求变好看但不要回到 0.5 的臃肿。

- 先派发子代理 ui-aurora 做“午夜极光”重设计，但该子代理完成时未写入任何文件（DualLiveUi.kt mtime 未变），父代理遂自行在 0.6.0 代码基础上完成视觉重做。
- 新主题：背景 #080A10 + 极光径向渐变（indigo/cyan/暖琥珀）+ 点阵；面板 #111621/#141B29，文本 #F4F6FB/#9AA6B8/#5E6A7C；强调渐变 #6D8BFF→#3EE0D0；画面暖琥珀 #FFB86B、解说青 #3EE0D0；成功 #4ADE80、错误 #FF7A7A。
- 首页改左右两栏、内容垂直居中（Column heightIn(min=maxHeight)+Arrangement.Center）：左栏 BrandPanel（渐变 Logo、标题+v0.7.0、标语、三行特性、MiniPreview 装饰卡）；右栏 HomeMainCard 玻璃卡（渐变底、白渐变细边、阴影）：FavoritesBar 彩色分段、SourceCapsule 60dp 彩色图标徽标卡片、SourceEditor 18dp 深色面板+品牌色平台胶囊+平台徽标输入框、渐变 54dp 主按钮。窄屏退化为单列紧凑品牌行+主卡。
- 播放页：顶栏玻璃渐变胶囊、自动对齐渐变圆角按钮+状态、PaneView 18dp 圆角+按 slot 主题色边框/状态点/来源标签/播放键/滑块/延迟步进/播放中胶囊、玻璃覆盖层；保留 attachPlayerView、DanmakuLayer 与全部逻辑。
- 版本 versionCode 7 / versionName 0.7.0；编译通过。
- 真机验证：首页渲染正常无崩溃；展开画面→斗鱼→输入 9999→收藏成功（斗鱼 9999，已收藏）；切到解说→B站 545068→开始同屏，两路播放中、弹幕已连接·12条；自动对齐采样到完成，不同内容正确提示不可靠；无崩溃。测试后清空数据回到干净首页。
- 截图：tools/home-0.7.0-final.png、home-0.7.0-expanded.png、home-0.7.0-favorite.png、player-0.7.0.png；已复制到 dist/screenshots。旧 0.6.0 包已移除。


---

# 0.8.0 增量记录（2026-12-16）

任务：新增设置界面（点击设置按钮进入）；为直播增加清晰度切换选项，选项来源为直播间链接/平台接口。

## 后端
- 新文件 StreamQuality.kt：StreamQuality(id,label,note,enabled) + QualitySelector.pick（显式选择优先，否则 AUTO=最高可用/MEDIUM=中位/LOW=最低，跳过 disabled）。
- ResolvedStream 增加 qualities/selectedQualityId/selectedQualityLabel；StreamResolver.resolve(raw, preferredQuality="AUTO", qualityId=null) 透传各平台解析器。
- B站：getRoomPlayInfo 按 qn 请求，解析 AVC codec 的 accept_qn/current_qn；qn 名称映射 10000 原画/400 蓝光/250 超清/150 高清/80 流畅；仅 current_qn 启用并标“当前可用”，其余标“需登录”禁用。匿名实测无论请求 qn 均为 250。
- 斗鱼：getH5PlayV1 支持 rate 参数；解析 multirates（原画2K60 rate0、蓝光4M rate4、超清 rate3、高清 rate2）；实测 rate3/2 生效，rate0 被服务端降级为 4，以返回 rate 为实际选中；按偏好可二次请求。
- 虎牙：解析 stream.vMultiStreamInfo（如 蓝光8M 8000/蓝光4M 4000/超清 2000/流畅 500）；非最高档在 FLV URL 追加 &ratio=<bitrate>；真机省流模式选中流畅并播放中。
- 抖音：解析 live_core_sdk_data.pull_data.options.qualities（标清 ld/高清 sd/超清 hd/蓝光 uhd/原画 origin，含分辨率/帧率），按 level 降序；从 stream_data.data[sdk_key].main.hls + &codec=VCodec 取地址；无 options 时回退 hls_pull_url_map。
- LiveViewModel：Screen 增加 SETTINGS；AppSettings(danmakuDefaultOn=true, preferredQuality="AUTO") 持久化；PaneState 增加 qualities/selectedQualityId/selectedQualityLabel/requestedQualityId；loadPane 用 settings.preferredQuality + requestedQualityId 解析并保存结果；changeQuality(slot,id) 重载该路并保留延迟；setInput/applyFavorite 重置房间级 quality 选择；startWatching 重置选择并应用弹幕默认开关；goSettings/setPreferredQuality/setDanmakuDefault/clearFavorites。
- QualitySelectorTest 6 项离线单测通过。

## 前端
- HomeScreen 右上角新增胶囊“设置”按钮（齿轮图标）→ vm.goSettings()。
- DualLiveApp 路由增加 Screen.SETTINGS → AuroraBackdrop + SettingsScreen。
- SettingsScreen：顶部返回/标题/版本 v0.8.0；播放设置卡（清晰度偏好三选项 自动/均衡/省流 + 弹幕默认开启自定义开关）、收藏管理卡（数量 + 清空全部收藏）、关于卡（版本/功能/设备/说明）。
- PaneView 顶部全屏按钮左侧新增“画质 · 当前清晰度”胶囊按钮，点击弹出 Material3 DropdownMenu：每项显示 label + note（码率/分辨率/帧率），当前项主题色+勾选，禁用项灰显并显示“需登录”；点击调用 vm.changeQuality。版本号全部更新为 0.8.0。

## 真机验证（DBY-W09 / HarmonyOS 4.2.0.213）
- 设置页渲染正常，返回首页正常。
- 设置“省流”+关闭“弹幕默认开启”→ 开始观看斗鱼 9999：顶栏“弹幕 关”，画质按钮“高清”（900 kbps），播放中。
- 打开斗鱼画质菜单：原画2K60 9496 kbps / 蓝光4M 4000 kbps / 超清 2000 kbps / 高清 900 kbps；点选蓝光4M 后重新解析播放，画质按钮变“蓝光4M”，播放中。
- 虎牙 441195 在省流偏好下初始即选中“流畅”（500 kbps，ratio 生效）并播放中；菜单列出 蓝光8M/蓝光4M/超清/流畅。
- 测试后清空数据，平板停在干净 0.8.0 首页（默认 AUTO + 弹幕开 + 无收藏）。

## 文件
- dist/DualLive-0.8.0.apk（13.41 MB）、DualLive-0.8.0-debug.apk（19.72 MB）；旧 0.7.0 已移除；install-via-adb.bat 指向 0.8.0；README 重写为 0.8.0。
- 截图 tools/home-0.8.0-final.png、settings-0.8.0.png、player-0.8.0-quality-menu.png、player-0.8.0-blue.png；已复制到 dist/screenshots。

---

# 0.9.0 增量记录（2026-12-16）

任务：继续添加画中画（Picture-in-Picture）功能。

## 实现
- AndroidManifest：MainActivity 增加 supportsPictureInPicture=true、resizeableActivity=true、configChanges=screenSize|smallestScreenSize|screenLayout|orientation|keyboardHidden|uiMode。
- MainActivity：新增 enterPip()（PictureInPictureParams 16:9，API31+ setSeamlessResizeEnabled(true)/setAutoEnterEnabled(false)，enterPictureInPictureMode）；onPictureInPictureModeChanged 更新 isInPipMode 并调用 vm.setPipMode；onUserLeaveHint 在 enteringPip/isInPipMode 时不暂停；新增 onStop 在非 PiP、非配置变化时 pauseAll；DualLiveApp 传入 onEnterPip 回调。
- LiveViewModel：AppUiState 增加 pipMode、pipSlot；新增 preparePip(slot)、setPipMode(enabled)。
- DualLiveUi：DualLiveApp 在 ui.pipMode 时直接渲染全屏黑底 PipPane（仅 PlayerView 视频 Surface，无控件/弹幕/标题）；正常播放页 PlayerTopBar 新增 PipButton（图标 PictureInPictureAlt，宽屏显示“画中画”文字，窄屏图标，contentDescription 画中画），点击前计算 pipTarget（fullScreenSlot ?: 正在播放的画面 ?: 有源的解说 ?: 画面），先 vm.preparePip 再 onEnterPip。PlayerScreen/PlayerTopBar 增加 onEnterPip/pipEnabled 参数。版本号全部升到 0.9.0（versionCode 9）。
- 编译通过；未新增单元测试（PiP 为系统窗口/Activity 行为，已真机验证）。

## 真机验证（DBY-W09 / HarmonyOS 4.2.0.213）
- 播放斗鱼 9999（斗鱼 FLV，yyf直播，画质蓝光4M）时点击顶栏“画中画”按钮。
- dumpsys activity：RootTask #165 mode=pinned，ActivityRecord mLastReportedPictureInPictureMode=true，窗口 bounds Rect(1866,1108 - 2520,1476)（约 654×368，16:9）；进程 pid 存活，无崩溃。
- 间隔 1.8 秒截取 PiP 区域两帧比较：约 10.6% 像素变化，确认小窗内视频继续播放。
- adb am start 重新打开应用后恢复完整同屏播放页（同屏观看/左右分屏/画中画/重新载入/自动对齐/画面 斗鱼·FLV yyf直播/画质 蓝光4M/播放中），PiP 标志恢复 false。
- 测试后清空数据，停在干净 0.9.0 首页。

## 文件
- dist/DualLive-0.9.0.apk（13.43 MB）、DualLive-0.9.0-debug.apk（19.74 MB）；旧 0.8.0 已移除；install-via-adb.bat 指向 0.9.0；README 已更新为 0.9.0。
- 新截图：tools/home-0.9.0-final.png、pip-0.9.0.png、after-pip-restore.png、settings-0.9.0.png；已复制到 dist/screenshots（home.png、pip.png、player.png、settings.png、quality-menu.png）。
- 单元测试 31 项全部通过（0.8.0 基线，PiP 改动未影响）。


---

# 0.10.0 增量记录（2026-12-16）

任务：把每路音量条改到画面左侧、上下拖动、长度缩短；设置页新增“单击画面隐藏浮层”，单击视频隐藏全部控件进入纯直播模式，再点恢复。

## 实现
- LiveViewModel：AppSettings 增加 tapToHideOverlays（默认 true，prefs `setting_tap_hide`），AppUiState 增加 overlaysHidden（默认 false）；新增 setTapToHideOverlays(enabled)、toggleOverlays()；startWatching/goSettings/goHome 重置 overlaysHidden=false；移除调试日志。
- DualLiveUi：VerticalVolumeControl（约 38×116 dp 竖向胶囊，Canvas 竖轨+圆点+百分比，上下拖动/点按调音量，contentDescription 音量）接入每个 PaneView 左下方、静音按钮正上方（BottomStart，start 44dp/bottom 92dp，中心与静音按钮 63dp 对齐；初版 start 10dp，后按用户反馈修正），替换底部水平 Slider，静音按钮保留。设置页播放设置新增“单击画面隐藏浮层”开关及说明。
- PlayerScreen 接线：hide=ui.overlaysHidden，tapEnabled=ui.settings.tapToHideOverlays，gap=hide?0:8dp；纯直播时 Column 零内边距、隐藏 PlayerTopBar/AlignmentBar、PaneView 的 bare=true（去 18dp 圆角/边框/阴影、弹幕与内部所有控件，只保留视频）、两路之间间距为 0；PaneView 增加 overlaysHidden/tapToHideEnabled/onVideoTap，视频上方叠加无涟漪透明点击层，浮层在后优先命中；全屏单路同样适用。
- PureModeSystemBars：ui.screen==PLAYER && overlaysHidden && !pipMode 时通过 WindowInsetsControllerCompat 隐藏 systemBars（BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE），onDispose 恢复；初始 disabled 不调用 show，避免干扰 PiP/普通页面。根 Box safeDrawing insets 随系统栏隐藏归零，视频铺满全屏。
- versionCode 10 / versionName 0.10.0（承接上个对话已改好的 gradle 与 ViewModel 状态）。
- 编译 assembleRelease + assembleDebug 通过；新增逻辑为 Compose/系统栏 UI，无新增 JVM 单测，已真机验证。

## 真机验证（DBY-W09 / HarmonyOS 4.2.0.213）
- 竖向音量条 bounds：左 [55,1055]–[150,1345]，右 [1315,1055]–[1410,1345]；左 100→15→50，右 100→15→90，百分比与 AudioTrack.setVolumeLR 同步；向下减、向上加；拖动不触发隐藏。
- 设置开关默认 ON；OFF 时单击不隐藏且状态栏保留；force-stop 重启 OFF 保持，再开 ON 重启 ON 保持。
- 最终 release 0.10.0：两路播放中单击画面 → 可访问控件 0，两个视频面板 [0,0]–[1280,1600]、[1280,0]–[2560,1600]，状态栏区域无亮像素；再点恢复 42 个可访问控件、两路播放中、音量 50/90 保持。
- 全屏单路纯直播：单一视频面板 [0,0]–[2560,1600]，无控件无状态栏；再点恢复控件并可退出全屏。
- 正式包覆盖安装与测试过程无崩溃。测试后 pm clear，停在干净 0.10.0 首页。

## 文件
- dist/DualLive-0.10.0.apk（13.43 MB）、DualLive-0.10.0-debug.apk（20.05 MB）；旧 0.9.0 已移除；install-via-adb.bat 指向 0.10.0；README 更新为 0.10.0。
- 新截图：tools/home-0.10.0-final.png、settings-0.10.0.png、player-0.10.0-shown.png、player-0.10.0-pure.png、settings-0.10.0-off.png、player-0.10.0-setting-off.png；dist/screenshots 更新 home.png、settings.png、player.png，新增 pure-player.png。
- 单元测试 31 项全部通过（gradle testDebugUnitTest，0 failures / 0 errors）。


### 位置修订（2026-12-16，用户自测）
- 用户反馈：竖向音量条不应贴最左边，应与底部静音按钮对齐。
- `DualLiveUi.kt` PaneView 内仅改一处：`VerticalVolumeControl` 的 `padding(start = 10.dp, bottom = 92.dp)` → `padding(start = 44.dp, bottom = 92.dp)`，使 38dp 宽的音量条中心落在 63dp，与静音按钮中心对齐，位于其正上方。
- 按用户要求只重新编译，不安装、不真机验证、不跑单元测试；平板未动。dist 两个 APK 已替换（versionCode 仍为 10 / 0.10.0），release SHA-256 `56bfcb0dcd8e9e26de1a8e4deae95f2b2c4c04790fad6d406727696080ff026c`。
- `dist/screenshots` 与上文音量条 bounds 为修订前记录，位置以新代码为准。


### 最终版：水平短音量条（2026-12-16，已覆盖前两次竖向布局）
- 用户先要求竖向条与静音按钮对齐，随后改口为：“把声音调还是横过来吧……样式改短一点”“放在声音图标的右侧，横着放”。最终需求以本条为准；上文两段竖向布局仅作历史记录。
- `DualLiveUi.kt`：删除 PaneView 左下方的 `VerticalVolumeControl` 及其底部 Column；在底部控制条第一个 Row 的静音按钮后加 8dp 间隔，再放 `HorizontalVolumeControl(value = if (pane.muted) 0f else pane.volume, enabled = hasSource, accent = theme, onValueChange = { vm.setVolume(slot, it) })`，随后 weight 占位保持原布局。
- `HorizontalVolumeControl`：112×32dp、16dp 圆角短胶囊，深色半透明底和 accent 细边；左侧为 `.weight(1f).fillMaxHeight()` 的指针区域（`contentDescription = "音量"`，`pointerInput(enabled)` + `awaitEachGesture`，点按和横向拖动都按 `((x - r) / (width - 2r)).coerceIn(0f, 1f)` 计算，`r = 6dp`）；Canvas 画 4dp 高轨道、accent 填充、6dp 圆点和深色内点；右侧 10sp 半粗百分比读数（宽 24dp，末端对齐）。禁用时轨道与圆点转灰，读数仍显示。
- 构建 `assembleRelease assembleDebug` 通过；dist 两个 0.10.0 APK 已替换（versionCode 10 未变）。release 14,082,574 bytes，SHA-256 `3d7ce82986763952d3f9b6abd43297a048d1b009c5aaa9e51083075edeee0f11`；debug 21,030,050 bytes，SHA-256 `78f3ac422c89d34eda78f6a1eb9df1bc9c8867f8faf55a30513f7a45967fa0b3`。
- 真机 `adb install -r --no-streaming` 成功（lastUpdateTime 14:30:01）。最终布局 bounds：左静音 [164,1411]–[212,1459]，音量轨道 [275,1394]–[435,1474]，读数“52” [450,1404]–[510,1462]；右静音 [1424,1417]–[1472,1465]，音量轨道 [1535,1400]–[1695,1480]，读数“100” [1710,1410]–[1770,1465]。即左右各一颗短胶囊位于各自静音按钮右侧同一行。
- 左路真机手势：右拖至 100、左拖至 0、点按恢复 52；`AudioTrack.setVolumeLR` 从 0.523071 逐级降到 0.000000 再回到 0.523071，右路保持 100。验证后音量已恢复原值（左 52 / 右 100），未清数据，停在已载入斗鱼画面的播放页。
- 新截图 `tools/player-0.10.0-horizontal.png` 已覆盖 `dist/screenshots/player.png`；其余截图未变。README 已同步为最终横向版说明和验证数据。单元测试沿用最终构建通过的 31 项（0 failures / 0 errors）。


---

# 0.11.0 增量记录（2026-12-16）

任务：设置内新增账号中心，为虎牙、斗鱼、哔哩哔哩提供官方登录界面，保存登录会话并解锁账号有权使用的更高清晰度。抖音保持匿名。

## 新增文件
- `app/src/main/java/com/okbk/duallive/AccountSession.kt`
  - `enum class AccountPlatform(key, displayName, badge, loginUrl, cookieUrls)`：`HUYA` → `https://aq.huya.com/p/udb_login.html`（cookie 域名 www/m/aq.huya.com），`DOUYU` → `https://www.douyu.com/member/login`（www/passport.douyu.com），`BILIBILI` → `https://passport.bilibili.com/login`（www/passport/live.bilibili.com）；`toPlatform()` 映射解析器 `Platform`。
  - `StoredAccount(platform, cookies, displayName, savedAt)`、`AccountUiState(platform, loggedIn, displayName, savedAt)`（不含 Cookie）、`AccountLoginUi(platform, loggedIn, statusText, saving, failed)`。
  - `object AccountCookies`：`parse(raw)`、`merge(rawCookies)`（后出现的非空值覆盖，输出 `k=v; k=v`）、`isLoggedIn(platform, raw)`、`displayName(platform, raw)`。完整性：B站要求 `SESSDATA` + `DedeUserID`（显示 `UID <DedeUserID>`）；斗鱼要求 `acf_uid` + (`acf_auth` 或 `acf_stk`)，显示 URL 解码后的 `acf_username`；虎牙要求 (`yyuid` 或 `udb_uid`) + (`udb_biztoken` 或 `udb_pwToken`)，显示 URL 解码后的 `udb_username`；缺失显示名回退“已登录账号”。
- `app/src/main/java/com/okbk/duallive/AccountStore.kt`
  - `class AccountStore(context)`，私有 SharedPreferences `duallive_accounts`；`loadAll()`、`load(platform)`、`save(platform, cookies, displayName)`、`clear(platform)`。
  - AndroidKeyStore 别名 `duallive_account_cookie_key`，AES-256/GCM/NoPadding，128-bit GCM tag，随机 IV；每平台存 `cookie_cipher_<key>`、`cookie_iv_<key>`、`display_name_<key>`、`saved_at_<key>`。`load` 解密后再次 `isLoggedIn`，失败/缺字段返回 null；`save` 拒绝不完整会话，`commit()` 同步落盘，异常返回 false；`clear` 只删该平台四项。
- `app/src/main/java/com/okbk/duallive/AccountWeb.kt`
  - `collectCookies(platform)` 从 `CookieManager.getCookie` 读取各 `cookieUrls` 并 `AccountCookies.merge`；`clearAllCookies(onCleared)` 调 `removeAllCookies { manager.flush(); onCleared?.invoke() }`。WebView 仅用于这三个官方登录，保存成功/取消/退出后清除，避免残留明文第二份会话。
- `app/src/main/java/com/okbk/duallive/AccountQualityPolicy.kt`
  - `bilibili(acceptQn, currentQn, loggedIn)`：过滤 >0、去重降序；可用条件 `currentQn>0 && q<=currentQn`；不可用且未登录标注“登录后解锁”，已登录不可用标“当前线路不可用”；名称表 30000 杜比 / 20000 4K / 10000 原画 / 400 蓝光 / 250 超清 / 150 高清 / 80 流畅，未知 `qn<id>`；列表空且 currentQn>0 时补当前档。
  - `douyu(raw, actualRate, loggedIn)`：已登录全部可用；匿名时 `actualRate<=0` 全可用，否则 rate<=actualRate（rate 0 或非法不可用），不可用标“登录后解锁”。
  - `huya(tiers: List<Pair<Int,String>>, anonymousMax, loggedIn)`：过滤 bit>=0 且名称非空、按 bit 去重；`iBitRate=0` 排最前，其余降序；登录全可用，匿名 `bit>0 && bit<=anonymousMax`；说明“最高码率”或“<bit> kbps”；若全部不可用保留第一档避免无档可播。空 tiers 返回“默认”。
- `app/src/test/java/com/okbk/duallive/AccountSessionTest.kt`：17 项 JVM 测试，覆盖 Cookie 解析/合并/完整性/显示名解码、官方入口 URL 与 Cookie 域名、三平台门控、质量选择等。

## 界面与状态接线
- `DualLiveUi.kt`：`SettingsScreen` 顶部新增“账号与画质”卡片，`AccountRow` 展示三平台状态/标识/按钮；`AccountLoginOverlay` 全屏（返回/标题/“官方页面 · 会话仅保存在本机”/状态提示 + WebView），每 650ms 轮询 `vm.pollAccountLogin()`；检测到完整会话后显示成功/失败结果面板替代 WebView，点“完成/返回设置”。WebView 配置 JS/DOM/database、宽视口与缩放，`DESKTOP_UA`，禁止多窗口/文件与内容访问、禁止混合内容、仅 http/https 导航；`onRelease` stop/removeAllViews/destroy。`BackHandler` 与根层 overlay 在 `ui.accountLogin != null` 时接管。
- 虎牙引导：`private const val HUYA_LOGIN_BOOTSTRAP` 在官方 aq 页同源上下文执行一次 `window.postMessage(JSON.stringify({origin:"udbSdkWeb",fnName:"login",opt:{embedDom:true,appid:"5002",domain:"huya.com",pageUrl:location.href,pageReferrerUrl:document.referrer,domainList:"",protocol:"https",noQrLogin:false,noThirdLogin:false}}),"*")`；仅当平台 HUYA 且 `onPageFinished` URL 以 `https://aq.huya.com/p/udb_login.html` 开头时触发（`huyaWidgetBooted` 防重复），否则页面只显示背景/一直等父窗口初始化。
- `LiveViewModel.kt`：字段 `accountStore`、`accountSessions: LinkedHashMap<AccountPlatform, StoredAccount>`、`@Volatile mediaAccountCookies: Map<AccountPlatform,String>`、`accountLoginPreparing`；`AppUiState.accounts: Map<AccountPlatform, AccountUiState>`（默认空 map）与 `accountLogin: AccountLoginUi?`。init 从 store 恢复并同步媒体 Cookie，同时清一次 WebView 残留；`syncMediaAccountCookies()`、`buildAccountUi()`、`resolverAccountCookies()`。
  - `startAccountLogin(platform)`：已有登录页或正在准备时忽略；先置 preparing，`AccountWeb.clearAllCookies` 回调后再设置 `accountLogin = AccountLoginUi(platform)`。打开前清临时 Cookie 可避免旧登录态自动进页；旧 `accountSessions` 在新账号保存成功前不动，所以取消/失败保留旧账号。
  - `pollAccountLogin()`：无 overlay/已成功/保存中/失败时直接返回；采集 Cookie 不完整也返回；完整则置 `saving=true`（“检测到登录成功，正在加密保存会话…”），`displayName` + `accountStore.save`；成功更新 `accountSessions`、`syncMediaAccountCookies()`、清 WebView Cookie，并更新 accounts 与 overlay `loggedIn=true`（“登录成功，高清画质已解锁。点击右上角‘完成’返回设置。”）；保存失败 `failed=true`（“登录成功，但本机加密保存失败。请关闭后重试。”）且清 WebView，旧账号保留。`pollAccountLogin` 若保存成功时 overlay 已被关掉/切换平台则不再写 overlay。
  - `closeAccountLogin()`：未成功未失败则先再轮询一次，随后清 WebView Cookie 并 `accountLogin=null`。`logoutAccount(platform)`：移除 session、store.clear、同步媒体 Cookie、清 WebView、刷新 accounts 并关闭同平台 overlay。
  - 媒体请求：`mediaAccountCookies` 按平台给对应 `MediaDataSource.Factory` 加 `Cookie` 请求头（B站/虎牙/斗鱼）；`resolveStream` 传 `resolverAccountCookies()`。init 时清 WebView Cookie 不影响已加密会话。

## 解析器与清晰度
- `StreamResolver.resolve(input, preferredQuality, qualityId, accountCookies: Map<Platform,String> = emptyMap())`：默认空 map 保持旧调用兼容；仅当 `AccountCookies.isLoggedIn` 为真才取对应平台 Cookie 传给解析器，避免把残缺/错平台 Cookie 当登录。
- `PlatformResolvers.resolveDouyu(input, preferredQuality, qualityId, cookie: String? = null)`：判定 `loggedIn` 后给 `getH5PlayV1` 等请求加 Cookie，清晰度用 `AccountQualityPolicy.douyu(rawQualities, actualRate, loggedIn)`。登录后列表全开，但实际选档以服务端返回 `rate` 为准（服务端可能仍降级）。
- `PlatformResolvers.resolveHuya(input, preferredQuality, qualityId, cookie: String? = null)`：判定登录后给房间页/流地址等请求加 Cookie；AVC tiers 经 `AccountQualityPolicy.huya(tiers, anonymousMax, loggedIn)`；最高 bit=0 档排前且不加 ratio，其他低档仍按 ratio 请求；若全部不可用保留首档。
- `StreamResolver.resolveBilibili(room, preferredQuality, qualityId, cookie: String? = null)`：带 Cookie 请求 `getRoomPlayInfo`，读 `accept_qn` 与当前 `current_qn`，经 `AccountQualityPolicy.bilibili` 生成档位；登录后更高的 current_qn 才会实际解锁，非登录只是展示“登录后解锁”的禁用项。选择仍走原 `QualitySelector`；实际返回决定播放地址。

## 构建与测试
- 环境与命令（Git Bash 中直接跑 `sh tools/gradle-8.9/bin/gradle` 会把 Windows 路径搞坏报 instrumentation-agent zip missing；改用 `cmd.exe /c tools\gradle-8.9\bin\gradle.bat ...`，JAVA_HOME `D:\Android\tools\jdk\jdk-21.0.2`，ANDROID_HOME/SDK_ROOT `D:\Android\tools\android-sdk`，ANDROID_USER_HOME `tools\android-home`，GRADLE_USER_HOME `tools\gradle-home`，TEMP/TMP `tools\tmp`）。最终 `:app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` BUILD SUCCESSFUL（1m11s）。
- JVM 单元测试 **48 项全过（0 failures / 0 errors / 0 skipped）**：`AccountSessionTest` 17、`AutoAlignerTest` 6、`BilibiliDanmakuClientTest` 1、`BogusSignerTest` 2、`DouyinDanmakuClientTest` 1、`DouyuDanmakuClientTest` 2、`HuyaDanmakuClientTest` 2、`QualitySelectorTest` 6、`StreamResolverTest` 11。旧 31 项保持通过。注意：JVM 测试不能运行 Android Keystore/WebView，所以真机只验证到官方页渲染，没有用真实凭据完成登录；加密保存、成功/失败/切换/退出状态与档位门控由代码与 JVM 纯逻辑测试覆盖，需如实表述。
- `versionCode 11 / versionName 0.11.0`。最终产物：`dist/DualLive-0.11.0.apk` 14,115,342 bytes，SHA-256 `dd310f64fcea5dc408219e0ac1fe38b23c6563d6cc6afa2c948d4438149dce88`；`dist/DualLive-0.11.0-debug.apk` 21,118,436 bytes，SHA-256 `fb24f25495e912c4b05f3bf3ccf3d46cecc77db68c33c6790bd61b9a6e76343d`。dist 已删旧 0.10.0 两个包；`install-via-adb.bat` 指向 `dist\DualLive-0.11.0.apk`。

## 真机验证（华为 MatePad 11 / DBY-W09 / HarmonyOS 4.2.0.213 / Android 12 API31 / 2560×1600）
- 最终 release 用 `adb install -r --no-streaming dist/DualLive-0.11.0.apk` 覆盖安装成功（lastUpdateTime 15:03:43），首页显示 v0.11.0；随后在最终 release 上重新逐平台检查，未清应用数据，保留既有设置与收藏。没有输入任何真实账号、密码或验证码，也没有完成真实登录。
- 虎牙：OCR 识别“虎牙直播账号登录 / 官方页面会话仅保存在本机 / 打开‘虎牙直播APP—我的’扫码登录 / 扫码领金币 / 其他登录方式 / 等待登录 / 密码登录 / 手机号/虎牙号 / 密码 / 短信登录 / 忘记密码？ / 登录 / 登录或注册即代表同意《用户服务协议》和《隐私政策》”。最初直连 www.huya.com/login 只显示房间页，改为 aq.huya.com/p/udb_login.html 后仍空白，分析官方 udb_login_aio_a59c41c.js 发现组件等待父窗口 postMessage，加入 `HUYA_LOGIN_BOOTSTRAP` 后正常渲染。
- 斗鱼：OCR 识别“斗鱼直播账号登录 / 官方页面会话仅保存在本机 / 斗鱼APP扫码登录 / +86 / 等待登录 / 密码登录 / 请输入手机号 / 请输入验证码 / 登录注册”。
- B站：OCR 识别“哔哩哔哩账号登录 / 官方页面会话仅保存在本机 / 短信登录 / 账号 / 密码 / 密码登录 / 请输入账号 / 请输入密码 / 等待登录 / 忘记密码？ / 没有账号立即注册 / 使用手机哔哩哔哩客户端扫码登录 / 或扫码立即下载 / 其他方式登录”。
- 返回设置后 uiautomator 读到“账号与画质”、说明文字及三项“未登录 · 登录后解锁更高清晰度”，版本 v0.11.0；最后系统返回回首页，停在 v0.11.0 首页。三平台页面验证后均返回，未留下登录状态。
- 截图：`tools/tmp/acc-0.11.0-release-huya.png`、`acc-0.11.0-release-douyu.png`、`acc-0.11.0-release-bili.png` 已复制到 `dist/screenshots/account-huya.png`、`account-douyu.png`、`account-bilibili.png`；`tools/tmp/home-0.11.0-final.png`→`dist/screenshots/home.png`，`tools/tmp/settings-0.11.0.png`→`dist/screenshots/settings.png`；旧 player/pip/pure-player/quality-menu 图保留。README 已重写为 0.11.0，包含功能、加密说明、验证范围与已知限制。
- 待办/后续如需真机闭环：用测试账号完成三平台至少一个的真实登录，观察加密保存、重启恢复、退出回退、切换保留、登录前后实际可选/实际返回清晰度；若平台官方页改版导致空白或控件失效，需要按新页面更新登录入口或引导。抖音不纳入账号功能。

## 0.12.0 增量记录（2026-12-17）：修复虎牙弹幕连接后静默

- 用户反馈虎牙弹幕刷得很慢、等半天才一条；上一个对话上下文爆掉后从桌面 `dsh-session-session-3dad6717-359c-4059-9d7e-f0f9e7f3f95d.zip` 续接。排查确认不是解析问题：Node 探针同房间同账号持续收包，旧 Android 客户端界面计数长期 0～20 条后卡住。
- 根因一：旧版用 OkHttp 控制帧 ping（20 秒）保活，虎牙 wsapi 不回应控制 pong，约 20 秒后判定超时并重连。根因二：虎牙要求 `permessage-deflate` 压缩协商，只声明注册但不提供压缩扩展的客户端在少量非聊天帧后不再收到聊天帧；OkHttp 4.12 不支持 WebSocket 压缩，手动加扩展请求头会被拒绝。根因三：wsapi 使用 Tars 命令 20 心跳，裸负载为 `14 1d 00 0c`，注册后约 1 秒首次、之后每 30 秒一次；通用 TarsWriter 多出前导标签字节，可能只确认一次随后静默。
- 修复：`app/build.gradle.kts` 新增 `implementation("org.java-websocket:Java-WebSocket:1.5.7")`；`HuyaDanmakuClient.kt` 改用 `WebSocketClient(uri, Draft_6455(listOf(PerMessageDeflateExtension())), ...)`，`onOpen` 调 `setConnectionLostTimeout(0)` 禁用库控制 ping，注册后 1 秒起每 30 秒发裸命令 20 心跳；断线/错误保留原 3 秒重连与状态提示。聊天解析器、其他三平台客户端和播放逻辑未改。临时调试日志与 `DebugParseTest.kt` 已删。
- 真机诊断 debug：79 秒内收到 54 条真实虎牙聊天，心跳在 1s/31s/61s 共 3 次，0 次断线失败。最终 release 0.12.0 在虎牙直播房间 441195 覆盖安装后同屏：约 28 秒 UI“弹幕已连接 · 18 条”，再过 32 秒（约 60 秒）“弹幕已连接 · 65 条”，两路均“播放中 · 蓝光15M”。截图 `dist/screenshots/danmaku-huya-0.12.0.png`。
- 测试：`HuyaDanmakuClientTest` 联网测试改为必须收到至少一条真实聊天，否则断言失败，防止“注册成功但静默”回归。最终 `:app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` 成功，48 项全过（0 failures/errors/skipped）。
- 版本 `versionCode 12 / versionName 0.12.0`（`app/build.gradle.kts`、`DualLiveUi.kt` 首页/设置/关于、`install-via-adb.bat` 已更新）。产物：`dist/DualLive-0.12.0.apk` 14,180,878 bytes，SHA-256 `1f030a36db349fd7b7ebac00a5a3dfdf81ad4c623c903cf096375d343b9c9d7f`；`dist/DualLive-0.12.0-debug.apk` 20,824,992 bytes，SHA-256 `0ddc3263554b24568b13e830d21a578f69bffebd2b468e56353801473bbe0def`。dist 同时保留旧 0.11.0 两包。
- 文档：`README.md` 已更新为 0.12.0，含安装包/哈希、虎牙问题根因与修复、真机验证、验证范围与限制、测试与结构；账号章节保留为“账号与更高清晰度（0.11.0 起）”。此前 0.11.0 的待办仍适用：真实账号登录闭环未做，本次未改账号功能。
- 提醒：虎牙回放/未开播房间没有实时弹幕；其他三平台本次未重复真机点测，只跑原有测试。

## 0.13.0 增量记录（2026-12-17）：单路开看、按需添加解说、弹幕来源可选

- 需求：首页只保留画面间；进入后默认只播放单路，解说间由用户在播放页按需添加；弹幕默认来自解说间（添加后）但飘在画面上，也可切回画面间弹幕，不因切弹幕来源中断两路播放。
- 状态（`LiveViewModel.kt`）：`AppUiState` 新增 `commentaryActive: Boolean = false` 与 `danmakuSource: Slot = Slot.PICTURE`；`commentaryActive` 表示是否真正载入并占用分屏，`danmakuSource` 表示弹幕来自哪个直播间，与画面由哪一路显示解耦。`enterPlayer` 只加载主路，不再预载解说。`addCommentary(rawInput, kind)`：主路不重载；首次添加把弹幕源切到 `Slot.COMMENTARY`，再次打开对话框则保留已有来源；`removeCommentary()`：停止并释放解说播放器、清空全屏，但保留已填地址/收藏，弹幕源回到 `PICTURE`；`selectDanmakuSource(slot)`：只重连弹幕，不动两路播放器；解说未激活时拒绝切到解说源。
- 弹幕落点（`DualLiveUi.kt`）：分屏时只把弹幕层传给**画面 pane**，解说 pane 不重复绘制；单路时若主路本身来自原解说位，则仍叠在唯一画面上；全屏时叠在当前全屏画面上。顶栏 `DanmakuSourcePill` 显示“弹幕：画面间/解说间”及连接/条数，点击弹出选择项（未激活的解说间不可选并说明原因）。
- 首页与解说：首页 hero 只展示一个“画面间”主卡片（平台/房间/直链输入与收藏），说明改为“单路开看，解说按需添加”；播放页“添加解说”按钮/空位 `SinglePaneHint` 打开解说对话框，对话框预填上次解说地址或与主路同平台提示；分屏后左右布局保留，另有“解说设置/移除解说”入口；横竖屏均按是否 `commentaryActive` 决定单路/分屏。
- 版本与文案：`app/build.gradle.kts` 为 `versionCode 13 / versionName 0.13.0`；`DualLiveUi.kt` 首页/设置/关于、`install-via-adb.bat` 同步；README 已更新。
- 构建与测试：`testDebugUnitTest` 48 项中 45 项通过、3 项失败（均为抖音外部测试直播间当时未开播导致的实时联网失败，未改抖音代码）；`assembleDebug`、`assembleRelease` 成功。最终 release 在华为 MatePad 11 真机覆盖安装，保留原设置与收藏；验证了单路虎牙 441195、弹幕直接飘画面、添加解说自动带入房间地址、左右分屏两路播放、解说间弹幕只画在画面 pane、切换弹幕来源后计数重连且两路不中断、移除解说回到单路。截图 `dist/screenshots/home-0.13.0.png`、`single-pane-0.13.0.png`、`split-commentary-danmaku-0.13.0.png`、`split-picture-danmaku-0.13.0.png`、`commentary-dialog-0.13.0.png`。
- 产物：`dist/DualLive-0.13.0.apk` 14,180,878 bytes，SHA-256 `0c212eb1ef5f6b4f0decdf000ca4390550b9b00539f7ed8209a0f0d4c4748ebb`；`dist/DualLive-0.13.0-debug.apk` 20,857,760 bytes，SHA-256 `cc846a5d0f49d578fa729efa8568eaf22b34df1bc0d7de8d7bed58b73ddbb2b0`。旧 0.11.0/0.12.0 包保留。
- 验证范围/限制：真机弹幕来源切换用同一在播虎牙房间同时充当画面间与解说间，确认了分屏、落点、标签和重连，但未用两个不同直播间逐条比对文本来源；竖屏上下分屏未单独真机点测；三项抖音测试依赖外部直播间开播状态，房间下播时会失败。

## 0.13.1 增量记录（2026-12-17）：去掉单路播放页重复的添加解说入口

- 用户反馈：单路观看界面有两个添加解说直播间的按钮，要求去掉“单路观看”下面的那个。排查 `DualLiveUi.kt` 发现顶栏 `CommentaryButton`（“添加解说”）之外，单路时还渲染 `SinglePaneHint`，其中包含第二个胶囊按钮“添加解说直播间”。
- 修改：移除 `SinglePaneHint` 调用及整个 composable（按钮与说明文字一起去掉），单路时该位置只保留 `if (showCommentary) AlignmentBar(ui, vm)`，不再额外占用高度；顶栏“添加解说”入口保持不变。版本升为 `versionCode 14 / versionName 0.13.1`（`app/build.gradle.kts`、`DualLiveUi.kt` 首页/设置/关于、`install-via-adb.bat` 同步）。
- 构建：`:app:assembleDebug :app:assembleRelease` BUILD SUCCESSFUL（1m23s）。产物复制为 `dist/DualLive-0.13.1.apk` 14,180,878 bytes，SHA-256 `c12a0ca1a883f448109ee55556bc017e91c3f09931b3548e869357e1a7597a03`；`dist/DualLive-0.13.1-debug.apk` 20,857,756 bytes，SHA-256 `6920da91b231d5034e825997d1292d3db64477755649ae04273d5678b33f325b`；旧 0.13.0 及更早包保留。本次仅删 Compose 布局并改版本号，未重跑 JVM 单测。
- 真机验证：release 用 `adb install -r --no-streaming` 覆盖安装到 MatePad 11 成功并启动，首页显示 `v0.13.1`；从首页进入虎牙 441195，单路播放页 uiautomator 读到“单路观看 / 单路画面 / 添加解说 / 弹幕开 / 弹幕已连接 · 5 条”，整屏只有一个“添加解说”，下方不再出现“添加解说直播间”按钮或提示条；点击顶栏“添加解说”正常弹出对话框（“添加解说直播间”、预填 `https://www.huya.com/441195`、“载入解说”），随后返回键关闭对话框，播放页保持。截图 `dist/screenshots/single-pane-0.13.1.png`。README 已同步为 0.13.1 并补充该更新与验证记录。

## 0.13.2 增量记录（2026-12-17）：弹幕字号、不透明度与占屏比例可调

- 用户需求（m02183）：“再来一个弹幕设置的功能。可以调整弹幕的大小、透明度，弹幕在屏幕上的比例，即占满屏，二分之一，四分之一。或者可以百分比调节。”
- 状态与持久化（`LiveViewModel.kt`）：`AppSettings` 新增 `danmakuSizeSp: Float = 17f`、`danmakuOpacity: Float = 1f`、`danmakuAreaFraction: Float = 1f`；`loadSettings` 读取 SharedPreferences 的 `setting_danmaku_size_sp`（默认17，夹取12–30）、`setting_danmaku_opacity`（默认1，夹取0.20–1）、`setting_danmaku_area`（默认1，夹取0.10–1）；`setDanmakuSize` 取整到 1sp，`setDanmakuOpacity` 与 `setDanmakuAreaFraction` 取整到 1% 后保存并更新 `_ui.settings`。默认值与旧版观感一致，旧安装无需迁移。
- 设置界面（`DualLiveUi.kt`）：设置页副标题改为“账号、播放、弹幕偏好与收藏管理”，在“播放设置”和“收藏管理”之间新增 `SettingsCard("弹幕设置", Icons.Rounded.Chat, AccentCyan)`。字号滑块 12–30sp、`steps=17`（1sp 步进）；不透明度滑块 20%–100%、`steps=15`（5% 步进）；占屏比例有“全屏 / 1/2 屏 / 1/4 屏”三个胶囊（100% / 50% / 25%，选中态高亮）和 10%–100%、`steps=17`（5% 步进）的自定义滑块。新增 `danmakuSliderColors()` 与 `DanmakuSliderRow(title, valueText, hint, value, min, max, steps, onChange)`。卡片说明自动保存、返回播放页立即生效。
- 绘制（`DualLiveUi.kt`）：`DanmakuLayer(messages, settings, modifier)` 接收 `AppSettings`，从所有 `PaneView` 调用点传入 `danmakuSettings = ui.settings`。字号夹取 12–30sp；不透明度夹取 0.20–1，同时作用于文字填充色与黑色描边（`Color.Black.copy(alpha=0.90f*opacity)`、`textColor.copy(alpha=textColor.alpha*opacity)`）；轨道行高由固定 31dp 改为 `fontSizePx * 1.82f`，描边宽度随字号 `fontSizePx * 0.094f`（下限1dp）。占屏比例夹取 0.10–1，`visibleHeight = size.height * areaFraction`，`laneCount = maxOf(1, ((visibleHeight - topPad) / laneHeight).toInt())`，弹幕只从弹幕层上方按该轨道数绘制，不裁剪视频、不改播放器。`size.height` 是 `fillMaxSize().padding(top=62dp,bottom=72dp)` 后的弹幕层可用高度。极端小画面/小比例时仍至少保留1条轨道，可能单行略超出所选比例。
- 版本：`app/build.gradle.kts` 升为 `versionCode 15 / versionName 0.13.2`；`DualLiveUi.kt` 首页/设置/关于的 `VersionPill`/`AboutRow` 与 `install-via-adb.bat` 同步。
- 构建：`:app:compileDebugKotlin` 成功；`:app:assembleDebug :app:assembleRelease` BUILD SUCCESSFUL（1m10s）。产物 `dist/DualLive-0.13.2.apk` 14,197,262 bytes，SHA-256 `4b8f21789b2fbadd659d1ead7cde21f7bc194104d942a2725c22852ac5f28741`；`dist/DualLive-0.13.2-debug.apk` 20,874,140 bytes，SHA-256 `20a2a352603d625f229da9fd2417bd80419c95cca77a90c66b2fe1fda61a13d2`；旧 0.13.1 及更早包保留。本次仅改 UI、弹幕绘制与本地偏好，未重跑 JVM 单测。
- 真机验证（release，`adb install -r --no-streaming` 覆盖安装成功，华为 MatePad 11 DBY-W09 / HarmonyOS 4.2.0.213 / 2560×1600 @400dpi）：设置页 uiautomator 读到“弹幕设置 / 弹幕字号 12–30sp 默认17 / 不透明度 20–100% 默认100 / 弹幕占屏比例 默认全屏”与“全屏 / 1/2 屏 / 1/4 屏”。点字号滑块中部得到 `21 sp`、点不透明度滑块中部得到 `60%`、点预设依次验证 `25% / 50% / 100%`、拖自定义滑块得到 `55%`。设成 `21 sp / 60% / 25%` 后强制结束进程再启动，设置页仍为这三个值，验证持久化。进入在播虎牙 441195 单路播放，顶栏“弹幕已连接”计数持续增长；暂停视频后对间隔0.5秒两帧做像素差：25%时移动弹幕行组仅 y≈405–467、501–561（两条轨道，行距≈96px=21sp等比行高）；100%时观察到 y≈405–469、501–562、595–657、692–753（四条轨道），验证字号/区域实时生效。验证后通过界面恢复默认 `17 sp / 100% / 100%`。截图 `dist/screenshots/danmaku-settings-0.13.2.png`（21sp/60%/25%）、`danmaku-custom-0.13.2.png`（55%）、`danmaku-quarter-0.13.2.png`（25%播放中）、`danmaku-full-0.13.2.png`（100%播放中）。
- 验证范围/限制：真机实时绘制仅横屏单路虎牙房间验证了 21sp、60%不透明度与 25%/100%区域；50%预设及其余字号/透明度数值通过设置读数与代码路径核对，未逐档截图；未在分屏、全屏、竖屏或画中画中逐项点测（共用同一 `DanmakuLayer`）；未对不透明度做逐像素亮度标定。README 已同步为 0.13.2 并补充该更新、验证与限制。

## 0.13.3 增量记录（2026-12-17）：点击画面隐藏浮层时保留弹幕

- 用户反馈（m02404）：想重进看直播时，点一下画面，弹幕跟顶栏等 UI 一并消失了。排查 `DualLiveUi.kt` 的 `PaneView`：原条件 `if (!overlaysHidden && messages.isNotEmpty())` 在单击画面切换 `overlaysHidden=true` 时直接移除了 `DanmakuLayer`；弹幕客户端和消息计数没有停。
- 修复：弹幕层条件改为仅依赖 `danmakuEnabled` 与 `messages.isNotEmpty()`，不读取 `overlaysHidden`；弹幕层在组合中的位置不变，隐藏时继续逐帧绘制、滚动和接收消息。顶栏、自动对齐条、画质/全屏按钮、底部控制、音量条、圆角/边框/间距与系统栏仍由 `overlaysHidden` 控制；顶栏“弹幕 开/关”仍是弹幕唯一显示开关。设置页该开关的说明改为“隐藏顶栏、控制条、音量条与状态栏，弹幕保持显示”；`LiveViewModel.toggleOverlays` 注释同步。共用 `PaneView`，单路/分屏/全屏同时生效。
- 版本：`app/build.gradle.kts` 升为 `versionCode 16 / versionName 0.13.3`；`DualLiveUi.kt` 首页/设置/关于的版本文案与 `install-via-adb.bat` 同步。
- 构建：`:app:assembleDebug :app:assembleRelease` BUILD SUCCESSFUL（1m23s）。产物 `dist/DualLive-0.13.3.apk` 14,197,262 bytes，SHA-256 `d4c8d5429b4dd035062aec3fac641222cd3ef8774385d357afddf302cd5f809b`；`dist/DualLive-0.13.3-debug.apk` 20,874,144 bytes，SHA-256 `540e8fccde2f9b6690b28b89167e78257300ed27952270a7e5d4d7efec406c72`；旧包保留。本次只改 Compose 显示条件、文案与版本，未重跑 JVM 单测。
- 真机验证（release，`adb install -r --no-streaming` 覆盖安装成功，华为 MatePad 11）：强杀重开首页显示 `v0.13.3`，点收藏“虎牙 · 441195”填入并进入单路播放，弹幕计数持续增长。点底部暂停得到“已暂停”，uiautomator 读到“单路观看 / 单路画面 / 添加解说 / 弹幕 开 / 弹幕已连接 · 33 条 / 暂停 / 静音 / 播放延迟 / 画质 蓝光15M”。点画面中央后 uiautomator 只剩空根节点、OCR 不再识别到任何控件文字；相隔 0.8 秒的两张隐藏态截图（`tools/tmp/fix-0.13.3-hidden-a.png`、`-b.png`）在暂停的同一画面上仍有 168,757 个像素变化（单通道差值 >25），变化行带 y≈159–208、236–285、314–361、391–440、468–515、551–592 六条等距轨道（约 77px，与默认 17sp 行高一致），证明弹幕继续绘制和滚动。再点一次恢复，读到“弹幕已连接 · 109 条 / 已暂停”；继续播放后读到“播放中 / 弹幕已连接 · 123 条”，返回首页显示 `v0.13.3`。截图 `dist/screenshots/danmaku-visible-overlays-hidden-0.13.3.png`（隐藏浮层后仍有弹幕）。
- 验证范围/限制：真机在横屏单路虎牙房间验证；分屏、全屏、竖屏未逐项点测，但共用同一 `PaneView` 条件。房间未开播或用户主动“弹幕关”时不显示弹幕属预期。README 已同步为 0.13.3。

## 0.13.4 增量记录（2026-12-17）：底部浮动控制栏、弹幕设置抽屉、透明度修复

- 用户需求（m04343–m04349，附 3 张参考图）：①把画面音量、解说音量、自动对齐、画面清晰度、弹幕开关、弹幕字体调整等控件都做成底部浮动样式，点一次画面显示、再点一次隐藏；②弹幕具体设置改成类似桌面端右侧“弹幕”抽屉；③修透明度——调到 20% 应像参考图那样很淡。要求一个子代理修改、另一个子代理找 bug 并检验。
- 分工与过程：ui-impl 子代理完成实现并在真机验证途中因上下文超限退出（无收尾总结）；lead 接管，bug-hunter 子代理独立验收（报告 `tools/tmp/bughunter/report.md`，截图与 XML 在 `tools/tmp/bughunter/`）。bug-hunter 发现“显示弹幕”开关不持久化（Medium）等问题；lead 修复并重新构建、安装、复验、重拍截图、更新文档。验收期间会话曾中断约 47 分钟、adb 重启；设备曾被切到另一房间，bug-hunter 仅退出全屏并回首页，未清 App 数据。
- 底部浮动控制栏（`DualLiveUi.kt`）：`PlayerScreen` 的 `Column` 只保留 `PaneView`，顶栏与 `PlayerControlDock` 以 `align` 叠在 `Box` 内；`PaneView` 增加 `topLabelInset`、`danmakuTopPad` 参数。`PlayerControlDock` 为半透明深色渐变圆角条（最大宽约 1180dp，`FlowRow`），包含播放/暂停+状态胶囊、分屏目标路切换（画面/解说）、`DockVolumeGroup`（画面/解说各自静音 + 88dp 滑块 + 百分比）、`DockDelayGroup`（当前路延迟 ±0.5s）、`DockAlignmentGroup`（自动对齐按钮 + 采样/结果状态/进度圈）、`DockQualityPill`（画面清晰度，分屏时另有解说清晰度，下拉 5 档，走 `vm.changeQuality`）、弹幕开关“弹幕 开/关”、按钮“弹幕设置 17sp”（实时显示字号）、全屏/退出全屏。旧顶栏下方的 `AlignmentBar` 与每路右上角画质胶囊不再使用；`HorizontalVolumeControl` 新签名支持 `width`、`label`、点按跳值与拖动。顶栏保留返回、单路观看/单路画面标签、添加解说、弹幕连接计数、画中画、重新载入。轻点画面仍由 `vm.toggleOverlays()` 统一隐藏顶栏/控制栏/系统栏，弹幕层仍只看 `danmakuEnabled && messages.isNotEmpty()`。
- 弹幕设置抽屉（`DualLiveUi.kt`）：`DanmakuSettingsDrawer` 宽 360dp（窄屏 92%）从右侧滑出，含半透明遮罩、`AnimatedVisibility`、`BackHandler`（输入法弹出时返回先收输入法再关抽屉），标题“弹幕”、副标题“调整后立即生效，自动保存在本机”。`DanmakuSettingsContent` 被抽屉与设置页“弹幕设置”卡片共用，读写同一状态。项目：显示弹幕；字号 12–30sp 默认 17；速度 0.5×–2.0× 默认 1.0×、0.25× 步进（虚拟时间，已上屏弹幕不跳位）；透明度 20%–100% 默认 100%、5% 步进；密度 10%–100% 默认 100%；占用画面 顶部25% / 上半屏50% / 全屏100% + 10%–100% 自定义滑块（5% 步进）；最大行数 不限(0) 或 1–8；屏蔽关键词 ≤200 字，按空白/中英文逗号/顿号/分号切分，忽略大小写子串匹配，命中的不绘制。
- 状态与纯逻辑：`LiveViewModel.kt` 的 `AppSettings` 新增 `danmakuSpeed=1f`、`danmakuDensity=1f`、`danmakuMaxLines=0`、`danmakuBlockKeywords=""`；prefs 键 `setting_danmaku_speed` / `setting_danmaku_density` / `setting_danmaku_max_lines` / `setting_danmaku_block_keywords`；`loadSettings` 读取并夹取，新增 `setDanmakuSpeed` / `setDanmakuDensity` / `setDanmakuMaxLines` / `setDanmakuBlockKeywords`（`:649-672` 附近）。新增 `DanmakuFilter.kt`：`parseBlockKeywords`、`densityBucket(id*2654435761L+timestampMs)`、`isVisible`、`filter`、`baseDurationMs=8000+len.coerceAtMost(40)*85`、`effectiveLaneCount(available,maxLines)`、`speedLabel`（慢/较慢/中/较快/快/极快）。
- 透明度修复（`DanmakuLayer`）：旧实现把 opacity 分别乘到填充与黑色描边的 alpha 上，而描边是 9 个方向偏移的 `drawText`，相邻笔画/下方加粗描边彼此叠加，导致 20% 仍发黑。新实现描边用不透明黑 `alpha=0.90f`、填充用完整文字颜色；`opacity < 0.999` 时 `drawContext.canvas.saveLayer(Rect(0,0,w,h), Paint().apply{alpha=opacity})` 把填充+全部描边整层离屏绘制后一次合成，`finally { restore() }`；`DanmakuLayer` 内用 `remember(messages,density,keywords)` 过滤，速度用虚拟时间，轨道全忙时跳过不回落叠字。
- 最终修复（bug1，`LiveViewModel.kt`）：`toggleDanmaku()` 原来只改内存 `danmakuEnabled`，而 `startWatching` 用 `settings.danmakuDefaultOn` 重置，导致抽屉/顶栏/控制栏关闭弹幕后强杀重开又变开。现在 `toggleDanmaku()` 读取 `next = !_ui.value.danmakuEnabled`，写入 `prefs` 的 `setting_danmaku_default`，同时更新 `danmakuEnabled = next` 与 `settings.danmakuDefaultOn = next`；`setDanmakuDefault(enabled)` 也同时更新 `danmakuEnabled` 与设置。`DualLiveUi.kt` 设置页说明改为“进入直播间时自动显示，与弹幕开关同步”，抽屉注释同步。三个入口与设置页现在共用同一份持久化偏好。
- 构建：最终 `:app:assembleDebug :app:assembleRelease` BUILD SUCCESSFUL（1m28s），日志 `tools/tmp/build-0.13.4-final.log`。版本 `versionCode 17 / versionName 0.13.4`（`app/build.gradle.kts`）。最终产物（已覆盖 `dist/`）：`DualLive-0.13.4.apk` 14,213,646 bytes，SHA-256 `012ba3a7df31cc61c4f99e5229ef0cbb9fd96dfabfcff2e5d462b246ab797a3c`；`DualLive-0.13.4-debug.apk` 21,360,303 bytes，SHA-256 `156c7456ba0ebb242be2268d1ef47192fe1d2c4098ca3a87564bfc12d6cdd72d`。0.13.3 及更早包保留。最终 release 已 `adb install -r --no-streaming` 覆盖安装，`dumpsys package` 读到 versionCode=17/versionName=0.13.4，首页显示 v0.13.4。
- 真机验收（最终包，华为 MatePad 11 DBY-W09 / HarmonyOS 4.2.0.213 / 2560×1600 @400dpi；首轮构建的量化数据见下）：单路在播虎牙 441195 播放，uiautomator 读到 `暂停 / 播放中 / 画面静音 / 画面音量 / 45 / 直播延迟 / 画面延迟减少0.5秒 / 0.5s / 画面延迟增加0.5秒 / 自动对齐 / 画面清晰度 / 画面 / 蓝光30M / 弹幕 开 / 弹幕设置 / 17sp / 全屏`，旧顶部画质胶囊与旧底栏已不存在。显隐：点画面一次后 uiautomator 只剩空根节点、系统栏隐藏；暂停下 0.9s 两帧像素差 441,576 px（>24，bbox x30..2038 y183..820）证明弹幕仍滚动；再点恢复。静音 58→0→58；音量 19→50→61；延迟 ±0.5、画质 5 档（蓝光15M 最高码率 / 蓝光8M 8000 kbps / 蓝光4M 4000 kbps / 超清 2000 kbps / 流畅 500 kbps）切换并恢复、全屏进出均正常，控件不误隐藏控制栏。抽屉字号/速度/透明度/密度/占用画面/最大行数/关键词均实时生效；2 行+上半屏暂停帧差仅 2 轨（y260–380），3 行+上半屏仅 3 轨（y263–505）且在上半屏内；IME/返回/遮罩行为正常。设为 `20sp / 较快1.25× / 80% / 70% / 上半屏50% / 3行 / 关键词666` 强杀重开读数全部保持。透明度：以弹幕关暂停帧为干净背景，ROI(0,230)–(2560,1440) 亮度差，20% 亮 p99=+48.0/+47.1、max≈+50（≈255×0.2）、暗 p1=-26.8/-22.7、min=-50，|Δ|>60 为 0 px，暗描边像素 0；100% 亮 p99=+239.8、max=253.9、暗 p1=-112.3、min=-188.2、强对比 156,053 px、暗描边 41,505 px；80% 线性一致；弹幕关后暂停帧差 0 px。分屏：对话框预填同一在播虎牙房间 → 左右分屏，顶栏“弹幕：解说间”；画面音量 61→9、解说音量 29→95，画面静音 0 时解说仍 95；解说清晰度 5 档可切；自动对齐画面蓝光15M vs 解说超清提示“两路画面差异过大或匹配不可靠，请手动微调延迟”（采样“正在采样两路画面… 90%”，连点无异常），解说也调蓝光15M 后提示“两路已基本对齐（偏差约 0.0 秒）”；单路点自动对齐提示“请先添加解说直播间，再使用自动对齐”。
- 最终包“显示弹幕”持久化复验：抽屉关闭 → 控制栏“弹幕 关”、抽屉“弹幕已关闭，直播继续播放” → `am force-stop` 后重开进入同一房间，控制栏仍“弹幕 关”、抽屉仍显示关闭 → 抽屉打开 → 控制栏“弹幕 开” → 再次强杀重开进入仍“弹幕 开”。随后恢复默认 `17sp / 中 1.0× / 100% / 100% / 全屏 100% / 不限 / 关键词空 / 显示弹幕开` 并返回首页（设备仍保留此前会话的播放偏好：画面音量 45、延迟 0.5s、清晰度 蓝光30M；未清 App 数据）。
- JVM 单测（在最终持久化补丁之前运行；补丁只改 `toggleDanmaku`/`setDanmakuDefault` 与文案，不在这些用例的覆盖范围内；补丁后重新构建 debug/release 成功）：新增 `app/src/test/java/com/okbk/duallive/DanmakuFilterTest.kt` 18 项全过；全套 66 项 **63 通过、3 失败、0 错误、0 跳过**。3 项失败均为依赖抖音测试房间实时状态的既有联网用例：`DouyinDanmakuClientTest.receivesChatFromDouyinRoom`、`StreamResolverTest.douyinPrefixResolves`、`StreamResolverTest.douyinRoomLinkResolvesToHls`（返回“这个抖音直播间当前未开播或已结束：东方甄选：美好生活，尽在东方甄选~”）。其余 AccountSessionTest 17、AutoAlignerTest 6、BilibiliDanmakuClientTest 1、BogusSignerTest 2、DanmakuFilterTest 18、DouyuDanmakuClientTest 2、HuyaDanmakuClientTest 2、QualitySelectorTest 6、StreamResolverTest 11（2 fail）、DouyinDanmakuClientTest 1（fail）。日志 `tools/tmp/bughunter-tests.log`，XML `app/build/test-results/testDebugUnitTest/`。
- 未修复/未验证：①[Low，未隔离] 暂停中打开关键词输入框（IME 弹出）后视频自动恢复播放（`已暂停`→`播放中`），代码无明显路径，adb 无法可靠复现该输入过程，暂记录为风险；②[Low/UX] 自动对齐状态文字出现时 dock `FlowRow` 在 2560px 宽屏上由 1 行折 2 行，控件短暂跳动并多遮画面，未改布局；③[Info] 抽屉滑块只能拖动不能点轨道跳值；30sp 首条弹幕与左上标签轻微重叠（17sp 正常）；IME 弹出时视频窗格缩小带黑边；④未真机实测：中文屏蔽关键词端到端生效（仅 ASCII 关键词输入/清空/持久化 + 18 项离线单测）、设置页与抽屉一致性及设置页两个开关、关闭 `tapToHideOverlays` 后行为、画中画/竖屏/移除解说/弹幕来源切换、每帧过滤与绘制性能剖析。
- 文档与截图：`README.md` 已更新为 0.13.4（顶部标题/简介/callout/安装包大小与 SHA-256、新增 0.13.4 章节、其他已有功能、单元测试、工程结构、已知限制）。最终构建实拍截图：`dist/screenshots/dock-controls-0.13.4.png`、`danmaku-drawer-0.13.4.png`、`danmaku-drawer-advanced-0.13.4.png`、`danmaku-opacity-20-overlays-hidden-0.13.4.png`（20% 透明度+隐藏浮层，弹幕仍显示且很淡）。原始截图与 UI dump 在 `tools/tmp/final-*.png` / `final-*.xml`。

## 0.13.5 增量记录（2026-12-17）：深色玻璃单行控制栏、移除全屏、弹幕纯色填充

- 版本：`app/build.gradle.kts` 升为 `versionCode 18 / versionName 0.13.5`；`install-via-adb.bat` 指向 `dist\DualLive-0.13.5.apk`。README 顶部标题/简介/安装说明、新增 0.13.5 章节、其他已有功能、工程结构、已知限制已同步；0.13.4 及更早章节保留为历史记录，不改动其“已验证”事实描述。
- 弹幕（`DanmakuLayer`）：彻底移除所有黑色描边/阴影绘制（旧实现的 9 方向偏移 `drawText` 描边不再绘制），任何字号、不透明度下都只画纯色填充文字；低不透明度仍由整层组透明度（`saveLayer`）实现，20% 很淡且不会因多层叠加发黑。
- 底部浮动控制栏（`PlayerControlDock`）：重新设计为深色玻璃胶囊、永远单行（窄屏横向滚动，不再折行）。控件：播放/暂停（仅图标，无“播放中/已暂停/准备中/缓冲中/未载入”等状态胶囊）、画面音量、解说音量（仅双路同屏）、直播延迟（双路时用“画面/解说”分段选择要调的路）、自动对齐（仅双路同屏出现）、画面清晰度、解说清晰度（仅双路）、弹幕开关、弹幕设置入口（移除按钮上的字号读数等冗余信息）。
- 全屏功能整体移除：删除 dock 最右的全屏/缩小按钮、`LiveViewModel` 的 `fullScreenSlot` 状态与 `openFullScreen`/`closeFullScreen` 方法、`PlayerScreen` 的全屏分支；PiP（画中画）保留不变。
- 自动对齐：单路时完全不显示入口；双路时按钮内只显示转圈/“对齐 N%”，长结果改为在 dock 上方短暂浮出的提示（约 3.6 秒自动消失），不会把 dock 挤成两行。
- 交互保持：点一次画面显示顶栏与底部浮动栏，再点一次全部隐藏；弹幕属于观看内容，隐藏浮层时仍显示，由弹幕开关控制。
- 发布与验收：正式包和调试包构建成功，大小与 SHA-256 见 README。MatePad 11 覆盖安装，首页确认 v0.13.5；虎牙 919191 播放与弹幕可用；横屏单路无对齐入口、双路对齐时底栏保持单行，轻点画面可隐藏/恢复控件，弹幕设置实测调至 20%。JVM 63/66 通过，2 个斗鱼用例房间未开播、1 个虎牙用例未收到聊天；未逐项验收竖屏与仅解说源画中画。
- 复核修正：对齐提示计时移到 PlayerScreen，浮层显隐不再重启计时；仅用解说源时音量、清晰度和 PiP 绑定实际播放路；版本文案统一读取 BuildConfig.VERSION_NAME。
- 历史记录未改动：README 的 0.13.4 真机验证与 66 项 JVM 单测（63 通过/3 项抖音联网失败）等描述仍是 0.13.4 的事实，不代表 0.13.5。
