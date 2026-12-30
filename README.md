# Poké Atlas

English · [简体中文](READM_CN.md)

Poké Atlas is an Android field guide built with Kotlin and Jetpack Compose. Search for part of a Pokémon species name, browse the results one page at a time, and select a form to see its abilities.

## Quick start

Open the `PokemonSearch` directory in Android Studio. Use JDK 17 and Android SDK 36, then run the `app` configuration on a device or emulator running Android 8.0 (API 26) or later. The first build needs an internet connection to download dependencies. Searches use the public PokéAPI.

To run the app from the command line, connect a device with ADB access and run these commands from the project root.

```sh
./gradlew :app:installDebug
adb shell am start -n dev.pokeatlas/.MainActivity
```

On first launch, the welcome screen opens the search page automatically. Try searching for `char`, select `charmander` to view its abilities, then go back to the results.

- `./gradlew verifyDemo` runs the unit tests and Android Lint, then builds the debug APK and its test APK.
- `./gradlew :app:connectedDebugAndroidTest` runs the UI tests on a connected device or emulator.

## Architecture

**Model–View–ViewModel (MVVM)** defines who owns each responsibility. **Unidirectional data flow (UDF)** defines how the parts communicate. Compose sends user actions to the ViewModel, which updates the state that drives the UI.

- **View** renders Compose components, reports user actions, and manages local UI state such as input focus and scroll position.
- **ViewModel** handles searches, pagination, retries, and navigation. It tracks the query, results, and selected Pokémon form.
- **Model** defines the business data and search rules. The repository checks the cache, calls the API, and converts responses into domain objects.

### How a search works

When a user types `char` and taps **Search**, a cache miss takes the following path. The same ViewModel handles the action and publishes the resulting state.

```text
           user actions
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
            Business data
               │
               ▼
           ViewModel
               │
            UI State
               ▼
         UI / Compose
```

1. The search field sends `AtlasAction.Edit` as the user types and `AtlasAction.Submit` on submission. [AtlasViewModel](feature/src/main/kotlin/dev/pokeatlas/feature/AtlasViewModel.kt) sets the search status to `Loading` and calls `SearchSpecies`.
2. `SearchSpecies` trims and lowercases the query, then requests a page from `SpeciesRepository`. If the page is missing from the cache, the repository uses the OkHttp client to run a GraphQL query and maps the response to a `SpeciesPage`.
3. The ViewModel stores the result in `AtlasState`. [AtlasPageMapper](feature/src/main/kotlin/dev/pokeatlas/feature/AtlasPageMapper.kt) combines that state with the layout template to create a `PageModel`. Compose collects `StateFlow<PageModel>` and displays results, an empty state, or an error.

**Clearing the search** follows the same flow. Tapping the clear button or deleting the last character sends an `Edit` action. The ViewModel cancels any pending request and returns to `Idle`. The mapper restores the illustration and suggestions, and Compose scrolls to the top without another network request.

## Modules

[settings.gradle.kts](settings.gradle.kts) defines seven Gradle modules. Each module can be tested independently of the layers above it.

| Module | Responsibility | Key files |
| --- | --- | --- |
| `app` | Handles startup and the first-launch welcome screen, wires dependencies, and collects page state with the Android lifecycle. | [AtlasApplication](app/src/main/kotlin/dev/pokeatlas/AtlasApplication.kt) · [MainActivity](app/src/main/kotlin/dev/pokeatlas/MainActivity.kt) |
| `ui` | Renders the search field, suggestions, species cards, and detail view in Compose. Sends user actions to the ViewModel. | [AtlasApp](ui/src/main/kotlin/dev/pokeatlas/ui/AtlasApp.kt) · [ComponentRegistry](ui/src/main/kotlin/dev/pokeatlas/ui/ComponentRegistry.kt) |
| `feature` | Defines actions and state, coordinates searches and navigation, and binds data to layout templates. | [AtlasContract](feature/src/main/kotlin/dev/pokeatlas/feature/AtlasContract.kt) · [AtlasViewModel](feature/src/main/kotlin/dev/pokeatlas/feature/AtlasViewModel.kt) |
| `domain` | Defines species, forms, pages, and the repository interface. Normalizes search input and validates pagination parameters. | [Species](domain/src/main/kotlin/dev/pokeatlas/domain/Species.kt) · [SearchSpecies](domain/src/main/kotlin/dev/pokeatlas/domain/SearchSpecies.kt) |
| `data` | Implements the repository, caches pages in memory, maps API data, detects additional pages, and classifies errors. | [DefaultSpeciesRepository](data/src/main/kotlin/dev/pokeatlas/data/DefaultSpeciesRepository.kt) · [PageCache](data/src/main/kotlin/dev/pokeatlas/data/PageCache.kt) |
| `network` | Sends GraphQL queries with bound variables, parses responses, handles protocol errors, and cancels OkHttp calls when their coroutines are cancelled. | [SpeciesQuery](network/src/main/kotlin/dev/pokeatlas/network/SpeciesQuery.kt) · [OkHttpSpeciesApi](network/src/main/kotlin/dev/pokeatlas/network/OkHttpSpeciesApi.kt) |
| `sdui` | Validates JSON layout versions, components, and actions. Provides fallback layouts for invalid configurations. | [LayoutCatalog](sdui/src/main/kotlin/dev/pokeatlas/sdui/LayoutCatalog.kt) · [layout.json](sdui/src/main/resources/atlas/layout.json) |

