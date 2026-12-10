# Single Tutorial Infos - Implementation Details

## Overview

The Single Tutorial Infos system provides a unified, reusable framework for displaying one-time informational dialogs during gameplay. This system separates standalone info popups from the sequential tutorial flow, allowing for better code organization and easier addition of new info types.

## Architecture

### InfoType Enum

Defines the types of single tutorial infos that can be displayed:

```kotlin
enum class InfoType {
    DRAGON_INFO,        // Dragon behavior explanation
    GREED_INFO,         // Dragon greed explanation (greed > 0)
    VERY_GREEDY_INFO,   // Dragon very greedy explanation (greed > 5)
    MINE_WARNING,       // Mine under threat from dragon
    NONE                // No info to show
}
```

### InfoState Data Class

Manages the state of single tutorial infos:

```kotlin
data class InfoState(
    val activeInfos: List<InfoType> = emptyList(),  // Infos shown in the combined popup, in display order
    val seenInfos: Set<InfoType> = emptySet(),
    val mineWarningId: Int? = null  // For mine warnings, track which mine
)
```

**Key Features:**

- Several infos can be open at once and share one combined popup
- Maintains set of seen infos to prevent re-showing
- Stores mine ID for mine warnings
- Immutable state with helper methods
- `currentInfo` is the first open info (or `NONE`), kept for callers that check a single info

**Methods:**

- `shouldShowOverlay()`: Check if overlay should be displayed
- `hasSeen(type)`: Check if a specific info has been seen
- `isShowingStandalone()`: Check if a standalone info (`TOWER_INFO`, `SPECIAL_TOWERS_INFO`) is open
- `showInfo(type, mineId?, towerId?)`: Replace all open infos with one (explicit player actions)
- `addInfo(type, mineId?)`: Add an info to the combined popup and mark it as seen
- `dismissInfo()`: Close all open infos and mark them as seen
- `clearSeenInfos()`: Reset seen infos (for testing)

**Game-triggered infos** use the `GameState` extensions in `game/InfoPopups.kt`:

- `presentInfo(type, mineId?)`: Shows an info once, combined with other open infos, and records it in `GameState.infoLog` (the storybook). Standalone infos wait until no other info is open and are not recorded.
- `closeInfoPopups()`: Closes all open infos and releases the mine warning they report. Called when the player ends the turn.

## Integration Points

### GameState

Added `infoState: MutableState<InfoState>` to manage single tutorial infos, and `infoLog` (auto-triggered infos shown this level, oldest first) which feeds the storybook:

```kotlin
val infoState: MutableState<InfoState> = mutableStateOf(InfoState())
val infoLog: SnapshotStateList<InfoLogEntry> = mutableStateListOf()
```

**Note:** The `mineWarnings` SnapshotStateList is maintained in GameState as it's used by the GameEngine to track which mines are under threat. The InfoState system reads from this list to display warnings.

### TutorialOverlay

Updated to support both sequential tutorials and single infos:

**Parameters:**

- `activeInfos: List<InfoType> = emptyList()`
- `onDismissInfo: (() -> Unit)? = null`

**Priority System:**

1. Info popups (if activeInfos is not empty); several infos are stacked as sections of one card
2. Sequential tutorial (if currentStep != NONE)

**Section rendering:** `LocalInfoSectionMode` (in `ScrollableInfoCard.kt`) makes `ScrollableInfoCard` render only its title and content. The combined popup and the storybook use it to show each info without its own card.

### Storybook

`StoryLogbookDialog` lists story messages and `infoLog` entries together, newest first. Info entries are rendered with `InfoContent` in section mode, so they show the same text as the popup.

### GamePlayScreen

**Dragon infos** (`GamePlayScreenEffects.kt`): every applicable info is presented; `presentInfo` skips infos already seen.

```kotlin
LaunchedEffect(gameState.attackers.size, gameState.infoState.value) {
    val dragons = gameState.attackers.filter { it.type.isDragon && !it.isDefeated.value }
    if (dragons.isNotEmpty()) {
        if (dragons.any { it.greed > 5 }) gameState.presentInfo(InfoType.VERY_GREEDY_INFO)
        if (dragons.any { it.greed > 0 }) gameState.presentInfo(InfoType.GREED_INFO)
        gameState.presentInfo(InfoType.DRAGON_INFO)
    }
}
```

