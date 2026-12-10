# Component Reference (companion to the Luminous Glass UI skill v3.5)

Lookup only. Read the section for a control when a task needs it. Do not implement the catalog wholesale, and do not add a component the user did not ask for.

## Rules for every component

1. Pick the simplest component that supports the task; prefer Material 3 and customize its theme-aware colors and shapes rather than rebuilding it.
2. All colors come from `Glass.colors` or `MaterialTheme.colorScheme`. No hardcoded black or white.
3. Every interactive component needs semantics, a 48dp target, and the relevant states: default, pressed, focused, selected, disabled, loading, error.
4. Check the project's Compose and Material 3 versions and existing dependencies before using an API; several below changed across versions.
5. Verify in light and dark, with large font scale, narrow width, keyboard visible, and the relevant insets.

---

## 1. Input

**Buttons.** `Button` (one primary action), `FilledTonalButton`, `OutlinedButton`, `TextButton` (dialogs, compact areas), `IconButton` (needs `contentDescription`), `FloatingActionButton` (one frequent screen-level action). Destructive actions use the error role with an explicit consequence label. Disabled content stays readable.

```kotlin
Button(
    onClick = onStart,
    enabled = enabled,
    colors = ButtonDefaults.buttonColors(
        containerColor = Glass.colors.accent,
        contentColor = Glass.colors.onAccent
    ),
    shape = GlassShapes.Button,
    modifier = Modifier.heightIn(min = 48.dp)
) { Text("Start session") }

OutlinedButton(
    onClick = onCancel,
    border = BorderStroke(1.dp, Glass.colors.borderFocal),
    shape = GlassShapes.Button
) { Text("Cancel") }
```

**Text fields.** `OutlinedTextField` with token colors. Password: `PasswordVisualTransformation` plus a show/hide toggle with a state description. Numeric: set the keyboard type and validate (keyboard type is not validation). Search: clear action, empty and loading states. Multiline: sensible `minLines`/`maxLines`, send/save action stays reachable with the IME open.

```kotlin
OutlinedTextField(
    value = value, onValueChange = onValueChange,
    label = { Text(label) },
    supportingText = supportingText?.let { { Text(it) } },
    isError = isError,
    shape = GlassShapes.Button,
    colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Glass.colors.accent,
        unfocusedBorderColor = Glass.colors.borderFocal,
        focusedLabelColor = Glass.colors.accent,
        cursorColor = Glass.colors.accent
    ),
    modifier = Modifier.fillMaxWidth()
)
```

**Checkbox, radio, switch.** Radio for exactly one choice, checkbox for independent choices, switch for immediate on/off settings. When the whole row is the click target, make the row `selectable`/`toggleable` and pass `onClick = null` to the inner control so a tap is not handled twice and TalkBack does not announce it twice.

```kotlin
Row(
    Modifier.fillMaxWidth()
        .selectable(selected = selected == option, role = Role.RadioButton, onClick = { onSelect(option) })
        .padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    RadioButton(selected = selected == option, onClick = null)
    Spacer(Modifier.width(12.dp))
    Text(option, color = Glass.colors.textPrimary)
}
```

**Dropdown / select.** `ExposedDropdownMenuBox` with a read-only field. The anchor modifier API changed: newer Material 3 uses `Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable)`; older versions use the no-argument `menuAnchor()`. Match the project's version. Autocomplete is not a static dropdown: keep the query text, filter real options, show loading and no-results states, support keyboard selection. Multi-select must show selected values and offer clear/apply if selection is staged.

**Slider, range, segmented control, stepper, rating.** Material `Slider` / `RangeSlider` with units and meaningful bounds. Segmented control for 2-5 short mutually exclusive options only. Numeric stepper clamps to bounds and disables the buttons at the limits. Rating exposes its current value to accessibility. A color picker shows a textual value (HEX/RGB); never communicate selection by color alone.

**Date and time pickers.** Material 3 `DatePicker`/`TimePicker` in `DatePickerDialog`, `AlertDialog`, or a sheet. Keep the canonical value (millis, `LocalDate`) in state, never a formatted string; validate min/max and be explicit about timezone.

**File and image selection.** Use Activity Result contracts (`OpenDocument`, `GetContent`, `PickVisualMedia`, `CreateDocument`), request only the access needed, persist URI permission only when long-term access is required. Show name, type, size, progress, retry, remove, and failure. Validate type and size outside the UI. Drag-and-drop is optional and never the only path.

```kotlin
val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    uri?.let(onDocumentSelected)
}
Button(onClick = { picker.launch(arrayOf("application/pdf")) }) { Text("Choose PDF") }
```

