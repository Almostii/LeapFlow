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
