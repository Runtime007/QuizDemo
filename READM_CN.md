# Poké Atlas

[English](README.md) · 简体中文

Poké Atlas 是一个用 Kotlin 和 Jetpack Compose 开发的 Android 宝可梦图鉴。用户可以按物种名称模糊搜索，分页浏览匹配的物种，再选择具体的宝可梦形态查看它的特性。

## 快速运行

用 Android Studio 打开 `PokemonSearch` 目录，准备好 JDK 17 和 Android SDK 36，在 Android 8.0（API 26）或更高版本的设备或模拟器上运行 `app`。首次构建需要联网下载依赖，搜索需要访问 PokéAPI。

在项目根目录也可以使用 Gradle Wrapper。连接设备并授权 ADB 后执行以下命令。

```sh
./gradlew :app:installDebug
adb shell am start -n dev.pokeatlas/.MainActivity
```

首次打开时，欢迎页会自动进入搜索页。试着搜索 `char`，点击 `charmander` 查看特性，再返回搜索结果。运行 `./gradlew verifyDemo` 可执行单元测试和 Lint 检查，并构建调试包与测试包。要在已连接的设备上运行界面测试，请执行 `./gradlew :app:connectedDebugAndroidTest`。

## 架构说明 · MVVM + UDF

**MVVM（Model–View–ViewModel）** 划分界面、状态管理和业务逻辑的职责。**UDF（Unidirectional Data Flow，单向数据流）** 约定数据的流向。界面把用户操作封装成 `Action` 交给 ViewModel，ViewModel 发布新的 `UI State`，Compose 根据状态更新界面。

- **View** 由 Compose 组件组成，负责展示页面、上报操作，并管理输入焦点和列表滚动位置等局部状态。
- **ViewModel** 统一处理搜索、翻页、重试和返回等事件，维护搜索词、结果列表和当前选中的宝可梦。
- **Model** 包含业务模型、用例和数据仓库，负责执行搜索规则、读取缓存、请求接口并整理数据。

### 一次搜索的数据流

用户输入 `char` 并点击搜索后，如果本地没有缓存，请求会经过下图中的各层。图中两处 ViewModel 是同一个实例。

```text
           用户操作
               │
               ▼
         UI / Compose
               │
             Action
               ▼
           ViewModel
               │
             UseCase
               ▼
           Repository
               │
           Network API
               │
               ▼
            业务数据
               │
               ▼
           ViewModel
               │
            UI State
               ▼
         UI / Compose
```

1. 搜索框把输入和提交分别转换成 `AtlasAction.Edit` 和 `AtlasAction.Submit`。提交后，[AtlasViewModel](feature/src/main/kotlin/dev/pokeatlas/feature/AtlasViewModel.kt) 将搜索状态设为 `Loading`，调用 `SearchSpecies`。
2. `SearchSpecies` 规范化关键词，向 `SpeciesRepository` 请求一页数据。仓库优先读取缓存，未命中时通过 OkHttp 发起 GraphQL 查询，再把响应转换成 `SpeciesPage`。
3. ViewModel 将结果写入 `AtlasState`。[AtlasPageMapper](feature/src/main/kotlin/dev/pokeatlas/feature/AtlasPageMapper.kt) 根据状态和布局模板生成 `PageModel`。界面通过 `StateFlow<PageModel>` 接收更新，显示结果、空状态或错误提示。

**清空搜索栏**也遵循同一套规则。点击“×”或用键盘删除最后一个字符都会触发 `Edit`。ViewModel 取消未完成的请求，将搜索状态恢复为 `Idle`。页面映射器重新选出插画和推荐词，Compose 将列表重置到顶部。这个过程无需再次访问网络。

## 模块职责

[settings.gradle.kts](settings.gradle.kts) 定义了 7 个 Gradle 模块。各模块按职责划分，让界面样式、搜索规则、数据来源和接口协议可以分别修改和测试。