---

## 2. Navigation (beyond the core)

- App bar: set all five color roles explicitly (see core section 6).
- Tabs: `PrimaryTabRow` for primary peer views, `SecondaryTabRow` for related subviews.
- Drawer: `ModalNavigationDrawer` with `ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer)`; `PermanentNavigationDrawer` only on large screens.
- Menus: `DropdownMenu` for a small set of contextual actions, anchored to the trigger.
- Breadcrumbs are rare on compact screens; use a clear title and Back. Prefer lazy loading over pagination unless users need page control.
- Wizard/stepper: show progress, validate each step, allow safe Back, preserve entered data.
- Command palette and shortcuts are optional power-user features for hardware keyboards; always keep a touch alternative and avoid platform shortcut conflicts.

---

## 3. Feedback and overlays

| Pattern | Interrupts | Use |
| :-- | :-- | :-- |
| Snackbar | No | Brief confirmation with Undo/Retry; one at a time |
| Toast | No | Rare simple system-style confirmation; prefer Snackbar |
| Banner | Low | Persistent app-wide status (offline, sync) until resolved |
| Inline alert | No | Field or section validation and context warnings |
| Badge / dot | No | Unread count or attention state |
| Alert dialog | Yes | Irreversible or critical decision only |
| Notification inbox | No | Persistent history the user can review |
| Ongoing notification | OS-level | Active timer, upload, foreground work |

Do not use a dialog for ordinary success, or a toast for an error that needs an action.

**Snackbar with Undo.** Position above the dock and FAB; on a thread route (no dock) position relative to the content and composer. It must not cover the keyboard or the primary action.

```kotlin
val hostState = remember { SnackbarHostState() }
val scope = rememberCoroutineScope()
// Scaffold(snackbarHost = { SnackbarHost(hostState) }) { ... }
scope.launch {
    val result = hostState.showSnackbar(
        message = "Session removed", actionLabel = "Undo",
        withDismissAction = true, duration = SnackbarDuration.Short
    )
    if (result == SnackbarResult.ActionPerformed) onUndo()
}
```

**Banner / inline alert.** State what happened and how to resolve it. Use semantic container/content pairs (`errorContainer`/`onErrorContainer`, `secondaryContainer`/`onSecondaryContainer`), plus text or an icon, never color alone.

**Notifications.** Model them as data: id, title, body, timestamp, category, read state, destination. Inbox needs read/unread, mark-all-read, empty/loading/error states, and deep links that validate the destination before navigating. Use Android notification permission and channels, with an in-app settings screen. Badges cap large counts (`99+`), expose the full count to accessibility, and clear when the unread state clears.

**Tooltip, popover, context menu.** Tooltips explain unfamiliar controls and never hold essential instructions; support long-press/focus, never hover-only. Popovers and menus anchor to the trigger, dismiss on outside tap and Back, stay on screen, and use opaque surfaces when dense.

**Progress, loading, skeleton, empty, error.** Determinate progress when the total is known, indeterminate otherwise; never an endless spinner without status or recovery. Skeletons match the final content geometry and do not flash on very short loads.

```kotlin
when {
    isLoading && !hasContent -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) {
            Box(Modifier.fillMaxWidth().height(72.dp)
                .clip(GlassShapes.Card).background(Glass.colors.surfaceRaised))
        }
    }
    else -> content()
}
```

---

## 4. Data display and layout

- Cards only when a boundary helps. Lists are the default for settings, features, messages, and compact data. Chips are filters/categories/selected entities, not tiny buttons. Badges show status or counts. Avatars use consistent sizing with initials/icon fallback; presence needs a text or semantic label, not color alone.
- `FilterChip` with `secondaryContainer`/`onSecondaryContainer` for selected.
- Tables suit dense comparison, not ordinary phone layouts: prefer key-value rows, or a horizontally scrollable table only when needed. Label headers for accessibility, use stable keys, never rely on color alone.
- Tree views only for truly hierarchical data, with expand/collapse semantics and more than indentation to show depth.
- Accordion: stateful header (`rememberSaveable`), `AnimatedVisibility` body, `contentDescription` that says "Expand/Collapse <title>", `HorizontalDivider` between sections.
- Carousel: `LazyRow`; show a partial next item only to signal scrolling. Timeline: labels for time and status, not just markers.
- KPI cards: label, value, unit, time range, optional trend context.
- Charts, heatmaps, gauges, sparklines: each answers a question and has labels, units, a legend, an accessible text summary, and empty/loading/error states. Never fabricate data or add decorative percentages. Inspect the project's existing chart library first; otherwise use a small Canvas implementation rather than a heavy new dependency for a single progress indicator.
- Layout: Compose primitives, `FlowRow`, lazy containers, adaptive window-size layouts. Avoid nested independently scrolling containers without a reason. Give lazy items stable keys.