The [tools](tools) directory contains an ADB script and a demo template. The UI tests use the same template to check layout and interaction changes.

**Why separate the repository interface from its implementation?** The `domain` module declares `SpeciesRepository`, `data` implements it, and `app` injects the implementation into the search use case. This keeps network details out of `feature`. The [ViewModel tests](feature/src/test/kotlin/dev/pokeatlas/feature/AtlasViewModelTest.kt) can simulate slow responses, pagination failures, and cancellation without contacting PokéAPI.

## AI governance for code changes

[AGENTS.md](AGENTS.md) gives AI coding assistants a shared set of MVVM and UDF rules. It also gives reviewers a concrete way to check whether a change keeps business decisions in the right layer.

Consider a user who searches for `char`, encounters a network error, then types `pika` without submitting it. **Retry should repeat the failed `char` request and leave `pika` in the field.** A retry button that reads the current input and calls the repository directly would run the wrong search.

- **Implementation.** Compose dispatches `AtlasAction.Retry`. Only `AtlasViewModel` updates `AtlasState` and decides which query and page offset to retry. `AtlasPageMapper` derives the page from state and the validated template without performing I/O.
- **Review and verification.** Check the diff for duplicate state or data access in the UI. Cover state transitions in [AtlasViewModelTest](feature/src/test/kotlin/dev/pokeatlas/feature/AtlasViewModelTest.kt) and rendering decisions in [AtlasPageMapperTest](feature/src/test/kotlin/dev/pokeatlas/feature/AtlasPageMapperTest.kt). Run `./gradlew verifyDemo` to check tests, lint, and the build. Reviewers still need to assess architectural decisions that tests cannot verify.

## Server-driven UI (SDUI)

### Why use SDUI here?

I’ve worked with nested GraphQL responses similar to those from PokéAPI. Here, a [single query](network/src/main/kotlin/dev/pokeatlas/network/SpeciesQuery.kt) returns species, colors, forms, and abilities. That hierarchy maps naturally to the UI. Each species becomes a card, each form becomes a selectable row, and the selected form's abilities appear on the detail page.

The two screens are simple enough to arrange directly in Compose. I added a small SDUI layer to show how a server can select and reorder existing components and assign supported actions to them through configuration.

**PokéAPI supplies the data. Local JSON templates define the layout.** A debug build can load a second template to simulate a server update. The project has no remote layout service. Compose renders the first-launch welcome screen directly.

### Gradual rollouts and feature rollback

The app already supports two ways to handle a tap on `char`. It can search immediately (`SEARCH`) or fill in the search field and wait for confirmation (`PREFILL`). With a remote configuration service, a team could change this behavior without releasing a new APK.

- **Gradual rollout.** Give 5% of users the confirmation step while the remaining users keep instant search. Compare the share of users in each group who see results after tapping a suggestion. This limits the impact of a poor experience while the team decides whether to expand the rollout.
- **Feature rollback.** If more users abandon the search, restore `SEARCH` in the configuration. The previous behavior returns when clients next load the configuration, without waiting for store review or an app update.

Only behavior controlled by the template can be rolled back this way. Fixing a bug in native code still requires an app update. The [local demo](#try-both-layouts-with-one-apk) shows how to switch and restore templates. A production rollout would also need user grouping and monitoring.

### From JSON to Compose

In the [bundled template](sdui/src/main/resources/atlas/layout.json), `pageId` identifies a page, `header` defines its fixed area, and `modules` defines its scrollable content. Array order determines the order of components in each area. The search page defines its suggestions like this.

```json
{
  "id": "suggestions",
  "type": "SUGGESTIONS",
  "action": "SEARCH",
  "examples": ["pika", "char", "eevee"]
}
```

1. **Parse.** In `sdui`, `LayoutCatalog` checks the template version, component IDs, and actions. It accepts only supported component types and actions.
2. **Bind.** In `feature`, `AtlasPageMapper` creates the suggestions component when the search status is `Idle`. It maps `SEARCH` to `AtlasAction.Example` and `PREFILL` to `AtlasAction.Edit`.
3. **Render.** In `ui`, [DynamicPageRenderer](ui/src/main/kotlin/dev/pokeatlas/ui/DynamicPageRenderer.kt) walks the header and the scrollable content in order. [ComponentRegistry](ui/src/main/kotlin/dev/pokeatlas/ui/ComponentRegistry.kt) selects the Compose renderer for each component. Taps go through `dispatch` to the ViewModel.

The client skips unknown components. If a required component is missing, only the affected page falls back to its bundled layout. If the document is malformed or its root version is unsupported, the client uses the entire bundled template. New native components require a client implementation and registration.

### Try both layouts with one APK

| What to check | [Bundled template](sdui/src/main/resources/atlas/layout.json) | [Demo template](tools/layouts/demo.json) |
| --- | --- | --- |
| Search page | Illustration above the suggestions | A hint and suggestions above the illustration |
| Tap `char` | `SEARCH` starts a search immediately | `PREFILL` fills the field and waits for submission |
| Detail page | Pokémon information first, then abilities | Abilities first, then Pokémon information |

With the debug APK installed and the device connected over ADB, run `./tools/layout.sh demo` from the project root. Check the changes above, then run `./tools/layout.sh reset` to restore the bundled template. The [script](tools/layout.sh) restarts the app and clears the current search. Both layouts use the same APK. Release builds always use the bundled template.
