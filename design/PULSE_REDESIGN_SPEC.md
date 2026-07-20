# Pulse — Visual Redesign Spec ("Analog Heat")

Handoff for implementing the redesign against the existing Jetpack Compose + Material3 codebase.
**Scope: UI only.** Touch only Composable UI code, `Color.kt`, `Type.kt`, `Shape.kt`, `Theme.kt`, `GradientArt.kt`. Do NOT modify ViewModels, state flows, navigation, playback engine, or haptic engine.

---

## 1. Design intent (read first)

The old UI was stock Material3. The new identity is **"Analog Heat"**: a warm, near-black, grainy, glass-layered instrument — Apple-Music-level softness with an analog-hardware soul. Three pillars:

1. **Warmth over neutrality.** Every "black" and "white" is warm-tinted (red-brown undertone). Ember orange replaces violet as the emotional primary — heat = vibration = feeling.
2. **Glass over cards.** Floating translucent surfaces (blur + saturation boost) layered over content, instead of opaque cards in a column. Content scrolls *under* chrome.
3. **The beat is visible.** Anything currently pulsing haptically also pulses visually at the same tempo (breathing covers, equalizer dots, radiating rings). What you see = what you feel, 1:1.

Major departures & why:
- **Violet→ember primary:** violet read "generic tech app"; ember reads heat/tactility and gives procedural covers a signature warmth on the home screen.
- **Bottom nav → morphing island:** a single floating glass pill containing nav + the playing track (as a cover chip with a progress ring). It's the app's "instrument panel" and its most distinctive silhouette. No separate MiniPlayer bar.
- **Player is full-bleed:** the cover gradient fills the whole screen and *breathes with the haptic pulse* — the screen itself performs the concept.

---

## 2. Color tokens (Material3 roles)

Seeds: **ember #FF8A5C** (primary), **rose #D14D72** (secondary), **amber #E8B04B** (tertiary), warm-black base #141010, warm-cream #F5EDE6.

### Dark scheme (primary target)

| Role | Hex |
|---|---|
| primary | #FF8A5C |
| onPrimary | #3A1508 |
| primaryContainer | #5C2812 |
| onPrimaryContainer | #FFD9C2 |
| secondary | #D14D72 |
| onSecondary | #3C0A1C |
| secondaryContainer | #5E1A33 |
| onSecondaryContainer | #FFD3DF |
| tertiary | #E8B04B |
| onTertiary | #3B2705 |
| tertiaryContainer | #574012 |
| onTertiaryContainer | #FFE5B0 |
| error | #FF6E5E |
| onError | #400A05 |
| errorContainer | #5F1710 |
| onErrorContainer | #FFD6CF |
| background | #141010 |
| onBackground | #F5EDE6 |
| surface | #141010 |
| onSurface | #F5EDE6 |
| surfaceVariant | #2A201E |
| onSurfaceVariant | #C9BAB3 |
| outline | #8F7F78 |
| outlineVariant | #3B2F2C |
| inverseSurface | #F5EDE6 |
| inverseOnSurface | #2A201E |
| inversePrimary | #A34A26 |
| scrim | #000000 |
| surfaceContainerLowest | #0E0B0B |
| surfaceContainerLow | #1A1514 |
| surfaceContainer | #1E1817 |
| surfaceContainerHigh | #28211F |
| surfaceContainerHighest | #332A28 |

### Light scheme (faithful inversion — same personality)

| Role | Hex |
|---|---|
| primary | #A34A26 |
| onPrimary | #FFFFFF |
| primaryContainer | #FFDBCA |
| onPrimaryContainer | #380D00 |
| secondary | #A13056 |
| onSecondary | #FFFFFF |
| secondaryContainer | #FFD9E1 |
| onSecondaryContainer | #3F0019 |
| tertiary | #7A5817 |
| onTertiary | #FFFFFF |
| tertiaryContainer | #FFDEA6 |
| onTertiaryContainer | #271900 |
| error | #B3271E |
| onError | #FFFFFF |
| errorContainer | #FFDAD5 |
| onErrorContainer | #410001 |
| background | #FBF3ED |
| onBackground | #211A17 |
| surface | #FBF3ED |
| onSurface | #211A17 |
| surfaceVariant | #F0DFD8 |
| onSurfaceVariant | #52443F |
| outline | #85736C |
| outlineVariant | #D7C2BA |
| inverseSurface | #372F2C |
| inverseOnSurface | #FCEEE7 |
| inversePrimary | #FF8A5C |
| scrim | #000000 |
| surfaceContainerLowest | #FFFFFF |
| surfaceContainerLow | #F5EDE6 |
| surfaceContainer | #EFE7E0 |
| surfaceContainerHigh | #EAE1DA |
| surfaceContainerHighest | #E4DBD4 |

