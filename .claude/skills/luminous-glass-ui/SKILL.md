---
name: jetpack-compose-luminous-glass-ui
description: Design system and Compose implementation guide for restrained, content-first Android UIs with selective luminous glass, full light/dark theme parity, route-driven navigation and chat-thread behavior, clear hierarchy, accessible contrast, and purposeful motion. Read components.md only when a task needs a specific component.
version: 3.5.0
platform: Android (Jetpack Compose / Material 3)
minSdk: 26
targetSdk: 35
recommended_libraries:
  - androidx.compose.material3:material3
  - dev.chrisbanes.haze:haze (optional, real backdrop blur)
---

# Jetpack Compose Luminous Glass UI (v3.5)

Calm, premium Android UI in dark and light themes. Glass and glow are accents, not the whole interface. Design the product experience first.

This file is the always-loaded core. `components.md` (same folder) is a lookup reference: read it only when the task needs a specific control (text field, picker, notification inbox, chart, OTP, etc.). Do not load or implement it wholesale.

---

## 1. Principles

1. **Content before decoration.** Every element must show information, offer an action, show state, or set hierarchy. Remove anything that does none of these.
2. **One focal point per screen.** One obvious primary thing and one primary action.
3. **Glass is a material, not a default.** Mix glass, quiet surfaces, open layouts, dividers, and plain typography. Glass is for focal surfaces only.
4. **Glow is for meaning.** Primary action, selected state, or active progress only. Start with no glow; add it only if hierarchy gets clearer. If removing it makes the screen feel empty, fix the layout instead.
5. **No template repetition.** Not every section in the same rounded card; no default 2x2 grid.
6. **Whitespace is deliberate.** Do not fill every area.
7. **Product-specific copy and structure.** No filler like "Unlock your potential".
8. **Theme parity.** Theme switching changes every component, not just the background. Components never hardcode colors; they read from the theme.
9. **Build only what the task needs.** Prefer native Material 3 components, reuse the app's architecture, and make the smallest coherent change.

---

## 2. Theme and Tokens

One source of truth: a `GlassColors` instance per theme, provided through a `CompositionLocal` and mapped onto the Material 3 `ColorScheme`. Components read `Glass.colors` (custom glass roles) or `MaterialTheme.colorScheme` (standard roles). Never `Color.Black`, `Color.White`, or a dark-only value inside a reusable component.

```kotlin
@Immutable
data class GlassColors(
    val isDark: Boolean,
    val canvas: Color,
    val ambient: Color,
    val surfaceQuiet: Color,
    val surfaceRaised: Color,
    val surfaceFocal: Color,
    val surfaceSolid: Color,   // opaque: dialogs, sheets, menus, blur fallback
    val borderSubtle: Color,
    val borderFocal: Color,
    val borderTop: Color,      // specular top edge (dark); equals borderFocal in light
    val accent: Color,         // primary actions, selected state
    val onAccent: Color,
    val accentAlt: Color,      // secondary highlight (selected icon/label)
    val accentMuted: Color,    // unselected decorative icons
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color
)

val DarkGlassColors = GlassColors(
    isDark = true,
    canvas = Color(0xFF090A0F),
    ambient = Color(0xFF2E2A5E),
    surfaceQuiet = Color(0x0AFFFFFF),    // ~4%
    surfaceRaised = Color(0x12FFFFFF),   // ~7%
    surfaceFocal = Color(0x1AFFFFFF),    // ~10%
    surfaceSolid = Color(0xFF151622),
    borderSubtle = Color(0x18FFFFFF),
    borderFocal = Color(0x2BFFFFFF),
    borderTop = Color(0x38FFFFFF),
    accent = Color(0xFF5B5CE6),
    onAccent = Color(0xFFFFFFFF),
    accentAlt = Color(0xFFA78BFA),
    accentMuted = Color(0xFF8B82C8),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFADB2C2),
    textTertiary = Color(0xFF7C8498)
)

// Light glass is frosted/opaque, not translucent: white surfaces separated by visible outlines.
val LightGlassColors = GlassColors(
    isDark = false,
    canvas = Color(0xFFF7F5FF),
    ambient = Color(0xFFEAE4FF),
    surfaceQuiet = Color(0xFFF1EEFA),
    surfaceRaised = Color(0xFFFFFFFF),
    surfaceFocal = Color(0xFFFFFFFF),
    surfaceSolid = Color(0xFFEEEBF7),
    borderSubtle = Color(0xFFDCD7EA),
    borderFocal = Color(0xFFC7B9EF),
    borderTop = Color(0xFFC7B9EF),
    accent = Color(0xFF5947D8),
    onAccent = Color(0xFFFFFFFF),
    accentAlt = Color(0xFF7255D6),
    accentMuted = Color(0xFF6F64A8),
    textPrimary = Color(0xFF17172B),
    textSecondary = Color(0xFF5F6075),
    textTertiary = Color(0xFF6B6C80)
)

val LocalGlassColors = staticCompositionLocalOf { DarkGlassColors }

object Glass {
    val colors: GlassColors
        @Composable @ReadOnlyComposable get() = LocalGlassColors.current
}

private fun GlassColors.toMaterial(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent, onPrimary = onAccent,
        secondary = accentAlt,
        background = canvas, onBackground = textPrimary,
        surface = canvas, onSurface = textPrimary, onSurfaceVariant = textSecondary,
        surfaceContainerLowest = canvas,
        surfaceContainerLow = surfaceSolid, surfaceContainer = surfaceSolid,
        surfaceContainerHigh = surfaceSolid, surfaceContainerHighest = surfaceSolid,
        outline = textTertiary, outlineVariant = borderFocal
    )
}

@Composable
fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val glass = if (darkTheme) DarkGlassColors else LightGlassColors
    CompositionLocalProvider(LocalGlassColors provides glass) {
        MaterialTheme(colorScheme = glass.toMaterial(), content = content)
    }
}
```

