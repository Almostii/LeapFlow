# Third-Party Open-Source Notices

LeapFlow (GPL-3.0) incorporates design patterns and adapted Kotlin implementations from the following open-source projects, in full compliance with their respective licenses:

1. **Key Mapper (`keymapperorg/KeyMapper`)**
   - License: GNU General Public License v3.0 (GPL-3.0)
   - Repository: https://github.com/keymapperorg/KeyMapper
   - Reused / adapted components:
     - `ACTION_CREATE_SHORTCUT` official app shortcut discovery and Android 14+ BAL-safe `PendingIntent` launching (`AndroidAppShortcutAdapter.kt`)
     - Media playback transport key dispatching (`AndroidMediaAdapter.kt`)
     - System display auto-brightness and rotation control helpers (`AndroidDisplayAdapter.kt`)

2. **HTTP Shortcuts (`Waboodoo/HTTP-Shortcuts`)**
   - License: MIT License
   - Repository: https://github.com/Waboodoo/HTTP-Shortcuts
   - Reused / adapted components:
     - Suspending runtime interactive dialog handle architecture (`DialogHandle.kt` / `ExecuteDialogHandler.kt`) for in-workflow text input (`PromptInput`) and option menu selection (`ChooseOption`)

3. **Shortcuts (`AVMLOVER/Shortcuts`)**
   - License: GNU General Public License v3.0 (GPL-3.0)
   - Repository: https://github.com/AVMLOVER/Shortcuts
   - Reused / adapted components:
     - Bounded `BigDecimal` recursive-descent mathematical expression evaluator (`LocalMathEvaluator.kt`, adapted from `core/Calculator.kt`)
     - Pure-local text/encoding/hashing transform operations and local persistent key-value storage pattern

4. **vFlow (`ChaoMixian/vFlow`)**
   - License: GNU General Public License v2.0 or later (GPL-2.0-or-later, compatible with GPL-3.0)
   - Repository: https://github.com/ChaoMixian/vFlow
   - Reused / adapted components:
     - Paired flat-block control-flow navigation (`If / Else / EndIf`, `Repeat / EndRepeat`) and type-flexible condition evaluation (`LocalLogicEngine.kt`, adapted from `BlockNavigator.kt` and `ConditionEvaluator.kt`)
     - Pure-local system share, sub-workflow invocation, and local device metric patterns

5. **AIKey Plus (`jumaoli/aikey-plus-lsp`)**
   - License: MIT License
   - Repository: https://github.com/jumaoli/aikey-plus-lsp
   - Reused / adapted components:
     - Curated Xiaomi HyperOS 4 verified domestic app deep-link parameters (`AppDeepScanner.kt`)