**Usage rules**
- `primary` (ember) is reserved for: haptic-related UI (status pill, eq bars, intensity fill), active nav state, live progress. Not for generic buttons.
- Big CTAs ("Continue", "Choose folder") are **onBackground-filled pills** (cream on dark, warm-black on light) — not primary-filled. This keeps ember meaning "haptics/live".
- Glass surfaces (island, status pill): dark = `#2A201E` at 55–60% alpha + blur ~28dp + saturation 1.4 (use `RenderEffect` blur or fallback to `surfaceContainerHigh` at 92% alpha on API<31); light = white at 65% alpha + same blur.
- Max 2 background colors per screen: `background` + one glass layer. Never stack opaque cards on cards (Settings cards sit directly on background).

---

## 3. Typography

Two Google variable fonts into `res/font/`:
- **Bricolage Grotesque** (`bricolage_grotesque_variable.ttf`) — display/headline only. Warm, characterful.
- **Instrument Sans** (`instrument_sans_variable.ttf`) — everything else. Clean, SF-adjacent.
- Optional third for technical readouts (ms values, counts, "02 · THE PULSE" eyebrows): **IBM Plex Mono** Medium. If you want to skip a third font, use Instrument Sans with `letterSpacing = 0.14em` + all-caps instead.

Type scale (sp / weight / line-height sp):

| Style | Font | Size | Weight | LH | Use |
|---|---|---|---|---|---|
| displayLarge | Bricolage | 38 | 700, ls −0.02em | 40 | Player song title |
| displayMedium | Bricolage | 36 | 700, ls −0.02em | 38 | Onboarding headline |
| headlineLarge | Bricolage | 34 | 700, ls −0.02em | 36 | Screen titles (Library, Up Next, Controls) |
| headlineSmall | Bricolage | 17 | 600 | 22 | Empty-state titles |
| titleMedium | Instrument | 15–16 | 600 | 20 | Row titles, card titles |
| bodyLarge | Instrument | 15.5 | 400 | 24 | Onboarding body |
| bodyMedium | Instrument | 12.5–13 | 400 | 18 | Secondary text, empty-state body |
| labelLarge | Instrument | 13.5 | 600 | 18 | Buttons, chips |
| labelMedium | Instrument | 12.5 | 500 | 16 | Status pill text |
| labelSmall | Mono | 10.5–11 | 500, ls 0.14–0.22em, CAPS | 14 | Eyebrows, counts, ms readouts |

Artist/secondary text = `onSurface` at 55–60% alpha, not `onSurfaceVariant` gray (keeps warmth).

---

## 4. Shape scale

| Token | Radius | Use |
|---|---|---|
| extraSmall | 6dp | inline chips inside mono readouts |
| small | 12dp | cover thumbnails (44–52dp rows) |
| medium | 16dp | grid cover art, list highlight cards |
| large | 20dp | Settings control cards |
| extraLarge | 26dp | large glass sheets |
| full | CircleShape | island, pills, chips, buttons, sliders, orb |

Signature: **pill-heavy**. Anything interactive and standalone (buttons, chips, nav, sliders, search field) is fully rounded. Rectangular radii are reserved for content (covers, cards).

---

## 5. Spacing scale

4dp base grid: **4, 8, 12, 16, 20, 24, 32, 48**.
- Screen horizontal padding: 24dp
- Grid gutter: 16dp; grid cover → title gap: 9dp (round to 8)
- List row vertical padding: 12dp; row cover → text gap: 12dp
- Screen title top offset below status bar: 26dp
- Island bottom margin: 20dp above nav-bar inset; content bottom padding: 130dp (clears island + scrim)
- All touch targets ≥ 48dp (island tabs are 54×46dp visual inside a ≥48dp hit box — expand hit area, keep visual).

---

## 6. Motion & springs

Use `spring()` everywhere over tween, except color/alpha (tween 250ms, `FastOutSlowIn`). One system:

