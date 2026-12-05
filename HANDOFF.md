# 交接文档 · 安全守护 SafetyGuard

> 这份文档的唯一目的：**在本地任何副本被清空后，仅凭 GitHub 仓库就能重新接手这个项目。**
> 最后更新：2026-12-03（v1.1.0 收尾）；仓库 `alfhbert/DoubaoCreate_01_FGarud`，main 分支。

---

## 1. 项目是什么

家用（非商用）的安卓互助守护应用：两台手机配对后互相可见电量、充电状态、位置、通话状态，支持低电量提醒、安全区域离开提醒、可疑来电提醒、SOS 求助、防骗课堂。面向老年用户，界面字号可放大。

| 项 | 值 |
|---|---|
| 包名 | `com.safeguard.app` |
| 版本 | versionCode **2** / versionName **1.1.0** |
| SDK | minSdk 26（Android 8.0）/ targetSdk 34 / compileSdk 34 |
| 语言 | Kotlin 1.9.24，AGP 8.5.2 |
| 构建工具 | Gradle **8.7**（仓库不含 wrapper，见第 6 节） |
| 仓库 | https://github.com/alfhbert/DoubaoCreate_01_FGarud |
| 署名 | alfhbert（开源公开） |

## 2. 从零恢复开发环境

```bash
git clone https://github.com/alfhbert/DoubaoCreate_01_FGarud.git SafetyGuard
cd SafetyGuard

# 环境：JDK 17、Android SDK（platform 34 + build-tools 34.0.0）、Gradle 8.7
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk

# 首次构建必须联网（Gradle 需拉取 listenablefuture 等依赖，离线模式会失败）
gradle clean testDebugUnitTest      # 全量单元/集成测试，应 81/81 通过
gradle assembleDebug                # 调试包
gradle assembleRelease              # 正式包（无密钥时自动降级为 debug 签名）
```

低配机器（2 核 4GB）建议加参数，否则容易 OOM：

```bash
gradle clean testDebugUnitTest --no-daemon --max-workers=1 -Dorg.gradle.jvmargs="-Xmx512m"
```

产物：`app/build/outputs/apk/{debug,release}/`，测试报告：`app/build/reports/tests/testDebugUnitTest/index.html`。

## 3. 签名密钥（**只在本地，绝不入库**）

| 项 | 值 |
|---|---|
| keystore 文件 | `safetyguard-release.jks`（约 2.7KB） |
| 别名 alias | **`safetyguard`**（注意不是 `safeguard`，写错会报 `No key with alias 'safeguard' found`） |
| 证书 DN | `CN=SafetyGuard, OU=Home, O=HomeUser, L=Harbin, ST=Heilongjiang, C=CN` |
| 证书 SHA-256 | `346d209af0d3d21edc6fa9a5cbae370cbaae1bd153a3554e6d7e6ae160f10220` |
| 密码 | 与 keystore 同目录的密码文本文件，**不要写进仓库、不要提交、不要贴到聊天公开区** |

构建时通过环境变量注入：

```bash
export SAFEGUARD_KEYSTORE=/path/to/safetyguard-release.jks
export SAFEGUARD_KEYSTORE_PASS='<keystore 密码>'
export SAFEGUARD_KEY_ALIAS=safetyguard
export SAFEGUARD_KEY_PASS='<key 密码>'
gradle assembleRelease
```

**这把钥匙丢了会怎样**：无法再发布能覆盖升级的正式包，已安装的手机必须卸载重装（数据丢失）。所以清空本地磁盘前，**必须先确认 keystore 与密码另有备份**。

校验已签名包：

```bash
$ANDROID_HOME/build-tools/34.0.0/apksigner verify --verbose --print-certs app-release.apk
$ANDROID_HOME/build-tools/34.0.0/aapt2 dump badging app-release.apk
```

正常结果：`Verified using v2 scheme: true`（v1/v3 为 false，minSdk 26 下可接受），证书指纹与上表一致。

## 4. 代码地图

```
app/src/main/java/com/safeguard/app/
├── App.kt                 应用初始化（Prefs 初始化、通知渠道）
├── MainActivity.kt        单 Activity + 4 个 Fragment + 底部导航
├── PairActivity.kt        配对页（生成 6 位码 / 输入码加入）
├── AntiFraudActivity.kt   防骗课堂（静态内容页）
├── SafeguardService.kt    前台服务：电量/通话/定位采集 + 发布 + 订阅 + 低电量与围栏判定
├── StatusHub.kt           进程内状态中枢（myStatus / remoteStatus / connected / 监听器）
├── BootReceiver.kt        开机自启
├── net/
│   ├── MqttManager.kt     Paho MQTT 封装，守护码/设备号变化时先 teardown 再重连
│   ├── Payload.kt         PayloadCodec：AES-256-GCM 加解密（10,000 轮派生 + 密钥缓存）、topicId 脱敏
│   └── DeviceStatus.kt    15 字段状态模型（Gson）
├── ui/
│   ├── HomeFragment.kt    服务状态 / 权限卡 / 配对卡 / 双方设备卡 / SOS / 快捷入口
│   ├── MapFragment.kt     osmdroid 地图，双方标记 + 距离
│   ├── EventsFragment.kt  事件列表（类型色条 + 图标 + 空态）
│   └── SettingsFragment.kt 设备名 / 服务开关 / 阈值 / 安全区 / 黑名单 / 大字体 / 关于
└── util/
    ├── Prefs.kt           全部持久化（SharedPreferences 名 `safeguard`）
    ├── Pairing.kt         配对与解绑的唯一入口（pair / unpair）
    ├── PermissionUtils.kt 权限检查、缺失项名称、批量申请（REQ_ALL=200）
    ├── EventsStore.kt     事件存储（键 `events_v1`，上限 200，最新在前）
    ├── EventStyles.kt     事件类型 → 颜色/图标/文案
    ├── ScamChecker.kt     号码归一化与风险判定（境外/400/800/95/106/超长/黑名单）
    ├── LocationUtils.kt   哈弗辛距离、距离与时间格式化
    ├── DeviceInfo.kt      电量与充电状态读取
    └── FontScaler.kt      超大字体模式的字号缩放
```

