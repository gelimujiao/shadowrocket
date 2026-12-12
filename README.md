<p align="center">
  <img src="docs/images/banner.jpg" alt="Shadowrocket for Android" width="100%" />
</p>

<div align="center">

# Shadowrocket for Android (SR-Android)

[![Platform](https://img.shields.io/badge/Platform-Android%20%7C%20Tablet%20%7C%20Android%20TV-blue?logo=android)](https://github.com/gelimujiao/shadowrocket)
[![Android API](https://img.shields.io/badge/API-26%2B%20(Android%208.0%2B)-brightgreen?logo=android)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.9.23-purple?logo=kotlin)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/UI-1%3A1%20iOS%20UIKit%20Port%20(Compose)-2473BD?logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Core](https://img.shields.io/badge/Core-sing--box%20%2F%20gVisor-orange)](https://sing-box.sagernet.org)
[![License](https://img.shields.io/badge/License-GPLv3-green.svg)](LICENSE)

**1:1 像素级复刻 iOS Shadowrocket 2.2.92 (Build 3445) 界面与交互架构**  
专为 **Android 手机、平板/折叠屏、Android 智能电视 (TV)** 打造的原生移植客户端，并在保持界面完全一致的前提下增强了分应用代理、实时 TCP 延迟测试与规则即时匹配等 Android 特性。

[1:1 iOS UI 复刻细节](#-11-ios-ui-像素级复刻清单) • [功能特性](#-功能特性) • [技术架构](#-系统技术架构) • [快速构建](#-构建与运行)

</div>

---

## 🎨 1:1 iOS UI 像素级复刻清单

基于对 `Shadowrocket_2.2.92.tipa` 的 REA 逆向元数据、色值表、字体与视图层级完整提取，安卓端实现逐项精准对齐：

| UI 维度 | iOS 原版实测规范 | Android 移植实现 |
| :--- | :--- | :--- |
| **精确色值系统 (`UIColor`)** | 导航栏/主题蓝 `#2473BD` (`RGB 36,115,189`)、选中橙点 `#FF9400`、测速绿 `#45995E`、超时红 `#CE5747`、删除红 `#ED402E`、浅色底 `#F5F5F5`、深色底 `#000000` / 单元格 `#1A1A1A` | 完整还原 `ShadowrocketColors` 浅色/深色动态色板，并支持 **`设置 → 外观 → 颜色`** 自定义十六进制配色 |
| **原生矢量图标与字体** | 内置 `Shadowrocket.ttf` 134 枚图标字形 + `SFMono-Regular.otf` 等宽字体 + 259 枚 `FlagKit` 国旗 | 直接集成至 `res/font/shadowrocket_icons.ttf`、`res/font/sf_mono_regular.otf` 与 `assets/flags/*.png` |
| **4 大底部标签栏 (`DLWTabBarViewController`)** | **首页** (`\uE928`) · **配置** (`\uE963`) · **数据** (`\uE964`) · **设置** (`\uE94B`) | 精确 50dp 紧凑 iOS `UITabBar`，无 Material 3 胶囊背景，选中 `#2473BD`，未选中 `#808080` |
| **顶部导航栏 (`DLWNavigationBar`)** | 44dp 紧凑高度、居中 `18sp` 粗体白字、首页/配置页左扫码 (`\uE902`) 右加号 (`\uE95B`)、状态栏同色沉浸 | `IosNavigationBar` + 动态状态栏着色，子页面带标准 `< 返回` 导航 |
| **首页 (`DLWHomeViewController`)** | 顶部控制组（`未连接/已连接` + iOS 蓝色 `UISwitch`、`全局路由`、`连通性测试` + `(i)`）→ `本地节点`（含分组/粘贴/刷新/排序 4 图标）→ `DLWServerTableViewCell`（10dp 橙点 + FlagKit 国旗 + 节点名 + 10sp 大写协议 + 12sp 延迟 + 蓝色 `(i)`）→ `添加节点` → 底部提示 | 逐行 1:1 复刻，支持真实 TCP 并发测速、剪贴板批量导入、延迟排序及完整 `编辑节点` 表单 |
| **配置 (`DLWConfigsViewController`)** | `恢复默认配置` / `导入...` / `Wi-Fi 上传` / `模块` / `测试规则` + `本地文件`（橙点默认、蓝勾启用）+ 完整 `DLWConfigViewController` 子菜单（通用/规则/Hosts/重写/MITM/脚本/纯文本编辑） | 内置官方 `default.conf`（616 条规则），支持 **`测试规则`** 实时规则匹配与 `SFMono` 纯文本编辑 |
| **数据 (`DLWDataViewController`)** | 云端备份 · Android TV 局域网同步 · 日志（自动删除 / 代理 / DNS）· 服务器节点（覆盖/重命名/导入/导出/清空）· **统计**（开始/连接时间、全部/代理/直连三列流量网格、直连/代理/拒绝柱状图） | 逐节 1:1 复刻 `DLWDataViewController` 与 `DLWStatisticsViewController` |
| **设置 (`DLWSettingsViewController`)** | 语言 · 高级（测试方法/小组件/捷径/诊断/**外观**）· 隧道（按需求连接/隧道/代理/TCP/UDP/Tailscale）· 权限 · 更新 · 其它 · 重置 · 关于 | 完整 8 分区 1:1 复刻；**外观** 支持实时切换浅色/深色与 **`传统样式`**（InsetGrouped 圆角分组 vs 经典全宽分组） |

---

## 🌟 功能特性与 Android 增强

- **全协议解析与配置生成**：支持 Shadowsocks (2022/AEAD)、VMess、VLESS (XTLS/Reality)、Trojan、Hysteria 2、TUIC v5、WireGuard、Snell、HTTP/SOCKS5。
- **真实延迟测速**：点击首页 **`连通性测试`** 并发测试所有节点 TCP 握手延迟（毫秒级绿色/超时红色显示）。
- **剪贴板与批量导入导出**：自动识别 `ss://`、`vmess://`、`vless://`、`trojan://`、`hysteria2://`、`tuic://` 单条/多行/Base64 订阅，并自动匹配 259 枚 `FlagKit` 国旗。
- **分应用代理（Android 专属增强）**：位于 `设置 → 隧道 → 分应用代理`（与 `设置 → 其它 → 分应用代理`），通过 `PackageManager` 读取设备已安装应用并按 App 粒度放行/代理。
- **三端原生适配**：
  - **手机端**：标准 iOS 4-Tab + 导航栈布局。
  - **平板 / 折叠屏**：复刻 iPad `DLWSplitViewController`（左 360dp 主栏 + 右详情栏）。
  - **Android TV**：沿用 Shadowrocket 深色 `#000000`/`#1A1A1A` + `#2473BD` + `#FF9400` 橙点与 FlagKit，全面支持遥控器 D-Pad 焦点操作。

---

## 📐 系统技术架构

```mermaid
graph TD
    subgraph UI ["1:1 iOS UI 层 (Jetpack Compose + Shadowrocket.ttf + FlagKit)"]
        Phone["📱 手机 (4-Tab + IosNavigationBar)"]
        Tablet["💻 平板 (iPad SplitView 双栏)"]
        TV["📺 Android TV (D-Pad 深色大屏)"]
    end

    subgraph Core ["业务与持久化层"]
        Persist["AppPersistence (节点/路由/外观持久化)"]
        Parser["ShadowrocketConfParser / NodeUriParser / RuleMatcher"]
        Ping["LatencyTester (并发 TCP 延迟测试)"]
        Apps["InstalledAppsLoader (真实分应用列表)"]
    end

    subgraph VPN ["Android 系统网络层"]
        VpnSvc["ShadowrocketVpnService (TUN 虚拟网卡)"]
        TileSvc["ShadowrocketTileService (下拉快捷磁贴)"]
        SingBox["SingBoxConfigGenerator -> sing-box Core"]
    end

    UI --> Core
    Core --> VPN
```

---

## 🛠️ 构建与运行

### 直接下载成品 APK
前往 [Releases / Tags](https://github.com/gelimujiao/shadowrocket/releases) 下载最新 `Shadowrocket-2.2.92-android.apk`，支持手机、平板及 Android 电视直接安装。

### 本地编译
```bash
# Windows
gradlew.bat assembleDebug

# Linux / macOS
./gradlew assembleDebug
```
产物路径：`app/build/outputs/apk/debug/app-debug.apk`。

---

## 📄 免责声明

本项目独立重构实现，仅供个人技术学习与合规网络测试使用，与 Shadow Launch Technology Limited 官方无任何隶属关系。
