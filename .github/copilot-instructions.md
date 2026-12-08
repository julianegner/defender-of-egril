# GitHub Copilot Instructions for Defender of Egril

## Project Overview

Defender of Egril is a turn-based tower defense game built with Kotlin Multiplatform and Compose Multiplatform, supporting JVM/Desktop, Android, and iOS platforms.

## Project Architecture

### Module Structure

- `composeApp/src/commonMain/`: Platform-independent code (game logic, models, UI)
  - `kotlin/com/defenderofegril/`
    - `model/`: Domain models (Position, Attacker, Defender, Level, GameState, HexUtils, Trap, MineAction)
    - `game/`: Game engine and systems (GameEngine, CombatSystem, PathfindingSystem, EnemyMovementSystem, EnemyAbilitySystem, TowerManager, MineOperations, LevelData)
    - `ui/`: UI components
      - `gameplay/`: Gameplay screen components (GameMap, GameGridDerivedState, GridCellContent, GridCellAnimations, GameControls, GameHeader, GameLegend, DefenderButtons, DefenderInfo, ActionButtons, GameDialogs)
      - `editor/`: Level editor components (MapEditor, LevelEditor, LevelSequence, EditorDialogs, TileUtils)
      - `icon/`: Icon components (defender/, enemy/, IconUtils)
      - `loadgame/`: Save/load UI components
      - `worldmap/`: World map screen components
      - `settings/`: Settings UI components (SettingsDialog, LanguageChooser, SettingsButton)
    - `editor/`: Level editor logic (EditorModels, EditorJsonSerializer, EditorStorage, FileStorage)
    - `save/`: Save/load system (SaveModels, SaveJsonSerializer, SaveFileStorage)
    - `utils/`: Utilities (CheatCodeHandler, TimeUtils)
  - `composeResources/`: Multiplatform resources
    - `drawable/`: Image assets (icons, sprites)
      - Emoji icons: Files with `emoji_*.png` prefix for UI icons
      - Dig outcome icons: Simple versions `dig_outcome_*.png` and enhanced versions `dig_outcome_*_enhanced.png`
    - `files/tiles/`: Tile background images (organized by TileType: PATH, BUILD_AREA, ISLAND, NO_PLAY, SPAWN_POINT, TARGET)
    - `values/strings.xml`: Default English string resources (~326 strings)
    - `values-de/strings.xml`: German translations
    - `values-es/strings.xml`: Spanish translations
    - `values-fr/strings.xml`: French translations
    - `values-it/strings.xml`: Italian translations
- `composeApp/src/desktopMain/`: Desktop-specific code
- `composeApp/src/androidMain/`: Android-specific code
- `composeApp/src/iosMain/`: iOS-specific code
- `composeApp/src/wasmJsMain/`: Web/WASM-specific code
- `composeApp/src/commonTest/`: Platform-independent tests

### Core Components

- **Model Layer** (`model/`): Domain entities with hexagonal grid support
  - `Position`: Hexagonal grid coordinates with offset coordinate system
  - `Attacker`: Enemy units with abilities (summoning, healing, tower disabling)
  - `Defender`: Tower entities with mines, traps, and special abilities
  - `Level`: Map-based level configuration with tile system
  - `GameState`: Complete game state including field effects and traps
  - `HexUtils`: Hexagonal grid calculations and neighbor detection
  - `Trap`: Dwarven mine traps
  - `MineAction`: Mining action outcomes
  
- **Game Engine** (`game/`): Modular game systems
  - `GameEngine`: Main game orchestrator
  - `CombatSystem`: Attack resolution and damage calculation
  - `PathfindingSystem`: Hexagonal pathfinding with blocked tile detection
  - `EnemyMovementSystem`: Enemy movement and turn execution
  - `EnemyAbilitySystem`: Special enemy abilities (summoning, healing, disabling)
  - `TowerManager`: Tower placement, upgrade, and action management
  - `MineOperations`: Dwarven mine digging and coin generation
  - `LevelData`: Bridge between hardcoded levels and editor levels
  
- **UI Layer** (`ui/`): Modular Compose Multiplatform screens
  - `GameViewModel`: Central state management with save/load integration
  - `GamePlayScreen`: Main gameplay orchestrator (428 lines, refactored from 2,835 lines)
  - `gameplay/`: 8 component files for gameplay UI
  - `editor/`: 8 component files for level editor (desktop and web/wasm only)
  - `icon/`: Organized icon components (defenders, enemies, utilities)
  - `loadgame/`: Save game management UI
  - `worldmap/`: Level selection and world map UI
  - `settings/`: Settings dialog, language chooser, and settings button components
  - `LocalizationUtils.kt`: Extension functions for localizing game types (DefenderType, AttackerType, AttackType)
  