Notes:
- Material containers (dialogs, sheets, menus, drawers) map to the opaque `surfaceSolid`, never the translucent glass fills.
- Status colors (success, warning, error, info) stay semantically distinct from the brand accent in both themes.
- Contrast was estimated by hand (accent with white label about 5:1, light tertiary text about 4.8:1). Re-verify in the real UI with a contrast checker.
- Use few surface levels per screen and one main accent treatment.

### Spacing (4/8dp grid) and radii

```kotlin
object GlassSpacing {
    val ScreenHorizontal = 16.dp
    val SectionGap = 24.dp
    val ItemGap = 12.dp
    val CardPadding = 16.dp
    val DockClearance = 96.dp   // bottom content padding so lists clear the dock
}

object GlassShapes {
    val Card = RoundedCornerShape(20.dp)
    val Button = RoundedCornerShape(14.dp)
    val Pill = CircleShape
}
```

Vary silhouettes by role (card, row, pill) within this radius set.

### System bars and insets

Call `enableEdgeToEdge()` and pass `SystemBarStyle` explicitly when the app has its own theme toggle (the default only follows the system setting):

```kotlin
val bar = if (dark) SystemBarStyle.dark(Color.Transparent.toArgb())
          else SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
```

Bar icon appearance must match the surface behind it. Inset ownership is covered in section 7.

---

## 3. Typography

One family (Inter, Plus Jakarta Sans, or Roboto Flex), few weights. Build hierarchy with size, weight, spacing, or color, not all at maximum. Sentence case; uppercase overlines only for short section metadata. Do not shrink body text to look minimal; test with system font scaling.

| Role | Size / Line | Weight | Tracking |
| :-- | :-- | :-- | :-- |
| Screen title | 24 / 30 | Bold | -0.5 |
| Card title | 18 / 24 | SemiBold | -0.2 |
| Section header | 16 / 22 | SemiBold | 0 |
| Body / chat | 15 / 22 | Normal | 0 |
| Button label | 15 / 20 | Medium | 0.1 |
| Meta | 13 / 18 | Normal | 0 |
| Overline | 11 / 14 | SemiBold | 1.2 |
| Nav label | 11 / 14 | Medium | 0.2 |

---

## 4. Core Modifiers

### Glass surface (theme-aware through tokens)