资源侧：`values/colors.xml` 为语义色板，`dimens.xml` 为间距/字号/圆角令牌，`styles.xml` 定义 `Widget.SafetyGuard.Card`（含 Highlight/Warn/Danger/Clickable）与按钮文本层级，`themes.xml` 为单色亮色主题。

## 5. 测试基线与已知坑

当前基线：**15 个套件 / 81 个用例，0 失败 0 错误**，`gradle clean testDebugUnitTest` 可复现。

| 套件 | 用例 | 覆盖 |
|---|---|---|
| ScamCheckerTest | 14 | 号码归一化、各类可疑号段、黑名单优先级、通讯录放行 |
| PayloadCodecTest | 6 | AES-GCM 往返、错码、篡改、垃圾输入、明文不泄露 |
| TopicSecurityTest | 6 | topic 脱敏确定性、不泄漏守护码、密钥缓存切换 |
| LocationUtilsTest | 6 | 距离计算与格式化 |
| PrefsTest | 6 | 默认值、配对语义、黑名单、deviceId 稳定 |
| UiFlowTest | 6 | 设置页回填不误触发、权限卡、低电量色阶、SOS 二次确认、事件空态 |
| MainActivityTest / PairActivityTest | 5 + 5 | 启动渲染、Tab、配对流程 |
| EventStylesTest / PermissionUtilsTest | 5 + 5 | 样式映射、权限缺项文案 |
| FunctionalChainTest / StatusHubTest / EventsStoreTest | 4 + 4 + 4 | 端到端链路、监听器、事件存储 |
| DeviceStatusTest / PairingTest | 3 + 2 | 模型序列化、配对与解绑 |

踩过的坑（会重复咬人）：

1. **Robolectric SDK 28 资源包缺 `android:drawable/seekbar_track_material`** → SeekBar 必须用项目自有 `seekbar_progress` / `seekbar_thumb`，否则 inflate 失败。
2. **重型 UI 测试类会 OOM** → 合并为单个 `UiFlowTest`，`build.gradle` 里设 `maxHeapSize = "2048m"`、`-XX:MaxMetaspaceSize=512m`。
3. **`shadowOf(Looper).idle()` 在复杂 Material 布局上长时间空转** → 改用 `supportFragmentManager.executePendingTransactions()`。
4. **超时杀 gradle 会留僵尸 `GradleWorkerMain`**，占住 `.fuse*` → `kill -9` 后删 `app/build/test-results`、`app/build/reports/tests`、`app/build/tmp/testDebugUnitTest` 再重跑。
5. **离线构建失败**：`--offline` 缺 `listenablefuture-1.0.jar`，必须联网。

## 6. 已知限制

- **仓库无 Gradle Wrapper**：`gradlew` / `gradle-wrapper.jar` 是二进制，当前推送通道只能传文本，所以没入库。用 Android Studio 打开工程，或本机装 Gradle 8.7 直接跑 `gradle`。README「发布签名说明」里那句 `./gradlew assembleRelease` 应理解为「已自行生成 wrapper 时」。
- **无深色模式**：v1.1.0 只做亮色一体化主题。
- **CI**：`.github/workflows/android.yml` 在 GitHub Actions 上已跑通（JDK 17 + 预装 Android SDK + Gradle 8.7，执行 `testDebugUnitTest` 与 `assembleDebug`）。**注意**：不要再用 `android-actions/setup-android@v3`，它在 Node 24 运行时下会失败（历史 40 次运行全红就是它导致的），现改为直接用 `ubuntu-latest` 预装的 `$ANDROID_HOME` 并显式安装 `platforms;android-34`、`build-tools;34.0.0`。
- **未上架 Release**：APK 未挂 GitHub Releases，README 留了口子。
- **安卓模拟器跑不起来**：构建机无 `/dev/kvm`，QEMU 纯软件模拟无法 boot，已放弃在本机做模拟器实测。
- **MQTT 走公共 broker**：适合家人试用与演示，不适合生产；topic 已用 SHA-256 前缀脱敏，payload 已加密，但 broker 本身是公共服务。
- **来电识别是启发式**：境外号、400/800、95、106、超长号 + 黑名单，不能替代官方反诈中心；Android 12+ 部分机型对号码读取有限制。