| Transition | Spec |
|---|---|
| Tab change (island) | icon scale 1→1.15→1, spring(stiffness=500, damping ratio≈0.8) + `HapticFeedbackType.SegmentTick`/light tick |
| Island → full Player expand | shared-bounds morph, spring(260, 0.75) — deliberately loose/fluid; deeper haptic thud on start |
| Player swipe-down dismiss | sheet follows finger 1:1 (existing NestedScrollConnection); release: spring(300, 0.8) to settle or dismiss; background bloom desaturates as offset grows |
| Status pill state change | crossfade text 250ms + pill width animates spring(400, 0.85) |
| Queue reorder | dragged row: scale 1.03 + elevation shadow, others displace with spring(400, 0.9); tick on every displacement |
| List/grid entrance | staggered 25ms/item, fade + 12dp slide-up, spring(300, 0.9) |
| Empty-state / screen crossfade | fade 250ms |
| Cover "breathe" (beat pulse) | scale 1→1.045→1 per beat, duration = beat interval, `EaseInOutSine`; drive from the same tick source as the haptic engine |

---

## 7. Procedural cover art (`GradientArt.kt` evolution)

Keep: deterministic hash from song ID; color pairs only from neighboring hues on the wheel **teal → violet → magenta → coral → amber → teal**.

New recipe (3 layers, all derivable in a Brush/Canvas draw):
1. **Duotone linear gradient**, angle hashed to 120–160°, between the two neighboring wheel hues.
2. **Radial light**: white radial gradient at 20–28% alpha, center hashed to one of ~6 positions (corners/edges, never dead center), radius ≈ 0.55× size. Gives each cover a unique "light source".
3. **Grain**: horizontal 1px scanline pattern (or noise shader on API 33+) at 10–12% alpha, `Overlay` blend. Static, not animated.

Hue values on the wheel (anchor stops, pick pair by hash): teal #00D3B4, blue #4B6AB8, violet #8A4BB8, magenta #C94B9E, pink #FF6F91, rose #D14D72, coral #FF8A5C, amber #E8B04B.

In the Player, the same two hues feed the full-bleed background: radial gradient (hue A center-top 32%, hue B mid, `background` at 78%+), blurred/oversized, + grain layer + top/bottom scrims (see §8 Player).

---

## 8. Per-screen specs

### 8.1 Onboarding (3-page carousel)
- Background: `background` + a faint radial ember glow (primary at 22% alpha, center 50%/38%, fading by 60%).
- Top-right "Skip" text button (labelLarge, 50% alpha).
- Hero (each page): a **pulsing orb** — 190dp circle, radial gradient primary→secondary, grain overlay, glow shadow (primary 45%); two concentric 1px rings (primary at 25%/40% alpha) expanding on the pulse. Page 1: orb pulses slowly/ambient ("your music"). Page 2: orb pulses at a musical tempo — *fire real haptic ticks in sync* so the user literally feels the pitch. Page 3: orb locks to a steady confident beat.
- Copy block below hero: mono eyebrow (`02 · THE PULSE`, primary), displayMedium headline, bodyLarge at 65% alpha. Headlines: 1 "Music you can hold." / 2 "Your phone beats with the bass." / 3 "Every song, felt."
- Pager: 6dp dots, active stretches to 20dp pill (primary), spring(400,0.85).
- CTA: full-width 56dp cream pill ("Continue" → last page "Get started"); "Get started" triggers the audio-permission prompt. Subtle primary-tinted shadow under CTA.

### 8.2 Library (home)
- No top app bar. headlineLarge "Library" at top-left, 40dp circular glass search button top-right (icon only) → navigates to Search.
- Sort chips row under title: pill chips "All / Recent / A–Z". Selected = cream fill + warm-black text; unselected = onSurface 8% fill, 70% alpha text. Chip change animates with a sliding selection, spring(400,0.85).
- 2-column grid: square covers (shape medium 16dp) with the §7 art, titleMedium song title (9dp below), bodyMedium artist at 55% alpha.
- Grid scrolls **under** a bottom scrim (transparent → background 90% over the last 130dp) and the island floats above it.
- **Empty states** (centered in content area, crossfade 250ms between them):
  - *No folder yet:* 64dp dashed-ring circle (primary 50% dash) with ♪; headlineSmall "Nothing to feel yet"; bodyMedium explainer; cream pill CTA "Choose folder" (single line, `white-space` nowrap equivalent).
  - *Scanning:* 4 equalizer bars (primary, 5×26dp, staggered bounce ~0.8s); "Listening through your library…"; live mono counter "147 SONGS FOUND" (primary) that ticks up with real scan progress.
  - *Folder empty:* muted ◌ glyph; "This folder is silent"; bodyMedium "No audio files in the folder you picked."; primary-text button "Pick a different folder".