```kotlin
enum class GlassLevel { Quiet, Raised, Focal }

fun Modifier.glassSurface(
    level: GlassLevel = GlassLevel.Raised,
    shape: Shape = GlassShapes.Card
): Modifier = composed {
    val c = Glass.colors
    val fill = when (level) {
        GlassLevel.Quiet -> c.surfaceQuiet
        GlassLevel.Raised -> c.surfaceRaised
        GlassLevel.Focal -> c.surfaceFocal
    }
    val edge = if (level == GlassLevel.Focal) c.borderFocal else c.borderSubtle
    val top = if (level == GlassLevel.Focal) c.borderTop else edge
    this
        .clip(shape)
        .background(fill, shape)
        .border(1.dp, Brush.verticalGradient(listOf(top, edge)), shape)
}
```

Backdrop blur: `Modifier.blur()` blurs the composable itself, not what is behind it. For real backdrop blur on API 31+ use Haze, only where it improves the material and only in dark theme. Without blur, use `surfaceSolid` or raise fill opacity so text stays legible.

### Ambient glow (dark theme accent, use sparingly)

```kotlin
fun Modifier.ambientGlow(
    color: Color,
    alpha: Float = 0.25f,
    radiusScale: Float = 1.2f
): Modifier = drawWithCache {
    val brush = Brush.radialGradient(
        listOf(color.copy(alpha), color.copy(alpha * 0.3f), Color.Transparent),
        center = center,
        radius = (maxOf(size.width, size.height) / 2f) * radiusScale
    )
    onDrawBehind { drawRect(brush) }
}
```

Pass `Glass.colors.accent` or `Glass.colors.ambient`. In light theme prefer no glow, or a very soft tint wash (alpha 0.10-0.15) on the root background only. Draw the screen's one or two background blooms once on the root `Box` behind the `Scaffold`. Never stack full-screen glow layers or animate glows continuously.

### Press feedback (keeps click semantics)

```kotlin
fun Modifier.pressable(
    role: Role = Role.Button,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, tween(120), label = "press")
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, role = role, onClick = onClick)
}
```

Use on buttons and genuinely tappable cards only, not static content.

---

## 5. Components

Build composables around meaning (`NextStudySession`, `MoodCheckIn`, `PlannerAgenda`), not generic wrappers (`FancyCard`, `GlowBox`). Keep semantics, 48dp touch targets, and content descriptions inside reusable components. Every custom surface defines its own foreground, icon, border, pressed, focused, selected, disabled, and error colors for both themes.

### Focal card (one per screen)

```kotlin
@Composable
fun FocalCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(GlassLevel.Focal)
            .padding(GlassSpacing.CardPadding),
        content = content
    )
}
```

### Buttons

```kotlin
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Glass.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pressable(onClick = onClick)
            .clip(GlassShapes.Button)
            .background(c.accent),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = c.onAccent, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pressable(onClick = onClick)
            .glassSurface(GlassLevel.Quiet, GlassShapes.Button),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Glass.colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}
```

The primary CTA must be clear without glow. Add `ambientGlow` only if it is the single dominant action (dark theme). Use Material `Button` / `OutlinedButton` with the same token colors when you need disabled, loading, or icon variants (see `components.md`).

### List row (default for grouped features, instead of a tile grid)

```kotlin
@Composable
fun FeatureRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    val c = Glass.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = c.accentMuted, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = c.textSecondary, fontSize = 13.sp)
        }
    }
}
```

Separate rows with `HorizontalDivider(color = Glass.colors.borderSubtle)`. Icons are unboxed by default; use a badge only when it communicates category, status, or interaction.

### Compact nav dock

```kotlin
@Composable
fun GlassNavDock(
    items: List<NavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Glass.colors
    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .fillMaxWidth()
            .height(60.dp)
            .glassSurface(GlassLevel.Focal, GlassShapes.Pill),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { i, item ->
            val selected = i == selectedIndex
            val tint by animateColorAsState(
                if (selected) c.accentAlt else c.textSecondary,
                tween(180), label = "navTint"
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(i) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                Text(item.label, color = tint, fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}
```

Selected state uses two cues (accent color plus label weight). The dock must be visibly distinct from the canvas in both themes; in light theme the outline does that job.

### Progress bar (animate only when progress changes)

```kotlin
@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val c = Glass.colors
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(300), label = "progress")
    Box(modifier.height(6.dp).clip(CircleShape).background(c.borderSubtle)) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(p)
                .background(Brush.horizontalGradient(listOf(c.accent, c.accentAlt)), CircleShape)
        )
    }
}
```