- **Editor System** (`editor/`): Level creation and editing (desktop and web/wasm only)
  - `EditorModels`: Map and level data structures
  - `EditorJsonSerializer`: Manual JSON serialization for editor data
  - `EditorStorage`: Persistent storage for maps, levels, and sequences
  - `FileStorage`: Platform-specific file I/O
  
- **Save/Load System** (`save/`): Game progress persistence
  - `SaveModels`: SavedGame and WorldMapSave data structures
  - `SaveJsonSerializer`: Manual JSON serialization for saves
  - `SaveFileStorage`: Save file management and state conversion

## Development Guidelines

### Code Organization

- Keep domain logic platform-independent in `commonMain`
- Use Kotlin coding conventions
- Maintain immutability where possible for state management
- Use Jetpack Compose/Compose Multiplatform for all UI
- Modular UI structure: Extract large screens into focused component files (see `ui/gameplay/` and `ui/editor/`)
- Manual JSON serialization for cross-platform compatibility (see `EditorJsonSerializer`, `SaveJsonSerializer`)

### Tile Icon Sizes

- **All tile-based icon sizes** must be defined in `GamePlayConstants.TileIconSizes` object
- This includes icons for traps, barricades, and any other elements displayed on map tiles
- Use these constants consistently across all tile rendering code (e.g., in `GameMap.kt`)
- **When adding new tile-based elements**: Add the icon size constant to `GamePlayConstants.TileIconSizes` first, then reference it in rendering code
- **Convention**: Trap and barricade icons on tiles should be the same size (48.dp) for visual consistency
- **Examples**:
  - `GamePlayConstants.TileIconSizes.Trap` - Used for dwarven and magical trap icons on tiles
  - `GamePlayConstants.TileIconSizes.Barricade` - Used for barricade/wood icons on tiles
  - `GamePlayConstants.TileIconSizes.TrapPreview` - Used for trap preview during placement mode

### JSON Formatting for Level Files

- **Enemy Spawns**: Always write enemy spawn objects on a single line for compactness and readability

  ```json
  "enemySpawns": [
    {"attackerType": "GOBLIN", "level": 1, "spawnTurn": 1, "spawnPoint": {"x": 0, "y": 1}},
    {"attackerType": "ORK", "level": 2, "spawnTurn": 5, "spawnPoint": {"x": 0, "y": 4}}
  ]
  ```

- **Waypoints**: Write each waypoint object on its own line (not all on one line, not fully expanded). **Always add one space after commas** within objects.

  ```json
  "waypoints": [
    {"position": {"x": 20, "y": 0}, "nextTargetPosition": {"x": 20, "y": 36}},
    {"position": {"x": 39, "y": 39}, "nextTargetPosition": {"x": 21, "y": 39}},
    {"position": {"x": 0, "y": 39}, "nextTargetPosition": {"x": 18, "y": 39}}
  ]
  ```

  Note: Use `{"x": 20, "y": 0}` (with spaces) NOT `{"x":20,"y":0}` (without spaces)
- **Rationale**: Enemy spawn format saves hundreds of lines per level file while maintaining readability. Waypoints use one-per-line for better readability when editing pathfinding.
- **When Creating/Editing Levels**: Always use compact single-line format for enemy spawns, and one-per-line format for waypoints
- **Other Fields**: Keep other JSON fields (id, title, startCoins, etc.) on separate lines with normal formatting

### JSON Formatting for Map Files

- **River Tiles**: Always write river tile objects on a single line for compactness and readability

  ```json
  "riverTiles": {
    "36,22": {"flowDirection": "WEST", "flowSpeed": 1},
    "35,22": {"flowDirection": "NORTH_WEST", "flowSpeed": 1},
    "34,21": {"flowDirection": "NORTH_WEST", "flowSpeed": 1}
  }
  ```

- **Rationale**: This format saves hundreds of lines per map file while maintaining readability
- **When Creating/Editing Maps**: Always use this compact single-line format for river tile entries
- **Other Fields**: Keep other JSON fields (id, name, width, height, tiles, etc.) on separate lines with normal formatting

### JSON Formatting for Worldmap Files

- **Position Objects**: Always write position objects on a single line for compactness and readability

  ```json
  "position": {"x": 82, "y": 873}
  ```

- **Level ID Arrays**: Always write levelIds arrays on a single line for compactness and readability

  ```json
  "levelIds": ["welcome_to_defender_of_egril"]
  ```

  or with multiple entries:

  ```json
  "levelIds": ["the_first_wave", "mixed_forces", "the_ork_invasion", "dark_magic_rises"]
  ```