| 模块 | 职责 | 主要入口 |
| --- | --- | --- |
| `app` | 管理应用启动和首次欢迎状态，装配网络客户端、仓库、用例与 ViewModel，按 Android 生命周期收集页面状态。 | [AtlasApplication](app/src/main/kotlin/dev/pokeatlas/AtlasApplication.kt) · [MainActivity](app/src/main/kotlin/dev/pokeatlas/MainActivity.kt) |
| `ui` | 用 Compose 实现搜索框、推荐词、物种卡片和详情等组件，按页面模型渲染并上报用户操作。 | [AtlasApp](ui/src/main/kotlin/dev/pokeatlas/ui/AtlasApp.kt) · [ComponentRegistry](ui/src/main/kotlin/dev/pokeatlas/ui/ComponentRegistry.kt) |
| `feature` | 定义页面事件和状态，协调搜索、分页、重试及详情选择，把业务数据绑定到布局模板。 | [AtlasContract](feature/src/main/kotlin/dev/pokeatlas/feature/AtlasContract.kt) · [AtlasViewModel](feature/src/main/kotlin/dev/pokeatlas/feature/AtlasViewModel.kt) |
| `domain` | 定义物种、宝可梦和分页模型，声明仓库接口，在搜索用例中统一处理关键词和分页参数。 | [Species](domain/src/main/kotlin/dev/pokeatlas/domain/Species.kt) · [SearchSpecies](domain/src/main/kotlin/dev/pokeatlas/domain/SearchSpecies.kt) |
| `data` | 实现仓库接口，管理内存缓存，将网络数据转换为业务模型，判断是否还有下一页并归类错误。 | [DefaultSpeciesRepository](data/src/main/kotlin/dev/pokeatlas/data/DefaultSpeciesRepository.kt) · [PageCache](data/src/main/kotlin/dev/pokeatlas/data/PageCache.kt) |
| `network` | 通过 OkHttp 发送 GraphQL 查询，绑定变量、解析响应、处理协议错误，并在协程取消时终止请求。 | [SpeciesQuery](network/src/main/kotlin/dev/pokeatlas/network/SpeciesQuery.kt) · [OkHttpSpeciesApi](network/src/main/kotlin/dev/pokeatlas/network/OkHttpSpeciesApi.kt) |
| `sdui` | 定义 JSON 布局协议，校验版本、组件和动作，为无效配置提供默认布局。 | [LayoutCatalog](sdui/src/main/kotlin/dev/pokeatlas/sdui/LayoutCatalog.kt) · [layout.json](sdui/src/main/resources/atlas/layout.json) |

[`tools`](tools) 是独立的开发工具目录，包含 ADB 调试脚本和示例模板。开发时可以用它切换布局，自动化测试也会读取这份模板。

**为什么把仓库接口和实现分开？** `domain` 声明 `SpeciesRepository`，`data` 提供具体实现，`app` 将实现注入搜索用例。这样，`feature` 可以独立于网络协议处理搜索和翻页。[ViewModel 测试](feature/src/test/kotlin/dev/pokeatlas/feature/AtlasViewModelTest.kt) 也可以用测试仓库模拟延迟响应、分页失败和请求取消，无需连接 PokéAPI。

## AI 治理与架构规范

项目把 MVVM 和 UDF 的约束写进 [AGENTS.md](AGENTS.md)，让 AI 编程助手在不同任务中遵循同一套规则，也让代码评审者能判断业务决策是否放在了正确的层。

以搜索重试为例。用户搜索 `char` 遇到网络错误，随后在输入框里键入 `pika`，但还没有提交。此时点击“重试”，**应重新请求 `char`，同时保留输入框里的 `pika`**。如果 AI 让按钮直接读取输入框并调用仓库，就会搜错关键词。

- **实现约束**　Compose 只派发 `AtlasAction.Retry`。由 `AtlasViewModel` 决定重试的关键词和分页偏移量，并统一更新 `AtlasState`。`AtlasPageMapper` 根据状态和已校验的模板生成页面，不执行 I/O。
- **评审与验证**　评审时检查 UI 是否重复保存业务状态或直接访问数据层。用 [AtlasViewModelTest](feature/src/test/kotlin/dev/pokeatlas/feature/AtlasViewModelTest.kt) 验证状态变化，用 [AtlasPageMapperTest](feature/src/test/kotlin/dev/pokeatlas/feature/AtlasPageMapperTest.kt) 验证页面展示逻辑。运行 `./gradlew verifyDemo` 检查单元测试、Lint 和构建结果。测试未覆盖的架构决策仍由评审者判断。

## SDUI — 服务端驱动 UI 协议层

### 为什么在这个项目中引入 SDUI

