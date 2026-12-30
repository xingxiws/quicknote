# 随手记 / Quick Note

随手记是一款本地优先的一日一页记事 App：记录、离线语音和黄历都在本机，只有“关于”里的检查更新会联网；支持软件内中英文切换：能写文字、画/贴/拍图片、用本机离线中文语音输入，按时间自动识别提醒，还有今日、本周、本月总结和本地农历黄历。

**它是“随手记 + 便签”二合一**：时间线按日期随手记，便签随时记、随时插照片，还能直接调起相机拍一张就插进便签里。

- 应用名：随手记（中文）/ Quick Note（英文）
- 版本：1.9.05（versionCode 82）
- 包名：`com.xingxi.shousuiji`
- 系统要求：Android 8.0 及以上（minSdk 26）
- 语言：中文 / English，可在软件内通过右上角 ⋯ → Language / 语言 切换，并保存在本机
- 网络权限：仅用于“关于”里的检查更新
- 本仓库只包含当前发布的普通版。

## 界面预览

应用内有五套外观（纸页、极简、夜墨、竹青、靛夜）；使用说明和主题选择都能在右上角菜单打开。下面两张是用应用主题和字体渲染的界面示意，示例数据，不是实机截图：

| 纸页 | 夜墨 |
| --- | --- |
| ![纸页](screenshots/01-paper.png) | ![夜墨](screenshots/02-night.png) |

## 功能

- 日期页：今天一页，左右滑动翻到前一天或后一天；每条记录可勾选完成，之前未完成的会带到今天，支持展开和收起。
- 记录：底部输入文字；中文界面支持离线中文语音输入，英文界面隐藏语音入口。每条可编辑、删除、移到便签。
- 时间提醒：记录里的“明天八点”“本周五早九点”“12 月 20 日 15:30”等会解析成提醒时间，使用系统闹钟级调度；可点提醒标注取消。英文界面目前只识别数字日期时间（例如 `2026-12-24 08:00`），英文自然语言提醒暂不支持。
- 便签与随手记二合一：文字便签和多图便签，可随时插入相册照片，也能调起相机当场拍照插入；支持搜索、粘贴、长按拖动排序、全屏缩放、裁剪、旋转、删图。
- 备份：便签抽屉右上角可导出 ZIP（文字、图片、创建时间、修改时间），可导入自己的 ZIP 或旧 JSON 备份；导入按内容去重，不删除现有便签。
- 本地黄历：中文界面在日期下方显示农历、干支生肖、节日和“宜/忌”；英文界面只显示简单农历日期并隐藏干支生肖、节日和宜忌。全部离线计算。
- 总结：顶部可看今日总结，右上角可看本周、本月总结；支持五套外观和四档内容字体大小。
- 中英切换：首次打开跟随手机系统语言，选择保存在本机；切换语言不会翻译已经写下的记录和便签。英文界面应用名为 Quick Note；英文版暂不支持语音输入。
- 关于页版本号、作者两行右侧居中有一枚 64dp 的小圆猫头像。
- 检查更新：关于页可检查 GitHub 公开仓库、展示更新说明、下载并校验 APK，下载后可安装，安装成功后自动删除安装包。
- 本地优先：记录、便签、离线语音、黄历都在本机完成；只有检查更新时联网。没有账号、云同步、广告或统计分析。

## 安装

1. 下载本仓库的 [`apk/随手记.apk`](apk/随手记.apk)。
2. 如果手机提示，允许当前文件管理器安装未知来源应用，然后点击 APK 安装。
3. 首次使用语音时允许麦克风；要收到提醒，请允许通知，并在系统提示时允许“闹钟和提醒”（精确闹钟）权限。
4. 旧版同一签名普通版可以直接覆盖安装，时间和便签数据保留。
5. 安装后在右上角 ⋯ → Language / 语言 可以切换中英文。

如果你下载的是源码 ZIP，里面不包含 APK；安装包单独在交付文件或 GitHub 仓库的 `apk/` 目录。

## 需要的权限