- **Control Points**: Always write controlPoints arrays on a single line with compact position objects

  ```json
  "controlPoints": [{"x": 668, "y": 488}, {"x": 629, "y": 406}]
  ```

- **Segment Types**: Always write segmentTypes arrays on a single line

  ```json
  "segmentTypes": ["SEA_ROUTE", "SEA_ROUTE", "SEA_ROUTE", "ROAD", "ROAD"]
  ```

- **Rationale**: This format saves hundreds of lines in worldmap files while maintaining readability
- **When Creating/Editing Worldmap**: Always use this compact single-line format for position, levelIds, controlPoints, and segmentTypes
- **Other Fields**: Keep other JSON fields (id, name, fromLocationId, etc.) on separate lines with normal formatting

### Localization System

- **Plugin**: Uses `compose-multiplatform-localize` plugin (version 2.0.1) for string resource management
- **String Resources**: Located in `composeApp/src/commonMain/composeResources/`
  - `values/strings.xml`: Default English strings
  - `values-de/strings.xml`: German translations
  - `values-es/strings.xml`: Spanish translations
  - `values-fr/strings.xml`: French translations
  - `values-it/strings.xml`: Italian translations
- **Generated Code**: Plugin generates `AppLocale` enum, `LocalizedStrings` object, and `currentLanguage` state
- **Usage in Composables**: Use `stringResource(Res.string.key_name)` for UI strings
- **Dynamic Localization**: For runtime string access, use `LocalizedStrings.get("key_name", locale)`
- **Language Switching**: Change `currentLanguage.value` to switch languages (triggers recomposition)
- **Settings UI**: All screens have a settings button that opens `SettingsDialog` with:
  - Language selection
  - Dark mode toggle
  - Enhanced dig outcome images toggle (default: ON) - switches between `dig_outcome_*.png` and `dig_outcome_*_enhanced.png`
  - Tile background images toggle (default: ON) - enables loading random tile images from `files/tiles/{TileType}/`
  - Sound settings, difficulty, and other preferences
- **Type Localization**: `LocalizationUtils.kt` provides extension functions for:
  - `DefenderType.getLocalizedName()` - Tower names
  - `DefenderType.getLocalizedShortName()` - Compact tower names
  - `AttackerType.getLocalizedName()` - Enemy names
  - `AttackType.getLocalizedName()` - Attack type names
- **Translation Requirements**:
  - ALL user-facing strings MUST use `stringResource(Res.string.key_name)` - no hardcoded strings
  - Exceptions: Cheat codes (not translated), single-character symbols (•, ✓, etc.), variable interpolations
  - New strings MUST be added to ALL language files (values/, values-de/, values-es/, values-fr/, values-it/)
  - **IMPORTANT**: Check for duplicate string keys before adding new strings - each `name` attribute must be unique within a file
  - Use this command to check for duplicates: `grep 'string name=' file.xml | sed 's/.*name="\([^"]*\)".*/\1/' | sort | uniq -d`
  - If a string already exists in the codebase, reuse it instead of creating a duplicate
  - Run `TranslationCoverageTest` to verify complete translation coverage

### Icons and Emojis

- **DO NOT use Unicode emojis/icons in Kotlin code** - They don't display correctly on WASM
- **DO NOT include Unicode emojis/icons in string resources** - Use icon components instead
- **Use Icon Components**: All icons are in `ui/icon/IconUtils.kt` (e.g., `WarningIcon`, `InfoIcon`, `LightningIcon`, `HeartIcon`, `LockIcon`)
- **Display Icons**: Use composable icon functions with `Row` and proper spacing
- **Validation**: Run `UnicodeEmojiValidationTest` to ensure no Unicode emojis exist in code or language files
- **Example**: Instead of `"⚠️ Warning text"`, use:

  ```kotlin
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      WarningIcon(size = 14.dp)
      Text("Warning text")
  }
  ```

- **Adding New Emojis**: If a new emoji is needed:
  1. Look it up at <https://api.github.com/repos/googlefonts/noto-emoji>
  2. Download the PNG version
  3. Add it as `emoji_*.png` in `composeResources/drawable/`
  4. Create an Icon component in `ui/icon/IconUtils.kt`

### Tooltips

- **Position above the mouse pointer**: Hover tooltips are positioned relative to the pointer (`TooltipWrapper` in `ui/Tooltip.kt`), centered above the cursor
- **Never hidden under the pointer**: A tooltip must never cover the pointer or be hidden under it; flip below the pointer only when there is no room above
- **Custom tooltips**: Any custom pointer-based tooltip (e.g. `Popup` with pointer position) must follow the same rule