我过往经历中处理过与 PokéAPI 类似的 GraphQL 数据结构。这里的[一次查询](network/src/main/kotlin/dev/pokeatlas/network/SpeciesQuery.kt)就能拿到物种、颜色、各个形态及其特性。这些数据的层级与页面组件自然对应，每个物种生成一张结果卡片，每个形态对应卡片中可点击的一行，选中形态的特性则组成详情页的列表。

对于当前的搜索页和详情页，直接用 Compose 编排已经足够。我引入轻量级 SDUI（Server-Driven UI），主要是想展示**如何让服务端配置页面，同时复用客户端已有的组件和交互逻辑**。数据与组件的对应关系确定后，服务端就可以通过配置选择组件、调整顺序，并为点击事件指定客户端支持的动作。

当前实现中，**PokéAPI 的 GraphQL 接口提供业务数据，布局由本地 JSON 模板描述**。调试版可以用另一份 JSON 模拟服务端下发配置。项目尚未接入远程布局服务，首次欢迎页仍由本地 Compose 直接渲染。

### 灰度发布与功能回滚

SDUI 可以把部分交互调整与 APK 发版分开。以点击推荐词 `char` 为例，客户端已经支持直接搜索（`SEARCH`）和仅填入搜索框（`PREFILL`）两种行为。接入远程配置服务后，就可以用同一个 APK 验证新交互。

- **灰度发布**　先让 5% 的用户体验“填入后再确认”，其余用户仍然点击即搜索。对比两组用户点击推荐词后看到搜索结果的比例，再决定是否扩大范围。即使新交互有问题，影响也仅限于灰度组。
- **功能回滚**　如果新交互让更多用户中途放弃，服务端可以把推荐词动作恢复为 `SEARCH`。客户端下次加载配置后就会恢复原有行为，无需等待应用商店审核和用户升级。

这种回滚只覆盖模板能控制的功能，原生代码缺陷仍需通过客户端更新修复。本项目用本地模板[演示切换和恢复](#用同一个-apk-验证布局和交互)，线上分组和指标监测需要另外接入。

### 从布局协议到 Compose 组件

[内置模板](sdui/src/main/resources/atlas/layout.json) 通过 `pageId` 标识页面，`header` 描述固定头部，`modules` 描述可滚动内容。数组顺序决定对应区域的组件顺序。下面是搜索页的推荐词配置。

```json
{
  "id": "suggestions",
  "type": "SUGGESTIONS",
  "action": "SEARCH",
  "examples": ["pika", "char", "eevee"]
}
```

1. **`sdui` 解析协议**　`LayoutCatalog` 校验模板版本、组件标识和动作，只接受客户端支持的类型与动作。
2. **`feature` 绑定数据**　`AtlasPageMapper` 在搜索状态为 `Idle` 时生成推荐词组件。它把 `SEARCH` 绑定到 `AtlasAction.Example`，把 `PREFILL` 绑定到 `AtlasAction.Edit`。
3. **`ui` 渲染组件**　[DynamicPageRenderer](ui/src/main/kotlin/dev/pokeatlas/ui/DynamicPageRenderer.kt) 按顺序遍历组件，[ComponentRegistry](ui/src/main/kotlin/dev/pokeatlas/ui/ComponentRegistry.kt) 找到对应的 Compose 实现。用户点击后，事件仍然通过 `dispatch` 交给 ViewModel，沿用同一条单向数据流。

客户端会跳过未知组件。缺少必需组件时，只有受影响的页面回退到内置布局。整份文档损坏或根版本不受支持时，应用使用完整的内置模板。新增原生组件需要在客户端实现并注册。

### 用同一个 APK 验证布局和交互

| 观察项 | [内置模板](sdui/src/main/resources/atlas/layout.json) | [演示模板](tools/layouts/demo.json) |
| --- | --- | --- |
| 搜索首页 | 插画在前，推荐词在下方 | 增加提示，推荐词移到插画上方 |
| 点击 `char` | `SEARCH` 直接发起搜索 | `PREFILL` 只填入搜索框，等待用户提交 |
| 详情页 | 先展示宝可梦信息，再展示特性 | 先展示特性，再展示宝可梦信息 |

安装 Debug APK 并连接已授权 ADB 的设备后，在项目根目录运行 `./tools/layout.sh demo` 切换到演示模板。观察上述变化后，运行 `./tools/layout.sh reset` 恢复内置模板。[脚本](tools/layout.sh)会重启应用并清空当前搜索，无需重新编译。正式版只使用内置模板。