**Mine Warning LaunchedEffect:**

```kotlin
LaunchedEffect(gameState.mineWarnings.size, gameState.infoState.value) {
    gameState.mineWarnings.firstOrNull()?.let { mineId ->
        gameState.presentInfo(InfoType.MINE_WARNING, mineId)
    }
}
```

**Overlay Display:**

```kotlin
TutorialOverlay(
    currentStep = gameState.tutorialState.value.currentStep,
    isNextEnabled = gameState.tutorialState.value.isNextEnabled(),
    onNext = { /* tutorial next logic */ },
    onSkip = { /* tutorial skip logic */ },
    activeInfos = gameState.infoState.value.activeInfos,
    onDismissInfo = { gameState.closeInfoPopups() }
)
```

**Turn end:** `endPlayerTurn()` (`ui/GameViewModelTurns.kt`) calls `closeInfoPopups()` first, so info popups do not carry into the next turn. Their entries stay in the storybook for the rest of the level.

## Info Types

### Dragon Info

**Trigger:** First time a dragon appears (not defeated)

**Content:**

- Dragon movement pattern (walk/fly alternation)
- Dragon eating behavior (devours enemies)
- Dragon level system (HP ÷ 500)

### Greed Info

**Trigger:** Dragon greed > 0 (first time)

**Content:**

- Greed mechanic explanation
- Adjacent unit devouring behavior

**Priority:** Shown after Dragon Info if both conditions are met

### Very Greedy Info

**Trigger:** Dragon greed > 5 (first time)

**Content:**

- Very greedy behavior (mine destruction)
- Mine targeting and health absorption
- Defense recommendations

**Priority:** Highest priority, shown before Greed Info if both conditions are met

### Mine Warning

**Trigger:** Dragon can reach a mine next turn (from GameEngine)

**Content:**

- Warning that mine is under threat
- Dwarves preparing to defend

**Special Behavior:**

- Can show multiple times (one per mine)
- Tracks specific mine ID
- Removed from queue when dismissed

## Testing

Comprehensive test coverage in `InfoStateTest.kt`:

**Test Cases:**

- Initial state verification
- Info display and dismissal
- Multiple sequential infos
- Seen tracking
- Mine warning ID handling
- Clear seen infos functionality
- Edge cases (dismiss without showing, repeated shows)

**All tests passing:**

- Unit tests for InfoState logic
- Compilation tests for Android and Desktop platforms
- Integration with existing tutorial system

## Benefits

### Code Organization

- Single, consistent system for all tutorial infos
- Reduced code duplication
- Clearer separation of concerns

### Maintainability

- Easy to add new info types
- Centralized state management
- Better testability

### User Experience

- Consistent info display behavior
- Prevents re-showing seen infos
- Priority system ensures important infos shown first

## Future Enhancements

### Potential Additions

- Additional info types for new game mechanics
- Configurable priority system
- Info queuing for multiple simultaneous triggers
- Persistent storage of seen infos across sessions
- Analytics tracking for info effectiveness

## Related Files

**Model:**

- `composeApp/src/commonMain/kotlin/de/egril/defender/model/InfoState.kt`
- `composeApp/src/commonMain/kotlin/de/egril/defender/model/GameState.kt`

**UI:**

- `composeApp/src/commonMain/kotlin/de/egril/defender/ui/gameplay/TutorialOverlay.kt`
- `composeApp/src/commonMain/kotlin/de/egril/defender/ui/gameplay/GamePlayScreen.kt`

**Tests:**

- `composeApp/src/commonTest/kotlin/de/egril/defender/model/InfoStateTest.kt`

**Documentation:**

- `docs/implementation/SINGLE_TUTORIAL_INFOS.md` (this file)
- `docs/implementation/TUTORIAL_IMPLEMENTATION.md` (sequential tutorial documentation)