---

## 6. Material Component Rules

Use standard Material 3 components with explicit, theme-aware colors, then apply the glass treatment only where a surface is a focal one. These are the app-specific decisions; standard Material sizing and defaults apply otherwise.

**Top app bar.** A frequent bug is the background switching theme while action icons keep default or hardcoded colors. Always set container and content colors, and test collapsed and scrolled states separately:

```kotlin
TopAppBar(
    title = { Text("Study planner") },
    navigationIcon = { IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
    actions = { IconButton(onClick = onSearch) {
        Icon(Icons.Default.Search, contentDescription = "Search") } },
    colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.surface,
        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
)
```

**Dialogs, sheets, menus, drawers.** Opaque `surfaceContainer` (never low-alpha glass behind dense text). Text and icons use `onSurface` / `onSurfaceVariant`. Primary action is `primary`/`onPrimary`. Destructive actions use the `error` role and a label that states the consequence. Dialogs are for one decision or confirmation, not long forms. Sheets have a drag handle, respect IME and nav-bar insets, and never hide the only primary action below an unreachable fold. Never dismiss silently when it would discard user input.

**Drawer.** Secondary or account-level destinations only; use the bottom dock for top-level ones. Selected item uses `secondaryContainer`/`onSecondaryContainer` plus a second cue (weight or marker).

**FAB.** Only for the screen's single frequent primary action. `primary`/`onPrimary`, no permanent neon glow. Never overlap the dock, snackbar, list actions, or IME. Extended FAB only when the icon alone is ambiguous.

**Text fields and search.** Outline visible in both themes, focus shown with `primary` (not glow alone), error shown with text or icon (not color alone), cursor and selection handles visible in both themes.

**Snackbars.** Brief non-blocking feedback with an optional undo. Position above the dock and FAB. Not for critical errors that need a decision.

**OS-owned windows** (permission prompts, pickers, biometric, share sheet) use platform APIs. Explain why a permission is needed before requesting it, but never imitate the OS dialog.

---

## 7. Navigation and Chat Thread Behavior

Use an Instagram-like navigation model as a behavioral reference, not a visual copy. The global bottom dock belongs to top-level destinations only, not every screen in the stack.

### 7.1 Hierarchy

Top-level destinations: Home, Planner, Calm, and the Chat landing screen (conversation list or assistant entry). An individual conversation is a nested destination inside Chat, not a top-level one.

| Screen | Global dock | Screen-specific bottom UI |
| :-- | :-- | :-- |
| Home, Planner, Calm | Visible, matching tab selected | None |
| Chat landing / list | Visible, Chat selected | Optional search/filter |
| Individual chat thread | Hidden | Composer anchored to bottom |
| Focused timer / exercise / media viewer / full-screen editor | Hidden | Task-specific controls |
| Modal or bottom sheet | Follows the underlying route | Modal actions |

### 7.2 Dock rules

- One consistent dock across all top-level destinations: same item order, icon family, size, and alignment.
- Use the Luminous Glass pill: theme-aware surface, visible outline, no permanent neon glow.
- Selected state has two cues; unselected items stay readable in both themes.
- 48dp minimum targets; keep labels for the four destinations rather than shrinking to imitate another app.
- Provide scroll clearance (`DockClearance`) so the dock never covers the last item or primary action. The dock is not a FAB container; the FAB must not overlap it.

### 7.3 Opening and leaving a thread

1. Navigate to a nested `ChatThread(conversationId)` destination.
2. Remove the dock entirely (not just transparent, and no active touch targets); thread content takes the freed space.
3. Show a compact top bar: Back, identity/status, and only essential actions.
4. Anchor the composer to the bottom safe area; the message list scrolls independently above it.
5. With the keyboard open, apply IME insets to the composer and list. Never bring the dock back or leave a dock-sized gap.
6. On Back, restore the dock with Chat selected, and preserve the list's scroll position and any thread draft.

The thread shows no second app-level navigation bar. The composer is a task control, not navigation.

### 7.4 Route-driven dock visibility