### Scrollbars

- **Desktop and desktop browser**: Every scrollable container (`verticalScroll`, `horizontalScroll`, `LazyColumn`, `LazyRow`, lazy grids) in editor and game screens must show a visible scrollbar on desktop and desktop browser, so the user can scroll without a mouse wheel
- **Reuse the scrollbar helpers**: Use the existing expect/actual scrollbar helpers in `ui/` (e.g. `EditorListScrollbar`, `EditorHorizontalScrollbar`) for new containers

### Text Selection

- **Info pages and full content screens**: Wrap the top-level content `Column` in `SelectionContainer { }` so the user can select and copy large spans of text. Use plain `Text()` inside. Import: `import androidx.compose.foundation.text.selection.SelectionContainer`
- **Message dialogs and info dialogs**: Wrap the `text = { ... }` slot content in `SelectionContainer { }`. Use plain `Text()` inside. Dialog titles should also use plain `Text()`.
- **Gameplay/settings/editor panels** with a mix of interactive controls and descriptive text: Use `SelectableText()` from `de.egril.defender.ui.common.SelectableText` for individual descriptive text elements.
- **Buttons, menus, tabs, navigation labels, TextField placeholders/labels**: Always use plain `Text()`. Never use `SelectableText` or `SelectionContainer` here.
- **STRICT RULE — SelectableText must NEVER be used inside Button composables** (including `Button`, `TextButton`, `OutlinedButton`, `ElevatedButton`, `FilledTonalButton`, `IconButton`). `SelectableText` wraps content in a `SelectionContainer` which conflicts with button click handling. Always use plain `Text()` inside any button composable. This rule is enforced by `SelectableTextInButtonValidationTest`.

### Tower Info Messages

- **Display Pattern**: Tower info messages are NEVER shown automatically during gameplay
- **Info Icon**: Each tower has a clickable info icon in DefenderInfo.kt (same position for all towers)
- **Combined Dialog**: Clicking the icon opens a single dialog showing ALL relevant info messages for that tower:
  - First-use info message (e.g., WIZARD_FIRST_USE, ALCHEMY_FIRST_USE, BALLISTA_FIRST_USE, MINE_FIRST_USE)
  - Ability unlock info messages based on tower level (e.g., MAGICAL_TRAP_INFO, EXTENDED_AREA_INFO, BARRICADE_INFO, SPIKE_BARBS_INFO)
- **Message Format**: Messages use existing text elements with message titles as subtitles in the dialog
- **Tracking Flags**: Tutorial tracking flags (hasShownMagicalTrapTutorial, etc.) are still set when abilities unlock, but info is not shown automatically
- **Implementation**: See `getTowerInfoMessages()` and `TowerInfoButtonArea()` in DefenderInfo.kt

### Villain Story Messages

- **Vague Wording**: Villain story message texts (`villain_*_title`, `villain_*_backstory`, `villain_*_description`) must stay vague and NEVER state exact numbers (no percentages, durations, tile ranges, armor values, HP, or turn/round counts)
- **Describe Effects Qualitatively**: Use phrases like "takes less damage", "silences nearby towers for a while", "empowers nearby allies" instead of "50% less damage", "2 towers for 1 turn", "+2 armor"
- **Exact Numbers Belong Elsewhere**: Precise values belong in the `*_short` ability lines or the game's mechanics docs, not in the story messages
- **Apply to All Languages**: Keep the same vague wording in every `values-*/strings.xml` file

### Grid System

- **Hexagonal Grid**: Uses offset coordinate system (even-q vertical layout)
- **HexUtils**: Provides neighbor detection, distance calculation, and line-of-sight
- **Tile Types**: PATH, BUILD_AREA, ISLAND (2x2), NO_PLAY, SPAWN_POINT, TARGET, WAYPOINT
- **Tile Rendering**:
  - Color-based backgrounds (always available as fallback)
  - Optional image backgrounds: Random images loaded from `files/tiles/{TileType}/` subdirectories
  - `TileImageProvider.kt` handles image loading and caching
  - Settings toggle to switch between images and colors (default: images enabled)
- **Pathfinding**: Custom hexagonal pathfinding with blocked tile detection

### Attack Types