---

## 5. Specialized patterns (implement only when the product needs them)

**Drag-and-drop, kanban, split pane, bulk actions.** Drag always has a visible non-drag alternative (move menu or buttons) and shows handle, drag state, and drop target. Kanban scrolls horizontally on phones and goes multi-column on wide windows. Bulk-action bar appears only when selection count is above zero, announces the count, and offers cancel. Split panes only on expanded widths; single-pane navigation on compact. Check the project's Compose version before using Foundation drag-and-drop APIs; do not ship an untested gesture system.

**OTP, password strength, biometrics, CAPTCHA.** OTP supports paste, autofill, focus movement, backspace, error, and a resend timer, and is not six inaccessible independent fields. Password strength shows textual criteria, not only a colored meter. Biometrics use AndroidX Biometric and the OS prompt. CAPTCHA is a provider integration; never fake one locally.

**Rich text, document viewer, media player, image cropper.** These are editors/viewers, not text fields. Before building: list supported formats and operations, inspect dependencies and licensing, define loading, unsupported-format, permission, failure, and empty states, and prefer a maintained library or platform API over a pretend viewer. Players need play/pause, seek, duration, captions where available, and audio-focus and lifecycle handling. PDF viewers need page navigation, zoom, and an error state. Crop tools support cancel/confirm and keep the original until commit.

**Collaboration: typing, presence, reactions, mentions, threads.** Group consecutive messages without redundant metadata. Support timestamps, delivery/read state, retry for failed sends, and accessible message actions. Typing indicators are temporary and must not shift the list. Reaction pickers and context menus anchor to the selected message and dismiss on outside tap and Back. Mentions and slash commands filter real suggestions, support keyboard navigation, and announce result counts. Reply context is compact but visually distinct.

**Onboarding, coach marks, paywall, feedback.** Splash is brief and never replaces a real loading state. Walkthroughs are skippable and resumable. Coach marks highlight one target at a time, never cover the control being explained, and have Skip/Next/Done. Paywalls disclose price, billing period, trial, renewal, and cancellation clearly and keep the close control visible. NPS/feedback prompts are dismissible and never interrupt an active task.

**Pull-to-refresh, swipe actions, mini-player, speed dial.** Use the pull-to-refresh APIs in the project's Material 3 version, with an accessible refresh alternative. Swipe actions always have a visible alternative (overflow menu), confirm destructive operations when appropriate, and restore the row if the operation fails. A mini-player or active-timer pill never covers the dock, FAB, snackbar, or system navigation, and expands into a dedicated screen. Speed dial only when several frequent related actions exist; label every action, close on Back and outside tap; otherwise use one FAB.

**Theme/language, clipboard, QR.** Theme setting offers System / Light / Dark and persists the choice. Use Android locale APIs for language and say so if a restart is needed. Clipboard actions give brief confirmation and never copy sensitive data without clear intent. QR/barcode needs a quiet zone, high contrast, a text fallback, and copy/share; never put decorative glass over the code.

---

## 6. Web and desktop concepts translated to Android

| Concept | Android adaptation |
| :-- | :-- |
| Hover tooltip | Long-press or focus tooltip, or inline helper text |
| Right-click menu | Long-press menu plus a visible overflow action |
| Drag-and-drop dropzone | Native file picker; drag/drop as an enhancement |
| Breadcrumb | Screen title and Back |
| Pagination | Lazy loading or explicit page controls when required |
| Cookie/consent banner | Only if the app actually needs consent; use a clear preference screen |
| Cmd/Ctrl shortcut | Hardware-keyboard shortcut with a touch alternative |
| Resizable split pane | Adaptive two-pane layout on expanded windows |
| Browser push | Android notification permission and channels |
| Browser file upload | Activity Result picker and URI permission management |

---

## 7. Testing

Previews for each significant component: light, dark, disabled and error, long text and large font scale, narrow width, keyboard visible (inputs), empty and loading (data components). Compose UI tests for critical flows: theme switching, dialog confirm/cancel, sheet dismissal, drawer navigation, tab selection, form validation, file-picker result handling, chat composer with IME, and route-driven dock visibility (visible on top-level routes, hidden on the thread route, restored on Back).