## 7. v1.1.0 做了什么

**8 项功能修复**

1. 服务运行中重新配对会真正重建连接（原来 `if (isRunning) return` 导致「配对成功但不同步」）；
2. 解绑统一走 `Pairing.unpair()`，首页加二次确认；
3. 前台通知显示「正在守护某某的手机」，并带「停止守护」操作；
4. SOS 改为二次确认，未配对时提示先配对；
5. MQTT topic 不再含明文守护码（`safeguard/t/<16 位 SHA-256 前缀>/dev/<deviceId>`）；
6. 密钥派生结果缓存，避免每次收发重算 10,000 轮；
7. 新增 `PermissionUtils` + 首页权限卡，列出缺哪几项并可一键去开启；
8. 设置页加 `syncing` 标志，修复开关回填触发 `recreate()` 的死循环（真机会卡死）。

**UI 统一**

语义色板（primary `#0B57D0`、green `#0D9E6B`、amber `#B26A00`、red `#D93025`、bg `#F1F3F6`）、4–32dp 间距栅格、10/16/20/圆角、12–52sp 字号层级、48dp 触控最小尺寸；9 个布局重构为卡片流，但**保留全部旧 view id**，所以既有测试无需改动。9 个新 drawable 图标 + 3 个自绘 SeekBar/圆点/标签底。

**验证方式**：不是本机构建通过就算数，而是从 GitHub 重新 `clone` 一份干净副本，在副本上跑 `clean testDebugUnitTest`（81/81）与无密钥 `assembleRelease`（降级 debug 签名成功），并用 `diff -rq` 确认仓库与本地源码零差异。

## 8. 交接后第一件事：双机真机测试

准备两台 Android 8.0+ 手机，装同一份 `安全守护-v1.1.0.apk`，都联网。

| # | 场景 | 操作 | 通过判据 |
|---|---|---|---|
| 1 | 配对 | A 生成 6 位码 → B 输入加入 | 双方首页都显示「已配对 · 守护码 xxxxxx」 |
| 2 | 电量互看 | 等 1 分钟 | 双方看到对方电量与充电状态，数值与真机一致 |
| 3 | 低电量 | 设置阈值调到 50%，让对方用到低于 50% | 己方收到低电量提醒，事件页有记录 |
| 4 | 位置 | 打开双方定位权限，各走出 100 米 | 地图上两个点都在动，距离数字随之变化 |
| 5 | SOS | 已配对时点 SOS | 弹二次确认；确认后对方立即收到强提醒并带位置 |
| 6 | 可疑来电 | 用陌生号/境外号各拨一次 | 双方都看到可疑标记，事件页有记录；通讯录号码不误报 |
| 7 | **后台存活** | 双方息屏 30 分钟 | 位置与电量仍在更新；若停更，去系统设置给「允许后台运行/自启动」白名单 |
| 8 | **断网重连** | 一方开飞行模式 1 分钟再关 | 自动重连，无需重开 App；对方看到「离线」再恢复「在线」 |
| 9 | 大字体 | 设置里开超大字体 | 六个页面文字放大且不溢出、不截断 |
| 10 | 覆盖升级 | 在已装 v1.0.0 的手机上装 v1.1.0 | 直接覆盖成功，配对关系与设置保留 |

第 7、8 项最容易不过，也最受厂商 ROM 策略影响，是这轮验收的重点。

## 9. 提交历史（v1.1.0 推送）

`8341b48` → `24e20af` → `d4a333e` → `8399ec6` → `2b2afbf` → `b2ac6c2` → `6b1378e` → `99c1415` → `d4d1ab3` → `5898774` (`HomeFragment`) → `89381ec` (`SafeguardService`) → `024f3d0` (`fragment_settings`) → `80b83f6` (`fragment_home`) → `00721e9` (`UiFlowTest`) → `2ce162f` → `18ff67c` (`strings.xml` 版本号修正) → `405cdea` (`HANDOFF.md`) → `697b43d` (CI 修复)

## 10. 如果本地被清空，恢复清单

1. `git clone https://github.com/alfhbert/DoubaoCreate_01_FGarud.git SafetyGuard`
2. 装上 JDK 17、Android SDK（platform 34 / build-tools 34.0.0）、Gradle 8.7
3. 从你自己的备份取回 `safetyguard-release.jks` 与密码文件（**不在仓库里**）
4. `gradle clean testDebugUnitTest`，确认 81/81
5. 注入四个 `SAFEGUARD_*` 环境变量后 `gradle assembleRelease`
6. `apksigner verify` 确认证书 SHA-256 为 `346d209a…f10220`，与已装用户一致
7. 需要出交付包时，按第 8 节做双机验证后再发给家人

---

如有疑问，仓库里的 `README.md`（功能与使用）、`PRIVACY.md`（隐私说明）、`SECURITY.md`（漏洞报告方式）、`CONTRIBUTING.md`（贡献指南）与本文档并列，可交叉参考。