Derive visibility from the current destination, never from a Boolean toggled by individual screens. Match the destination's own route, not `destination.hierarchy`: `hierarchy` includes parent graphs, so a thread nested under a `"chat"` graph would keep the dock visible. With type-safe navigation use `destination.hasRoute<Home>()` and similar instead of strings.

```kotlin
val topLevel = listOf("home", "planner", "calm", "chat")   // "chat" = landing screen only
val backStackEntry by navController.currentBackStackEntryAsState()
val route = backStackEntry?.destination?.route              // thread route: "chat/{conversationId}"
val selectedIndex = topLevel.indexOf(route)
val showGlobalDock = selectedIndex >= 0

fun navigateToTopLevel(index: Int) {
    navController.navigate(topLevel[index]) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

Scaffold(
    bottomBar = {
        AnimatedVisibility(
            visible = showGlobalDock,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 3 },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(180)) { it / 3 }
        ) {
            GlassNavDock(navItems, selectedIndex.coerceAtLeast(0), ::navigateToTopLevel)
        }
    }
) { innerPadding ->
    NavHost(navController, startDestination = "home", modifier = Modifier.padding(innerPadding)) {
        // top-level and nested destinations
    }
}
```

Adapt route names and APIs to the project's Navigation Compose version. Avoid double-applying bottom insets: when the dock is visible it owns the navigation-bar inset; when hidden on a thread, the composer owns the navigation-bar and IME insets. Verify with gesture navigation, three-button navigation, and the keyboard open.

### 7.5 Thread layout and composer

- Full-height screen: compact top bar, independently scrolling message list, bottom-anchored composer.
- Message bubbles are content-sized; do not wrap every message in a large glass card. Incoming messages use a subtle theme-aware surface; the user's messages use a clear accent treatment. Maintain contrast in both themes.
- Composer: solid or sufficiently opaque theme surface, visible text-field boundary, readable placeholder and cursor. Send, attach, and voice controls are at least 48dp with content descriptions and pressed, disabled, sending, recording, and error states.
- Use `imePadding()` (or the Scaffold/window-inset strategy the app already uses). Test multiline growth and long messages.
- No floating composer that obscures list content; keep it visually connected to the bottom edge with list clearance.
- Start at the latest message. If the user is reading history, do not force-scroll on new messages; show a "new messages" affordance.
- Preserve the draft and scroll position when leaving and returning.

**Rule:** the dock moves between CalmWeek's main areas; the composer acts within a conversation. They never compete for the same bottom space.

---

## 8. Layout & Hierarchy

Before writing code, answer in plain language: What is the single most important thing? What is the primary action? What is supporting context? What can be removed or moved?

Mix patterns: focal hero for the main task, inline rows for compact info, open sections with headings and dividers, chips and small grouped controls, cards only where a boundary or interaction surface is needed, asymmetry where it helps scanning. Secondary features must not compete visually with the primary task.

- **Home:** next task or session is the focal point. Compact, useful greeting. Quick check-in. Secondary tools as lighter rows.
- **Planner:** dates, time blocks, status. Use a timeline or agenda, not a wall of cards. Distinguish overdue, upcoming, completed, rescheduled with semantics and restrained color.
- **Chat:** readability first (details in section 7.5). Separate AI identity and status from message content. Design loading, streaming, and error states.
- **Insights:** each chart answers a question and states a takeaway. Include time range, units, labels. Consistent color meaning. No decorative charts or meaningless percentages.
- **Wellness / Calm:** slower pacing, softer contrast, step-by-step guidance. Not a gamified dashboard. Gentle motion.

Every data-driven screen defines loading, empty (with a useful next action), error (with retry), and partial-content states.

---

## 9. Motion

Motion must explain state, give feedback, or show spatial change.

| Interaction | Behavior | Duration |
| :-- | :-- | --: |
| Screen change | Fade + 8-16dp vertical slide | 180-280ms |
| Push / back (e.g. open or leave a thread) | Slide from right + fade; reverse on back | 180-280ms |
| Dock hide / show | Fade + short downward slide; reverse on return | 140-220ms |
| Dialog | Fade + scale 0.96 to 1 | 180-220ms |
| Sheet / drawer | Slide from edge; scrim fades | 220-300ms |
| Press, FAB | Scale 0.98 to 1 | 100-140ms |
| Toggle, chip, dock selection, color state | Color/indicator transition | 150-220ms |

