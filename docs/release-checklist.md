# APK 上架检查单

> **读取时机**：仅在把 APK 发布到应用商店上架前（含对外分发）逐项执行本检查单。版本开发阶段不读取本文件、不执行其中项，除非版本计划明确列入或用户明确要求。
>
> 本检查单与具体版本无关：每次对外发布重新过一遍，不在文件内记录历史结论与过往版本结果。

## 1. 版本与元数据

- [ ] `app/build.gradle.kts` 的 `versionName` / `versionCode` 符合既定策略（`major.minor.patch`，`versionCode = major*10000 + minor*100 + patch`），且与本次发布约定一致。
- [ ] `app/build/outputs/apk/release/output-metadata.json` 的 `versionCode`、`versionName` 与上项一致。
- [ ] 应用名、桌面图标、ActionBar 标题为对外文案；`res/values/strings.xml` 无占位或测试文案。
- [ ] `AndroidManifest.xml` 未保留调试用组件、`android:debuggable`、多余的 `exported="true"`。

## 2. 签名与密钥

- [ ] 使用**正式发布密钥**，不是本机验证密钥；换钥后已安装用户必须卸载重装，需在发布说明中提示。
- [ ] 根目录 `keystore.properties` 存在，且被 `.gitignore` 覆盖（`keystore.properties`、`release-keystore.jks`、`*.jks`、`*.keystore`）。
- [ ] 密钥文件与口令未提交到仓库、未写入文档、未出现在构建日志。
- [ ] `apksigner.bat verify --print-certs app/build/outputs/apk/release/app-release.apk` 退出码 0，证书指纹与发布密钥一致。

## 3. 混淆与优化

- [ ] release 优化按 `AGENTS.md` 的 AGP 9 DSL 约束配置，产物经过 R8，未回退旧语法。
- [ ] `app/src/main/keepRules/rules.keep` 覆盖反射 / JNI / 序列化入口：ONNX Runtime（评测内核）、数据类字段（Gson/JSON 解析）、`AndroidManifest` 声明的组件。
- [ ] 混淆构建的冒烟路径全部可用（见第 6 节）；出现 `ClassNotFoundException` / `NoSuchMethodError` 时优先检查 keep 规则。
- [ ] 保存本次 `build/outputs/mapping/release/mapping.txt` 用于线上崩溃还原（不入库）。

## 4. 资源与打包内容清理

- [ ] release 产物不含内置发音模型（`assets/models/` 为空）；eSpeak G2P 数据（`assets/espeak-ng-data/`）保留。
- [ ] 无遗留调试资源：临时 drawable / layout / 测试 JSON、未引用的字符串与颜色、开发期临时文件。
- [ ] 未打包 `local.properties`、`keystore.properties`、`docs/` 下的证据与计划文件、`*.db` 调试数据。
- [ ] `lintDebug` 无新增 `UnusedResources`、`MissingTranslation` 等告警，或已确认可接受并记录原因。
- [ ] 包体大小与上次对外发布相比无异常增长（如新增模型、语料、大图）。

## 5. 构建与验证

本地验证命令与判定以 `development-process.md` 的「自检与验证」为准（本次发布需包含 `testDebugUnitTest`、`lintDebug` 与 `connectedDebugAndroidTest`）；上架构建额外执行：

```bat
.\gradlew.bat clean
.\gradlew.bat assembleRelease
```

- [ ] 上述命令退出码均为 0，无新增 Error。
- [ ] `connectedDebugAndroidTest` 在可用设备上通过（无设备时记录未覆盖范围）。
- [ ] 产物为已签名的 `app/build/outputs/apk/release/app-release.apk`。

## 6. 安装与冒烟

```bat
adb install -r app/build/outputs/apk/release/app-release.apk
```

- [ ] 冷启动进入内容库列表，类目筛选、加载更多、下拉刷新可用。
- [ ] 详情页：音频播放/暂停、进度条拖动、LRC 高亮、跟读入口正常；跟读返回后按离开前状态恢复播放。
- [ ] 跟读：录音 → 评分展示 → 选段切换 → 完成校验 → 完成页整篇评分，全链路可用。
- [ ] 模型路径：release 无内置模型，在线下载完成后可评分；下载中断后可续传。
- [ ] 离线路径：已缓存文章可读、可播；未缓存文章显示空态而非崩溃。
- [ ] 浅色与深色主题各核对一遍主要页面；全程 `logcat` 无 `FATAL`。

## 7. 商店物料与合规

- [ ] 隐私政策可访问，且与实际权限一致：录音（`RECORD_AUDIO`）、网络访问。
- [ ] 权限用途说明覆盖「录音用于发音评测、音频仅本地处理」等关键表述。
- [ ] 学习内容来源与授权可追溯（VOA 公共领域音频/文本），无第三方受限素材。
- [ ] 商店截图、简介、更新说明与实际功能一致；模型下载的体积与网络需求已提示。
- [ ] `targetSdk` 满足商店当前要求。

## 8. 已知限制与注意事项

- 发音模型为 200 MB 级资源，首次使用需联网下载；下载未完成时评分不可用，UI 必须有明确提示，不得表现为崩溃或静默失败。
- 评分阈值为实验性标定结果，发布说明中不得承诺绝对准确度。
- 评测内核仅支持 `arm64-v8a`，其他 ABI 设备的降级表现需在发布前确认。
- release 变体不含内置模型，无法用内置模型夹具验证评分；验证只能走下载通道或 debug 变体。
- 本检查单不记录 APK 哈希与体积（每次构建都会变化），只验证配置与运行结果。