| 权限 | 用途 |
| --- | --- |
| `android.permission.RECORD_AUDIO` | 仅在点大话筒或便签编辑器的“语音输入”时录制声音，用于本机离线识别；不保存录音原件 |
| `android.permission.POST_NOTIFICATIONS` | 提醒时间到了、每晚小结提醒 |
| `android.permission.RECEIVE_BOOT_COMPLETED` | 重启手机后恢复已设置的提醒 |
| `android.permission.SCHEDULE_EXACT_ALARM` | 让提醒尽量准点；部分 Android 版本还要在系统设置里允许“闹钟和提醒” |
| `android.permission.INTERNET` | 仅用于“关于”里的检查更新和下载新版 APK |

应用只在“检查更新”时访问 GitHub 公开仓库，不申请位置、通讯录或存储卡权限（插图走系统文件选择器，照片由系统相机应用提供）。

## 从源码构建

环境：JDK 17、Android SDK Platform 35、Android SDK Build-Tools 35.0.0；工程使用 Android Gradle Plugin 8.7.3 和 Gradle Wrapper 8.9。

```bash
# 在项目根目录；Android Studio 会自动生成 local.properties
./gradlew :app:assembleDebug
# 输出：app/build/outputs/apk/debug/app-debug.apk
```

离线语音运行库和模型已经放在 `app/libs/`、`app/src/main/assets/sherpa/`，不需要联网下载语音模型；因此源码包和 APK 都比较大。发布版签名密钥不包含在仓库里：

```bash
cp keystore.properties.example keystore.properties
# 填入自己的 .jks 路径、口令和别名
./gradlew :app:assembleRelease
```

## 源码结构

- `app/src/main/java/com/xingxi/shousuiji/`：日期页、便签、提醒、黄历、离线语音和总结
- `app/src/main/res/`：图标、动画、颜色、字符串和界面资源
- `app/src/main/assets/`：字体、许可、中文使用说明 `guide.md`、英文使用说明 `guide_en.md`，以及离线语音模型
- `app/libs/`：sherpa-onnx、Kotlin 标准库、lunar-java
- `licenses/`、`THIRD_PARTY_NOTICES.md`：第三方组件许可
- `screenshots/`：README 截图（如已生成）

## 第三方组件

离线语音使用 sherpa-onnx（Apache 2.0）和 ONNX Runtime（MIT）；Kotlin 标准库为 Apache 2.0；黄历使用 lunar-java（MIT）；字体为霞鹜文楷（SIL OFL 1.1）。完整许可文本见 `licenses/` 和 `THIRD_PARTY_NOTICES.md`。应用代码本身的权利归作者所有，第三方组件遵循各自许可。

## 数据和备份

日期记录和便签保存在本机应用私有目录。卸载或清除应用数据会删除这些内容；请先用便签抽屉的“导出”保存备份。备份只包含便签抽屉里的文字和图片，不包含日期页时间线；备份文件是明文，请自行保管。

---

## English

**Quick Note** (随手记) is a fully offline Android daily-notes and memo app. It combines a date-based timeline with a memo drawer: write text, add photos from the gallery, take a photo and insert it directly into a memo, use offline Chinese voice input in the Chinese interface, set time reminders, view a local Chinese almanac in the Chinese interface, and see daily, weekly, and monthly summaries.

The app has an in-app Chinese/English switch (top-right ⋯ → Language / 语言); the first launch follows the phone's system language. In the English interface the app is called **Quick Note**, and existing notes and images are left as you wrote them. Voice input is not available in the English interface because the offline voice recognition is Chinese-only; switching back to Chinese restores it. The English interface shows only a simple lunar date, hiding the sexagenary cycle/zodiac, festivals, and auspicious/avoid entries. Reminders currently recognize numeric dates and times such as `2026-12-24 08:00`; English natural-language reminders are not yet supported.

- Package: `com.xingxi.shousuiji` · Android 8.0+ · no network permission
- Download: [apk/随手记.apk](apk/随手记.apk)
- English user guide: [docs/UserGuide_EN.md](docs/UserGuide_EN.md)