### 8.3 Search
- Full-width pill search field (56dp): onSurface 8% fill, 12% outline hairline, ⌕ prefix, ember cursor. Auto-focus on entry.
- Results: mono count eyebrow ("2 MATCHES"), then list rows — 52dp cover (small shape), titleMedium with the **matched substring tinted primary**, bodyMedium meta (artist · duration), chevron 40% alpha. 1px 7%-alpha dividers between rows, none before first.
- Live filter as typed — rows animate in/out with the standard stagger.
- No-results: ⌕ glyph 45% alpha, headlineSmall `No matches for "query"`, bodyMedium hint "Try a shorter word — search covers titles and artists."
- Island stays docked (search field sits above keyboard when open; island hides while keyboard is up).

### 8.4 Player (hero)
- **Full-bleed background** = song's two wheel hues as an oversized radial gradient (see §7), + grain overlay (20% alpha, Overlay blend), + scrims: top `background` 50%→transparent over 22%, bottom transparent→`background` from 40% to 100%. The whole background layer **breathes with the haptic pulse** (scale 1→1.045, per §6).
- Top: 38×5dp grab handle (onBackground 40%), centered.
- Song identity, centered, starting ~45% down: displayLarge title (soft black text-shadow for contrast), artist 16.5sp at 75% alpha.
- **Haptic status pill** (the signature — see §9) 18dp below the artist.
- Bottom stack (24dp side padding): thick **thumbless seek bar** — 7dp track, full round, onBackground 22% track / 95% fill; grows to 10dp while touched (spring 500,0.8); elapsed + negative remaining below (labelMedium 55%).
- Transport: ⏮ 27sp — play/pause 42sp (glyph only, no container, soft shadow) — ⏭ 27sp, 48dp+ hit boxes, gap 48dp. Play/pause does the Apple-style scale-bounce (0.85→1, spring 500, 0.7) on toggle.
- **Haptic intensity slider**: same thumbless style, fill = cream→primary gradient, ◦/◉ end icons, mono caption "HAPTIC INTENSITY" centered below. Live-previews while dragging.
- **Swipe-down dismiss:** keep the existing NestedScrollConnection wiring. Visual behavior: sheet translates 1:1 with the finger; corner radius animates 0→26dp as it shrinks; background bloom desaturates and dims with offset; past 25% offset release dismisses (spring 300, 0.8) down into the island (shared-element: full cover → 46dp cover chip). Under-scroll at the top of the content hands off to the dismiss gesture exactly as it does today.

