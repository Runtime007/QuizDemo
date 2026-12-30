# Poké Atlas · MVVM and unidirectional data flow

Follow MVVM and unidirectional data flow (UDF) for every feature change in this project. Send actions up and render state down.

```text
Compose → AtlasAction → AtlasViewModel.dispatch
AtlasViewModel → AtlasState → AtlasPageMapper → PageModel → Compose
```

## Keep ownership clear

- **View (`ui`)** — Render `PageModel` and send user actions through `ActionDispatcher`. Keep focus, scrolling, and other transient presentation state local. Never call a repository or start a search from a composable.
- **ViewModel (`feature`)** — Make `AtlasViewModel` the sole writer of `AtlasState`. Keep mutable flows private and expose read-only `StateFlow` values. Handle actions, launch use cases in `viewModelScope`, and prevent cancelled requests from overwriting newer state.
- **Model (`domain`, `data`, `network`)** — Keep use cases and repository interfaces in `domain`, caching and repository implementations in `data`, and GraphQL transport and decoding in `network`.
- **Page mapping** — Validate templates in `sdui`. Keep `AtlasPageMapper` pure. Derive the page from state and the validated layout without performing I/O or storing a second copy of screen state.
- **App wiring (`app`)** — Assemble dependencies here. Collect `page` with `collectAsStateWithLifecycle()` and pass the page and dispatcher to Compose.

## Check behavior through the same flow

For example, `AtlasAction.Retry` must retry the failed query and offset even if the user has since edited the input. Keep that decision in the ViewModel. Cover changed transitions in `AtlasViewModelTest` and changed rendering decisions in `AtlasPageMapperTest`.