- Animate `scaleX/scaleY/alpha/translationY` inside `graphicsLayer`.
- One consistent transition policy via Navigation Compose; shared-element transitions only where they clarify continuity; support predictive back.
- Do not animate the screen and the dock independently in a way that causes a visible jump. Let the system IME animation move the composer; do not animate the dock on thread routes.
- No bouncing static cards, no continuous decorative animation, never move controls under the user's finger.
- Respect system animation settings (`MotionDurationScale`); provide reduced motion.
- Design pressed, focused, selected, disabled, loading, and error states.

---

## 10. Accessibility & Performance

- Contrast: 4.5:1 normal text, 3:1 large text and essential graphics, in both themes. Do not rely on color or glow alone for state. Never put light-on-light or dark-on-dark icons on a custom surface.
- Touch targets about 48dp. Support font scaling. Meaningful `contentDescription` on every icon-only control.
- Gestures (swipe, drag, long-press) always have a visible non-gesture alternative.
- If subtle borders vanish at real brightness, strengthen them rather than adding glow.
- Use `drawWithCache` for brushes; do not create brushes inside `drawBehind`.
- Centralize tokens; no raw colors, radii, or spacing scattered across screens.
- Keep layout, state, and business logic separate. Hoist state, expose immutable UI state and callbacks to reusable components, use stable keys in lazy lists.
- Prefer a standard Compose component over a custom effect when it gives the same clarity.

---

## 11. Quality Checklist

Verify both themes at the same device size with the same content.

**Design**
- [ ] One obvious focal point and a clear primary action (without relying on glow)
- [ ] Not every section is a card; cards differ in size and emphasis
- [ ] Glow limited to meaningful states; glass used selectively
- [ ] Enough negative space; clear type hierarchy; readable metadata
- [ ] One consistent icon family; copy specific to the product
- [ ] Looks good with blur and glow disabled

**Theme and components**
- [ ] No hardcoded `Color.Black` / `Color.White` or dark-only values in components
- [ ] App bar, cards, dock, dialogs, sheets, drawer, menus, snackbars, and fields all change with theme
- [ ] App-bar back, search, and overflow icons are visible in every app-bar state, both themes
- [ ] Status and navigation bar icons match the surface behind them
- [ ] Text and essential icon contrast meets targets in both themes
- [ ] Loading, empty, error, disabled, pressed, and selected states exist in both themes
- [ ] Works with large fonts, narrow screens, landscape, IME, edge-to-edge

**Navigation**
- [ ] Dock appears only on top-level destinations; Chat landing shows it with Chat selected
- [ ] Chat thread hides the dock completely; composer sits above nav and IME insets; no dock-sized gap
- [ ] Back from a thread restores the dock, selection, scroll position, and draft
- [ ] Switching tabs preserves each tab's state and back stack
- [ ] Dock, composer, FAB, and snackbar never overlap each other or system bars
- [ ] Behavior holds in light and dark, gesture and three-button navigation

---

## 12. Agent Workflow and Reporting

1. Inspect the existing screen, navigation, state, theme, tokens, and dependencies before changing anything. Do not invent imports, APIs, or dependency versions.
2. Identify the user goal and primary action.
3. Write a short layout plan (hierarchy and composition).
4. Reuse existing architecture and state handling; do not invent flows to make the UI look complete.
5. Choose the simplest component that supports the task. Prefer native Material 3; consult `components.md` only for the controls the task needs.
6. Implement the smallest coherent set of reusable components. Change only what the task needs; no broad rewrites. If a feature cannot be implemented in the current project, say so and leave a clear integration boundary instead of a decorative mock.
7. Verify in dark and light at the target size (emulator or screenshot), including keyboard and insets where relevant.
8. Run the checklist; fix hierarchy, spacing, readability, and consistency before adding effects.
9. Report briefly: what changed, theme behavior in light and dark, insets/keyboard/navigation checked, previews or tests actually run, and remaining gaps. Never claim emulator checks, screenshots, or tests that were not performed.

**Rule:** a polished screen is not the one with the most effects or the most components. It is the one where the user understands what matters, what to do next, and why the interface feels coherent, in either theme.