### 8.5 Island (replaces bottom nav + MiniPlayer)
- One floating glass pill, centered, 20dp above the nav inset. Glass per §2.
- Leading **cover chip** (only when a song is loaded): 46dp — outer conic-gradient ring = playback progress (primary on onSurface 18%), inset 3dp circular mini-cover (song's gradient), play/pause glyph centered. The chip **breathes with the beat** while playing. Tap = play/pause; **drag up** = morph into full Player; long-press = quick peek (title/artist toast).
- Hairline vertical divider (onSurface 14%) between chip and tabs.
- 4 tabs (Library ▦ / Search ⌕ / Queue ☰ / Settings ⚙): 54×46dp visual, ≥48dp hit. Active = primary 20% pill fill + `onPrimaryContainer` icon; inactive = onSurface 55%. Tab switch per §6 + tick.
- On song change while browsing: a transient label ("Slow Burn — Velvet Static") slides out of the chip, holds 2s, collapses (spring 300, 0.85).
- No song loaded → chip and divider absent; island is just the tab row (width morphs with spring 300, 0.85).
- **Why:** replaces two stacked bars with one instrument-panel object; maximum content space; accepted tradeoff: no persistent title/artist while browsing (mitigated by the transient label + long-press peek).

### 8.6 Queue ("Up Next")
- headlineLarge "Up Next".
- **Now-playing row** (not draggable, pinned first): 18dp-radius card, primaryContainer-tinted glass (primary 10% fill, primary 35% hairline, faint primary glow shadow), 50dp breathing cover, title/artist, trailing 3-bar live equalizer (primary) beating at the real tempo.
- Mono eyebrow "QUEUED · n".
- Queued rows: 44dp cover (small), titleMedium/bodyMedium, trailing ≡ drag handle (35% alpha, that's the drag hit area). 7%-alpha dividers. Reorder per §6 with ticks.
- Swipe-away to remove (row slides + fades, others close the gap with spring).
- Empty state: "Nothing queued" headlineSmall + bodyMedium "The beat goes where you point it." + text button "Browse Library".

### 8.7 Settings ("Controls")
- headlineLarge "Controls". Cards: 20dp radius, `surfaceContainer` (#1E1817 dark), 8%-alpha hairline, 18dp inner padding, 14dp between cards. A control surface, not a list.
- **Haptic intensity card:** title + live mono value ("72%", primary) on one line; caption "Pulses under your thumb while you drag"; **fader**: 44dp-tall tick-mark track (repeating 2dp ticks, onSurface 10%), filled portion = primary ticks, 14×54dp cream thumb bar (rounded 5dp). Fires real haptic pulses at the set intensity while dragging.
- **Beat timing trim card:** title + mono value ("−18 MS", primary); caption "Nudge if the buzz lands early or late"; centered-zero slider: 3dp track, center notch mark, 20dp round cream thumb; mono scale labels "EARLY −50 / 0 / LATE +50". Detent + tick at 0.
- **Appearance card:** segmented pill control Dark / Light / System — container onSurface 6% pill, selected segment = cream fill + warm-black text, selection slides with spring(400, 0.85).
- **Music folder row-card:** title + trailing mono path "/Music ›". Opens folder picker.

### 8.8 Light mode notes
- Same layouts; glass = white 65% + blur; covers/art unchanged (they're self-colored); Player full-bleed unchanged (it derives from cover hues, stays immersive — only scrims flip to light `background`).
- Cream CTAs invert to warm-black pills with white text.
- Grain stays but at ~7% alpha (daylight legibility).

---

## 9. Haptic status state machine (the signature)

One component: the **status pill** (Player) + synced behaviors elsewhere. Glass pill, labelMedium text, leading 3-bar mini equalizer (2.5×12dp bars). All transitions crossfade 250ms + width spring(400, 0.85).

| State | Pill | Equalizer bars | Full-bleed background | Cover chip (island) |
|---|---|---|---|---|
| **Idle** (no song / paused) | hidden | — | static, desaturated ~40%, dimmed | static |
| **Analyzing** ("Finding the beat…") | fades in, text 75% alpha, bars onSurface-colored | slow gentle wave (~1.4s loop), *not* beat-synced | slow ambient drift (hue rotate ±4°, 8s loop), no pulse | slow ambient shimmer |
| **Refining** ("Haptics on · refining timing") | text `onPrimaryContainer` (#FFD9C2), bars primary | bounce **driven by the actual haptic ticks** — speeds/strengthens exactly as the estimated pulses escalate | breathes on each real tick; scale amplitude grows 1.02→1.045 as confidence rises; saturation ramps 0.85→1.05 | breathes with the same ticks |
| **Locked** ("Locked to the beat") | flashes: fill blooms primary 30% for 400ms + one strong haptic hit; after 2.5s collapses to just the animated bars (no text) | snap hard on every beat, full primary | full amplitude + saturation, snaps exactly on beat | ring does one 360° sweep glint, then beats on-beat |

Rules: every visual pulse in Refining/Locked must come from the **same tick callback that drives the actuator** — never a decorative timer. Escalation is continuous (drive amplitude/saturation from the engine's confidence value if exposed, else interpolate over the refine duration). The Locked flash is the payoff moment: visual bloom + strongest haptic land on the same frame.

---

## 10. Implementation order (suggested)

1. `Color.kt` / `Type.kt` / `Shape.kt` / `Theme.kt` + fonts → whole app re-tints.
2. `GradientArt.kt` (§7) → covers upgrade everywhere at once.
3. Island (§8.5) — replaces bottom bar + MiniPlayer.
4. Player (§8.4 + §9).
5. Library + Search + Queue + Settings.
6. Onboarding.
7. Light-scheme pass + polish (springs, ticks).

Visual reference mockups: see `design/` PNGs (exported from the approved design canvas — turn 4, options 4a–4g).