- **MELEE**: Single target, close range
- **RANGED**: Single target, long range
- **AREA** (Fireball): Area of Effect - affects multiple enemies in range
- **LASTING** (Acid): Damage over Time - lower damage but lasts multiple rounds
- **NONE**: Special structures (mines, dragon's lair) with no attack capability

### Current Tower Types

- **Spike Tower** (Pike): Melee defense, 1 range, cheapest tower (10 coins), max range 2 at level 5+
- **Spear Tower**: Medium-range piercing, 2 range (15 coins)
- **Bow Tower**: Long-range archery, 3 range (20 coins)
- **Wizard Tower**: Area-of-effect fireball, 3 range, 2 turn build time (50 coins)
- **Alchemy Tower**: Acid damage-over-time, 2 range (40 coins)
- **Ballista Tower**: Long-range siege, 5 range, minimum range 3, 2 turn build time (60 coins)
- **Dwarven Mine**: Generates coins through mining, 0 damage, special dig action, 3 turn build time (100 coins)
- **Dragon's Lair**: Spawns dragons, cannot be sold or upgraded (0 coins - special placement)

### Current Enemy Types

- **Goblin**: Fast, weak (20 HP, speed 2, 5 coins base reward × level)
- **Ork**: Slow, tough (40 HP, speed 1, 10 coins base reward × level)
- **Ogre**: Very tough (80 HP, speed 1, 20 coins base reward × level)
- **Skeleton**: Fast undead (15 HP, speed 2, 7 coins base reward × level)
- **Evil Wizard**: Magic attacker (30 HP, speed 1, 15 coins base reward × level)
- **Witch**: Dark magic (25 HP, speed 2, 12 coins base reward × level)
- **Blue Demon**: Fast, acid immune (15 HP, speed 3, 10 coins base reward × level)
- **Red Demon**: Tough, fireball immune (60 HP, speed 1, 15 coins base reward × level)
- **Evil Mage**: Can summon minions (40 HP, speed 1, 20 coins base reward × level)
- **Red Witch**: Can disable towers (30 HP, speed 2, 18 coins base reward × level)
- **Green Witch**: Can heal other enemies (25 HP, speed 2, 15 coins base reward × level)
- **Ewhad**: Boss with summoning (200 HP, speed 1, 100 coins base reward × level)
- **Dragon**: Powerful boss, starts slow then flies fast (500 HP, variable speed, 0 coins)

### Adding New Features

#### New Enemy Type

1. Add entry to `AttackerType` enum in `Attacker.kt`
2. Define stats: health, speed, reward, special abilities (immunities, summoning, healing, tower disabling)
3. Add icon in `ui/icon/enemy/` directory (follow existing pattern)
4. Add to level editor enemy spawns or hardcoded levels in `LevelData.kt`
5. If enemy has special abilities, update `EnemyAbilitySystem.kt`

#### New Tower Type

1. Add entry to `DefenderType` enum in `Defender.kt`
2. Define: baseCost, baseDamage, baseRange, attackType, actionsPerTurn, buildTime, minRange (optional)
3. Create icon in `ui/icon/defender/` directory (follow existing pattern)
4. Add icon mapping in `UnitIcons.kt`
5. UI will automatically include it in tower selection
6. If tower has special mechanics (like Dwarven Mine), update `TowerManager.kt` and relevant game systems

#### Level Editor UI Guidelines (LevelInfoTab Layout)

When adding new level-wide toggle options in the Level Editor:

- **Location**: Level Editor → First tab (Level Info)
- **Layout Structure**:
  - Left side: Title and Subtitle input fields in a Column (takes weight(1f))
  - Right side: Level Toggles Container (bordered Column with fixed width)
    - Contains all level-wide boolean settings (Test Level, Allow Auto-Attack, etc.)
    - Uses a bordered container with `MaterialTheme.colorScheme.outline` border
    - Padding of 12.dp inside the container
    - Toggles are arranged vertically with 8.dp spacing
    - Each toggle is a Row with label Text and Switch
- **Adding New Toggles**: Add new toggle Rows to the Level Toggles Container Column
- **Rationale**: This layout groups all level settings together and allows the container to grow vertically as more toggles are added, while keeping input fields cleanly separated on the left

#### New Level (Editor Method - Recommended)

1. Use the in-game Level Editor (desktop and web/wasm only):
   - Create or select a map in Map Editor tab
   - Create level in Level Editor tab
   - Configure enemy spawns, starting resources, and available towers
   - Arrange in Level Sequence tab
2. Files are saved in `~/.defender-of-egril/gamedata/` (Linux/Mac) or `%USERPROFILE%\.defender-of-egril\gamedata\` (Windows)

#### New Level (Code Method - Legacy)

Add to `LevelData.createLevels()` with:

- Unique level ID
- Map reference (from editor or procedurally generated)
- Level name and subtitle
- Enemy spawn configuration (turn-based)
- Initial coins and health points
- Available tower types

#### New Language (Localization)

1. Create directory: `composeApp/src/commonMain/composeResources/values-{lang}/`
   - Use ISO 639-1 language codes (e.g., `de` for German, `es` for Spanish, `fr` for French)
2. Create `strings.xml` with translated strings:

   ```xml
   <?xml version="1.0" encoding="utf-8"?>
   <resources>
       <string name="app_name">Translated App Name</string>
       <string name="start_game">Translated Start Game</string>
       <!-- ... translate all strings from values/strings.xml ... -->
   </resources>
   ```

3. Clean and rebuild: `./gradlew clean build`
4. Plugin automatically generates `AppLocale.{LANG}` enum value
5. Update `LanguageChooser.kt`'s `getCountryCode()` function if language code differs from country code
6. Test language switching via Settings dialog
7. All ~550+ strings must be translated for complete localization
8. Run `TranslationCoverageTest` to verify all keys are present
9. **Add the language to the Keycloak realm**: In `local-keycloak/egril-realm.json`, add the ISO 639-1 code to the `"supportedLocales"` array so the Keycloak login/logout UI is also available in the new language.

#### Adding New UI Strings

1. **Add to English first**: Add new string to `values/strings.xml`
2. **Translate to all languages**: Add identical key to values-de/, values-es/, values-fr/, values-it/
3. **Use in code**: Use `stringResource(Res.string.your_key)` in Composables
4. **Test**: Run `TranslationCoverageTest` to verify all language files are synchronized
5. **Never hardcode**: Do not use hardcoded strings like `Text("Hello")` - always use stringResource
6. **Line breaks**: Use `\n` for line breaks in multi-paragraph or multi-line strings for better readability.
   - Example: `<string name="message">Line 1\nLine 2\nLine 3</string>`
7. Update `LanguageChooser.kt`'s `getCountryCode()` function if language code differs from country code
8. Test language switching via Settings dialog
9. All ~318 strings must be translated for complete localization

## Build and Test Commands

### Warnings

- **Fix compiler and test warnings directly**: When a compile or test run reports warnings in project code, fix them in the same change instead of leaving them for later. Do not suppress warnings with annotations or `@Suppress` unless the warning is a verified false positive, and explain that in the code comment.

### Building

```bash
# Build all platforms
./gradlew build

# Build Android APK
./gradlew :composeApp:assembleDebug

# Build iOS framework (macOS only)
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64

# Build Web/WASM bundle
./gradlew :composeApp:wasmJsBrowserDevelopmentWebpack
```

### Running

```bash
# Run desktop version
./gradlew :composeApp:run

# Install on Android device/emulator
./gradlew :composeApp:installDebug

# Run Web/WASM development server
./gradlew :composeApp:wasmJsBrowserDevelopmentRun
# Then open http://localhost:8080 in browser
```

### Testing

```bash
# Run all tests
./gradlew test

# Run common tests only
./gradlew :composeApp:cleanTestDebugUnitTest :composeApp:testDebugUnitTest

# Run translation coverage test specifically
./gradlew :composeApp:testDebugUnitTest --tests "de.egril.defender.ui.TranslationCoverageTest"
```

### Translation Testing

- **TranslationCoverageTest**: Automated test that verifies all user-facing strings are properly translated
  - Scans all UI code for hardcoded strings (except cheat codes and symbols)
  - Verifies all language files have identical keys
  - Runs as part of the standard test suite
  - **MUST pass** before merging any UI changes

## Code Style

### Naming Conventions

- Classes: PascalCase
- Functions/variables: camelCase
- Constants: UPPER_SNAKE_CASE
- Enum values: UPPER_SNAKE_CASE

### Control Flow

- **Use if-else for boolean conditions**: When checking a boolean for both true and false cases, use `if-else` instead of two separate `if` statements:

  ```kotlin
  // DON'T do this:
  if (condition) {
      doSomething()
  }
  if (!condition) {
      doSomethingElse()
  }
  
  // DO this instead:
  if (condition) {
      doSomething()
  } else {
      doSomethingElse()
  }
  ```

### File Structure

- One class per file (unless nested/sealed classes)
- Group related functionality
- Keep files focused and cohesive

### Documentation Files

- **NEVER** add markdown files to the root directory (except README.md and INSTALL.md which are allowed)
- **ALWAYS** place documentation files under `/docs` in appropriate subfolders:
  - `/docs/changes/`: Implementation summaries and change documentation
  - `/docs/visual-guides/`: Visual guides and comparisons
  - `/docs/implementation/`: Technical implementation details
  - `/docs/features/`: Feature documentation
  - `/docs/guides/`: User and developer guides
  - `/docs/root/`: Core project documentation
- Use UPPERCASE_WITH_UNDERSCORES naming convention for documentation files

### Installation Guide Maintenance

- **Installation instructions** are maintained in **two places**:
  1. `INSTALL.md` - Detailed English installation guide for all platforms (root directory)
  2. `InstallationInfoScreen.kt` - In-app installation info screen (web version only, all supported languages)
- **ALWAYS update both** when making changes to installation instructions:
  - Update `INSTALL.md` with detailed English instructions
  - Update localized strings in all language files (`values/strings.xml`, `values-de/strings.xml`, `values-es/strings.xml`, `values-fr/strings.xml`, `values-it/strings.xml`)
  - Verify that `InstallationInfoScreen.kt` correctly displays the updated strings
- The installation info screen is accessible only on the web version via an Info button on the main menu

### Comments

- Use KDoc for public APIs
- Avoid obvious comments
- Explain "why" not "what" for complex logic

## Testing Strategy

### Test Structure

- Unit tests in `commonTest/kotlin/` (run on all platforms including WASM)
- UI tests in `desktopTest/kotlin/` for Compose UI testing (desktop only)
- Test game logic in isolation
- Use descriptive test names

### Test Coverage

- Core game mechanics (tower placement, attacks, movement)
- Edge cases (boundary conditions, invalid inputs)
- State transitions
- **Code quality validation tests**:
  - `TranslationCoverageTest`: Verifies all strings use localization
  - `UnicodeEmojiValidationTest`: Ensures no Unicode emojis in code or language files (WASM compatibility)
- **Always add tests for new or changed behavior**
  - When adding new features, create tests that verify the feature works as expected
  - When modifying existing behavior, add tests that verify both the old behavior is prevented and new behavior works
  - Example: For end turn warning changes, test scenarios where warning should/shouldn't appear

### UI Testing Guidelines

- Use Compose Test Rule for UI component testing
- Test user interactions (button clicks, text input, etc.)
- Verify UI state changes based on game state
- Capture screenshots for visual verification when appropriate
- See `GamePlayScreenTest.kt` for examples of UI tests

### Cheat Codes (for testing)

**In-Game** (click coins display):

- `cash`: Add 1000 coins
- `mmmoney`: Add 1000000 coins
- `spawn <type> <level>`: Spawn enemy
  - Valid types: `goblin`, `ork`, `ogre`, `skeleton`, `wizard` (maps to EVIL_WIZARD), `witch`, `bluedemon`, `reddemon`, `evilmage`, `redwitch`, `greenwitch`, `ewhad`, `dragon`
  - Level is optional (scales enemy health)

**World Map** (click title):

- `unlock`, `unlockall`: Unlock all levels

## Common Pitfalls to Avoid

1. **Platform-specific code in commonMain**: Keep platform logic in respective source sets
2. **Breaking save compatibility**: Maintain backward compatibility for SavedGame and WorldMapSave models
3. **Performance**: Avoid excessive recomposition; use remember and derivedStateOf
4. **State mutations**: Be careful with mutable state; prefer immutable updates where possible
5. **Hexagonal grid constraints**: Game uses hexagonal offset coordinates (even-q); respect neighbor calculations from HexUtils
6. **JSON serialization**: Use manual serialization (not kotlinx.serialization) to match existing patterns in EditorJsonSerializer and SaveJsonSerializer
7. **Level Editor**: Desktop and web/wasm only - not available on mobile platforms
8. **File storage paths**: Use FileStorage interface for platform-specific paths
9. **Large file refactoring**: Keep UI component files under 500 lines; keep all production Kotlin files under 1000 lines. Extract into modular structure (see `ui/gameplay/` pattern). CI runs `.github/scripts/check-file-length.sh`, which fails on new files over 1000 lines. Files already over the limit are listed in `.github/file-length-allowlist.txt`; they may not grow, and their entries must be removed once they drop to 1000 lines or fewer.
10. **Hardcoded strings**: NEVER use hardcoded strings in UI (e.g., `Text("Hello")`). Always use `stringResource(Res.string.key_name)`. Add new strings to ALL language files (values/, values-de/, values-es/, values-fr/, values-it/). Run `TranslationCoverageTest` to verify.

## Dependencies

### Required

- JDK 11 or higher
- Gradle 8.9 (included via wrapper)

### Localization

- **compose-multiplatform-localize** plugin (v2.0.1): String resource management and code generation
- **FlagKit** (v1.1.0): Vector flag icons for language selection UI
- **multiplatform-settings** (v1.3.0): Cross-platform settings persistence (prepared for future use)

### Platform-Specific

- **Android**: Android SDK, compileSdk 34, minSdk 24, targetSdk 34
- **iOS**: macOS with Xcode
- **Web/WASM**: Modern browsers (Chrome, Firefox, Safari, Edge) with WebAssembly support

## Documentation

- `README.md`: Overview and quick start
- `docs/root/DEVELOPMENT.md`: Detailed architecture and development guide
- `docs/root/GAMEPLAY.md`: Game mechanics and rules
- `docs/guides/TESTING_GUIDE.md`: Manual testing procedures for UI
- `docs/root/RUNNING.md`: Platform-specific running instructions
- `docs/guides/LEVEL_EDITOR.md`: Level editor features and usage (desktop and web/wasm only)
- `docs/implementation/SAVE_LOAD_IMPLEMENTATION.md`: Save/load system architecture
- `docs/features/GAMEPLAY_SCREEN_EXTRACTION.md`: UI component refactoring details
- `docs/features/LEVEL_EDITOR_REFACTORING.md`: Editor component refactoring
- `docs/features/CODE_REFACTORING_ANALYSIS.md`: Code organization and patterns
- `docs/guides/WEB_WASM_GUIDE.md`: Web/WASM platform guide
- `docs/implementation/LOCALIZATION_IMPLEMENTATION.md`: Localization system implementation and usage
- `docs/changes/APPLICATION_BANNER_THEME_AWARE.md`: ApplicationBanner theme-aware implementation
- `docs/visual-guides/APPLICATION_BANNER_VISUAL_COMPARISON.md`: Visual comparison of banner changes

## Version Control

### Commit Messages

- Use descriptive commit messages
- Reference issue numbers when applicable
- Keep commits focused and atomic

### Pull Requests

- Test on at least one platform before submitting
- Run MegaLinter before finishing and fix all issues found
- Update documentation for new features
- Ensure all tests pass
- Do not change the PR title after initial naming; only removing a leading [WIP] is allowed
- **Always include closing keywords** in the PR description for every issue the PR resolves, so GitHub auto-closes the issue on merge. Use the format `Closes #<issue-number>` (one per line if multiple). Example:

  ```text
  Closes #42
  Closes #57
  ```

## Important Notes

- Game uses hexagonal grid with offset coordinates (even-q vertical layout)
- Pathfinding uses custom hexagonal algorithm with blocked tile detection
- Towers cannot be destroyed (game design choice), except Dragon's Lair can't be sold
- Each enemy reaching the end costs 1 health point
- Tower upgrades: +5 damage, +0.5 range per level (some towers have max ranges)
- Initial building phase allows instant tower placement
- Subsequent tower placements require build time (1-2 turns based on tower type)
- Dwarven Mine: Special tower that generates coins through mining (dig action)
- Dragon's Lair: Special structure that spawns dragons (cannot be sold or upgraded)
- Enemy abilities: Some enemies can summon, heal, disable towers, or have damage immunities
- Save/Load system: Automatic world map progress saving, manual in-game saves
- Level Editor: Desktop and web/wasm only, stores data in `~/.defender-of-egril/gamedata/` (Linux/Mac) or `%USERPROFILE%\.defender-of-egril\gamedata\` (Windows)
- Pan and Zoom: All platforms support panning (drag) and zooming (mouse wheel/pinch, 0.5x to 3x)
- Minimap: Automatically appears when zoomed in to show current viewport position
- Localization: Supports English (default), German, Spanish, French, and Italian. Language can be switched via Settings button on all screens. Uses `compose-multiplatform-localize` plugin for string resource management.
- Web SEO: When changing web content and `frontend/composeApp/src/wasmJsMain/resources/sitemap.xml`, update `<lastmod>` to the current change date if it differs.

## Resources

For more details, refer to:

- Architecture: `docs/root/DEVELOPMENT.md`
- Game rules: `docs/root/GAMEPLAY.md`
- Testing: `docs/guides/TESTING_GUIDE.md`
- Level Editor: `docs/guides/LEVEL_EDITOR.md`
- Save/Load: `docs/implementation/SAVE_LOAD_IMPLEMENTATION.md`
- UI Refactoring: `docs/features/GAMEPLAY_SCREEN_EXTRACTION.md`, `docs/features/LEVEL_EDITOR_REFACTORING.md`
- Web Platform: `docs/guides/WEB_WASM_GUIDE.md`
- Localization: `docs/implementation/LOCALIZATION_IMPLEMENTATION.md`
