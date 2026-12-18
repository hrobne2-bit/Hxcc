# DESIGN.md — Photoshop Touch (Rebuild)

A high-end mobile image editor for modern Android, built in Rust.
This file is the source of truth for look, feel, and motion. If code and this file disagree, this file wins.

---

## 1. Principles

1. **Canvas first.** The image is the hero. UI is quiet, small, and gets out of the way.
2. **Minimal by default.** One accent, few borders, no decoration. If it does not help the edit, remove it.
3. **Expressive in tiny bits.** Material You Expressive appears only at moments of feedback: a springy press, a shape morph on the active tool, a tinted accent. Never as full-screen decoration.
4. **Always responsive.** UI updates optimistically, animations can be interrupted, nothing blocks a touch.
5. **Precise.** Type, spacing, and alignment are tuned by eye, not just by grid.

---

## 2. Color (OKLCH)

All colors are defined in OKLCH and converted to sRGB / Display P3 at the edge. Never hand-pick hex values.

### Accent (dynamic)
- Android 12+: derive from the wallpaper (Material You). Take the seed hue `H` and chroma, then build the accent from it.
- Fallback seed: `oklch(0.72 0.14 265)` (soft violet-blue).

### Dark theme (default, because editors live in dark)
| Token | Value | Use |
|---|---|---|
| `--bg-canvas` | `oklch(0.16 0.005 H)` | Behind the image, near-neutral so it does not tint perception |
| `--bg-surface` | `oklch(0.20 0.008 H)` | Panels, toolbars |
| `--bg-raised` | `oklch(0.25 0.010 H)` | Sheets, menus |
| `--line` | `oklch(0.32 0.010 H / 0.6)` | Hairline dividers (0.5dp) |
| `--text` | `oklch(0.96 0.004 H)` | Primary text |
| `--text-dim` | `oklch(0.72 0.010 H)` | Secondary text |
| `--accent` | `oklch(0.76 0.15 H)` | Active tool, sliders, focus |
| `--accent-container` | `oklch(0.34 0.07 H)` | Tonal fill behind active tool |
| `--danger` | `oklch(0.70 0.19 25)` | Destructive actions |

### Light theme
Mirror the lightness steps: bg `0.98`, surface `0.95`, raised `1.0`, text `0.20`, accent `0.52 0.17 H`.

### Rules
- Canvas background stays low chroma (under 0.01) so image colors read true.
- Text contrast: 4.5:1 minimum, 3:1 for large text and icons.
- Accent is used on one thing at a time per screen region.

---

## 3. Typography

- **Family:** a clean variable sans (Inter or Geist). Fallback: system sans. Bundle the font; do not depend on the device.
- **Numbers:** `tabular-nums` everywhere values change (sliders, zoom %, layer opacity, coordinates) so digits never jitter.
- **Optical sizing and tracking:**
  - Body: tracking `0`
  - Small labels (11–12sp): tracking `+0.02em`
  - Large titles (24sp+): tracking `-0.02em`
  - ALL CAPS labels: tracking `+0.06em`
- **Kerning:** enabled. Check pairs in titles and the app name by eye.
- **x-height:** pick sizes by x-height, not just point size. Small UI text must stay legible, so never go under 12sp.
- **Leading:**
  - Body: `1.45`
  - UI labels: `1.25`
  - Titles: `1.15`
- **Scale (sp):** 11 / 12 / 14 / 16 / 20 / 28
- **Weights:** 400 body, 500 labels, 600 titles. No more than three.
- **Line length:** 45–70 characters for any paragraph (help text, dialogs).
- **Widows and orphans:** avoid single-word last lines in dialogs and tooltips. Use balanced wrapping where the text engine supports it, otherwise insert non-breaking spaces before the last word.

---

## 4. Layout and Touch

- **Base unit:** 4dp. Spacing scale: 4 / 8 / 12 / 16 / 24 / 32.
- **Touch targets:** 48dp minimum. Visual icon can be 24dp inside a 48dp hit area. Neighboring targets have at least 8dp between them.
- **Safe area:** respect status bar, navigation bar, gesture insets, display cutouts, and the keyboard. The canvas may go edge to edge, controls may not.
- **Thumb zone:** primary tools sit at the bottom. Rare actions go top.
- **Optical centering:** icons and glyphs are centered by visual weight, not bounding box (play triangles, arrows, and chevrons get a small nudge).
- **No layout shift:** reserve space for anything that loads or changes. Panels animate in via transform and opacity, never by pushing content around.
- **Landscape and tablets:** tool panel moves to a side rail, canvas keeps the center.

### Editor layout (portrait)
```
┌──────────────────────────┐
│ top bar: back · title · undo redo · export │
│                                            │
│                CANVAS                      │
│                                            │
│ context strip (tool options, one row)      │
│ tool dock (5 visible, swipe for more)      │
└──────────────────────────┘
```

---

## 5. Icons

- **Library:** Lucide (https://github.com/lucide-icons/lucide).
- Bundle the SVGs at build time. Render as vector paths in Rust. No network calls.
- **Spec:** 24px grid, `1.75` stroke, round caps and joins, 2px minimum internal padding.
- **States:**
  - Idle: stroke only, `--text-dim`
  - Active: `--accent` stroke, sitting on an `--accent-container` shape
- **Do not mix** icon sets. If Lucide lacks an icon, draw a custom one matching its grid and stroke.
- Suggested mapping: `crop`, `move`, `brush`, `eraser`, `type`, `layers`, `wand-sparkles`, `sliders-horizontal`, `pipette`, `undo-2`, `redo-2`, `download`, `eye`, `eye-off`, `lock`, `trash-2`.

---

## 6. Material You Expressive (tiny bits only)

Allowed, and only these:

| Moment | Treatment |
|---|---|
| Active tool in dock | Icon sits on a tonal shape that **morphs** between a circle and a rounded squircle when selected |
| Press feedback | Small spring scale (`0.94`) with slight overshoot on release |
| Primary action (Export) | Pill that stretches slightly on press |
| Sliders | Thumb grows slightly while dragging, with a tiny haptic tick on detents |
| Dynamic color | Accent follows wallpaper |
| Haptics | Light tick on tool change, firmer tick on destructive confirm |

Not allowed: large blobs, decorative gradients, full-screen shape art, colorful backgrounds behind the canvas.

---

## 7. Motion

- **Springs over curves.** Default spring: stiffness `500`, damping ratio `0.8`. Playful spring (expressive moments): damping ratio `0.6`.
- **Durations (when a curve is needed):**
  - Micro: 120ms
  - Standard: 220ms
  - Sheet or panel: 320ms
  - Easing: `cubic-bezier(0.2, 0, 0, 1)` out, `cubic-bezier(0.4, 0, 1, 1)` in
- **Interruptible:** every animation can be cancelled or reversed mid-flight without a jump. New input retargets the current velocity, it does not restart.
- **Origin-aware:** popovers, menus, and sheets scale and fade from the control that opened them. A layer menu grows from the layers button, not from the screen center.
- **Stagger:** lists and tool groups enter with 30ms offsets, capped at 6 items so it never feels slow.
- **Animate only:** `transform` and `opacity` (GPU friendly). Never animate canvas size or layout.
- **Reduced motion:** when the system setting is on, replace springs and morphs with a 100ms fade.
- **Canvas gestures** (pan, pinch, rotate) follow the finger 1:1 with no easing. Add inertia only on release.

---

## 8. Interaction

- **Optimistic updates:** apply the edit to the preview instantly, commit in the background, roll back with a subtle shake and toast only if it fails.
- **Undo is cheap:** every action is undoable. Show undo on destructive toasts instead of confirm dialogs where possible.
- **Affordance:** if it can be dragged, it looks draggable (grabber, handle, or visible track). Disabled items are dimmed at `0.4` and do not respond.
- **Feedback within 100ms** of any touch, even if work takes longer. Heavy operations show a progress state on the canvas edge, not a blocking spinner.
- **Combobox:** used for font, blend mode, brush preset, and export format. Opens as a bottom sheet on phones, with search at the top, current value highlighted, full keyboard and TalkBack support.
- **Sliders:** show a tabular value label while dragging, support tap-to-type the exact number, and a double tap resets to default.
- **Long press** reveals secondary options. It is never the only way to reach something.

---

## 9. Screens

1. **Home:** recent projects grid, one primary action (New / Open). Calm, lots of space.
2. **New project:** presets (Screen, Square, A4, Custom) plus import from gallery or camera.
3. **Editor:** layout from section 4. Tool options appear in the context strip, never in popups that cover the canvas.
4. **Layers sheet:** drag to reorder, opacity and blend per layer, thumbnails lazy-loaded.
5. **Adjustments:** curves, levels, hue/saturation, with live preview and a hold-to-compare button.
6. **Export:** format, quality, size, with an estimated file size that updates live.
7. **Settings:** theme, dynamic color toggle, haptics, reduced motion, canvas background.

---

## 10. Accessibility

- Every icon button has a text label for screen readers.
- Respect system font scale up to 200%. Layouts reflow, nothing clips.
- Never rely on color alone for state. Pair with shape, weight, or icon.
- Focus order follows visual order. Visible focus ring uses `--accent`.

---

## 11. Implementation Notes (Rust)

- Define all tokens in one `theme` module. Components read tokens only, no literals.
- OKLCH to sRGB conversion lives in one tested function. Add a unit test per token for contrast.
- Animations run on a single frame clock with spring solvers that carry velocity, so interruption is free.
- Icons are pre-parsed into path caches at startup.
- Canvas rendering and UI are separate layers. UI never triggers a full canvas re-render.
- Target 60fps minimum, 120fps on capable displays. Budget: UI frame under 4ms.
- Keep the app responsive on mid-range devices first, then scale effects up.

---

## 12. Definition of Done (per screen)

- [ ] Tokens only, no raw colors or sizes
- [ ] Touch targets 48dp or larger
- [ ] Safe areas handled in portrait and landscape
- [ ] No layout shift on load or state change
- [ ] Animations interruptible and reduced-motion safe
- [ ] Tabular numbers on all changing values
- [ ] Contrast checked in light and dark
- [ ] Works with TalkBack

---

# PART 2 — New Features

## 13. Smooth Draw (every brush)

Every brush, including eraser, smudge, clone, and dodge/burn, has a **Smooth** control. It delays and averages input so strokes come out clean instead of jittery.

### Control
- Slider `0–100` in the context strip, tabular value label, double tap resets to `0`. Stored **per brush**, remembered between sessions.
- Quick toggle (icon `spline`) turns smoothing on or off without losing the amount.
- Small **Mode** combobox next to it: `Lazy string`, `Averaged`, `Adaptive`.

### Modes
| Mode | Behavior |
|---|---|
| **Lazy string** | The brush is pulled by a virtual string. It only moves once the finger pulls past the string length. Slider sets length (0 to 120dp). Best for inking and line art |
| **Averaged** | Weighted average of the last N points. Slider sets N (1 to 24). Fast and predictable |
| **Adaptive** | One Euro style filter. Heavy smoothing when moving slowly (kills hand shake), light smoothing when moving fast (keeps sharp turns) |

### Rules
- Raw input is read at the full touch rate and uses coalesced and historical events, so no points are dropped.
- Smoothing runs on the input thread. The stroke is then fitted with Catmull-Rom or Bezier segments before stamping, so curves have no corners.
- Pressure, tilt, and velocity are smoothed with the same filter, with their own lighter amount, so width does not flicker.
- **Catch-up on lift** (toggle, on by default): when the finger lifts, the stroke finishes to the exact last point. No stroke is cut short.
- **Live feedback:** while Lazy string is active, show a thin tether line and a small dot at the real finger position. Fade both out on lift (120ms).
- Latency budget: filtered point to pixel in under 16ms at 60Hz, under 8ms at 120Hz. Use short-range input prediction to hide the lag Lazy string adds.
- Smoothing never changes stroke **shape intent**. A straight pull stays straight.

---

## 14. Keyboard and Mouse (full support)

The app is fully usable with touch only, fully usable with keyboard and mouse only, and any mix of them.

### Input detection
- Physical keyboard, mouse, trackpad, or stylus detected live (Samsung DeX, desktop mode, ChromeOS, Bluetooth peripherals).
- When a keyboard or mouse is detected, offer **PC Mode** once with a toast. Never switch layout without asking. Setting: `PC Mode: Auto / On / Off`.

### Mouse and trackpad
| Input | Action |
|---|---|
| Hover | Brush outline cursor at true size, tool-specific cursor elsewhere |
| Left button | Primary tool action |
| Middle drag, or `Space` + drag | Pan |
| Scroll wheel | Zoom toward the pointer |
| `Shift` + scroll | Pan horizontally |
| `Alt` + scroll | Change brush size |
| `Alt` + right drag | Change brush size and hardness (horizontal and vertical) |
| Right click | Context menu for the current tool or layer, opens from the cursor (origin-aware) |
| Side buttons | Mappable. Defaults: back = undo, forward = redo |
| Trackpad pinch and two-finger scroll | Zoom and pan |
| Stylus barrel button | Mappable. Default: eyedropper |

### Default keybinds (Photoshop-familiar, all remappable)
| Action | Key |
|---|---|
| Move | `V` |
| Brush | `B` |
| Eraser | `E` |
| Crop | `C` |
| Type | `T` |
| Eyedropper | `I` |
| Marquee | `M` |
| Lasso | `L` |
| Magic wand | `W` |
| Smudge | `R` |
| Zoom tool | `Z` |
| Undo / Redo | `Ctrl+Z` / `Ctrl+Shift+Z` |
| Copy / Paste / Cut | `Ctrl+C` / `Ctrl+V` / `Ctrl+X` |
| Duplicate layer | `Ctrl+J` |
| New layer | `Ctrl+Shift+N` |
| Save | `Ctrl+S` |
| Export | `Ctrl+Shift+E` |
| Brush size down / up | `[` / `]` |
| Brush hardness down / up | `Shift+[` / `Shift+]` |
| Smooth amount down / up | `Alt+[` / `Alt+]` |
| Fit to screen | `Ctrl+0` |
| 100% zoom | `Ctrl+1` |
| Swap foreground / background | `X` |
| Reset colors | `D` |
| Toggle UI (focus mode) | `Tab` |
| Open command menu | `Ctrl+K` |
| Open radial menu | hold `Space+Q` or press `` ` `` (mappable) |
| Hold to temporarily switch tool | Hold the tool key, release to return |

### Keybind manager (Settings, Keyboard)
- **Press to record:** select an action, press the keys, done. Supports single keys, modifiers, chords like `Ctrl+Shift+K`, and mouse buttons.
- **Combobox filter** over all actions, grouped by Tools, Edit, View, Layers, Text, Brush, Library.
- **Conflict detection:** if a key is taken, show who has it and offer Swap, Replace, or Cancel. Never silently overwrite.
- **Presets:** `Default`, `Photoshop-like`, `Minimal`, `Left-handed`. Custom presets save to the library (section 17).
- **Import and export** as a small JSON file.
- **Reset** per action, per group, or all, each with undo.
- Every tooltip, menu item, and button shows its current shortcut in a tabular, dim label.
- Keys stay correct on non-US layouts: map by logical key for letters, by physical position for brackets and numbers, and let the user choose.
- Never capture system keys. Text fields always get typing priority.

---

## 15. PC Compact Menu (radial)

In PC Mode the touch UI shrinks into a small, exclusive menu. The canvas gets almost the whole window.

### Collapse behavior
1. Tool dock, context strip, and side panels **shrink down** into one small circular **Core** button (smooth, 320ms, origin-aware, each panel collapsing toward the Core).
2. The Core floats at the bottom center by default. Drag it anywhere. It snaps to screen edges and respects safe areas.
3. Panels that are still needed (layers, properties) dock as slim, collapsible side rails, hidden until hovered or pinned.

### Open animation (the "pop and rotate")
Inspired by the Material 3 Expressive radial split demo, scaled down and quieter.

- **Trigger:** click the Core, press the radial key, or hold the radial key for a press-and-release flick.
- **Core:** pops up with a short spring (damping `0.6`), then **splits** into satellite pieces.
- **Satellites:** start tucked inside the Core at `0.15` scale and `-45deg` rotation. They fly out along an arc to their slot while **rotating to 0deg** and scaling to `1`, with a spring overshoot.
- **Stagger:** 25ms between satellites, clockwise from the top.
- **Shockwave:** one thin ring expands from the Core (`scale 1` to `2`, fade out, 450ms). Once per open, never looping.
- **Close:** satellites merge back into the Core, reverse rotation (`+45deg`), faster than open (240ms), then the Core settles.
- **Interruptible:** opening and closing can be reversed mid-animation. The pieces retarget from their current position and velocity.
- **Idle:** the Core has only a very slow, very subtle breathing (scale `1.00` to `1.02`, 3.4s). No floating satellites while idle. Off when reduced motion is on.

### Scaled sizes (smaller than the demo)
| Part | Demo | Here |
|---|---|---|
| Core | 136px | 56dp |
| Satellite | 66px | 40dp visual, 48dp touch and click target |
| Orbit radius | 155px | 72dp |
| Satellite shape | 30% squircle | same squircle token |

Orbit radius grows to 88dp when there are more than 6 satellites. Maximum 8 per ring. More groups go to a second ring (inner = tools, outer = actions), or into sub-radials.

### Content
- **Main ring (default):** Tools, Brush, Layers, Adjust, Text, Library, Browser, Export.
- Hovering or keyboard-focusing a satellite shows its label and key hint beside it.
- Selecting a satellite either activates it, or opens a **sub-radial** that rotates in from that satellite. Back rotates out.
- The active tool's satellite uses the accent tonal fill and morphs to a circle, the same rule as the touch dock.
- **Keyboard:** each satellite shows its key hint. Arrow keys or a number key picks a slot, `Enter` confirms, `Esc` closes. Keys also work when the menu is closed.
- **Mouse:** move toward a satellite and release (flick) to select without precise aiming. Selection uses angle, not distance.

### Pointer-position variant
Right click opens the same radial **at the cursor**, with context-aware satellites (selection tools, layer actions, text actions). Origin is the cursor.

### Rules
- Only `transform` and `opacity` animate.
- Open animation never delays input: a key pressed during the open is handled immediately.
- Reduced motion: no rotation or spring, 100ms fade to a simple ring layout.

---

## 16. Custom Fonts and Font Library Manager

### Adding fonts
- Import `.ttf`, `.otf`, `.woff2`, plus **variable fonts** (axes shown as sliders: weight, width, slant, optical size).
- Sources: file picker, drag and drop (PC Mode), share-to-app from other apps, folder import, and the built-in browser (section 18).
- Fonts are **copied into app storage** so they never disappear when the source moves.
- Validate on import: check the file parses, read name, family, style, glyph coverage, license flags. Reject broken files with a clear message.
- Show a **preview line** on import so the user sees it before confirming.

### Font Library Manager (Library, Fonts)
- List and grid views, each row showing the font name rendered **in its own face**.
- **Search** and **filter** (combobox): All, Favorites, Imported, Built-in, Serif, Sans, Mono, Script, Display, Variable.
- **Collections:** user-made groups ("Poster", "Handwriting", "Client A"). A font can be in several collections.
- **Favorites** pin to the top of the text tool's font picker.
- **Per font:** preview with custom sample text, glyph map, language coverage, styles, file size, source, date added, license note.
- **Actions:** rename, favorite, add to collection, export, share, delete (with undo toast).
- **Missing fonts:** when opening a project that uses a font that is not installed, show a banner with Replace, Find (search the library and browser), or Keep fallback. Never silently substitute.
- **Embedding option:** projects can embed the fonts they use, so they open the same on any device. Warn if a font license may not allow it.
- **Performance:** load glyph previews lazily, cache as tiny bitmaps, no layout shift while loading.
- The text tool's font picker is a **combobox**: type to search, shows favorites first, live preview on hover or focus.
- **Safety:** parse fonts in a sandboxed Rust module. A bad file must never crash the app.

---

## 17. Saved Libraries (everything reusable)

One consistent system saves things for later. Every component has its own library tab, and all of them work the same way.

### Libraries
| Library | What it holds |
|---|---|
| Brushes | Brush presets, including their Smooth setting |
| Colors | Swatches, palettes, gradients |
| Fonts | See section 16 |
| Layer styles | Shadows, strokes, glows, blend setups |
| Adjustments | Curves, levels, filter presets |
| Text styles | Font, size, tracking, leading, color combos |
| Shapes and stamps | Custom shapes, patterns, textures |
| Selections | Saved selection masks |
| Keybinds | Custom keybind presets |
| Workspaces | Panel layouts, theme, PC Mode menu layout |
| Assets | Images downloaded or imported (including from the browser) |
| Projects | Recents and favorites |

### Behavior (same everywhere)
- **Save to library** is one tap or key (`Ctrl+Shift+L`) from wherever you are: save the current brush, color, style, and so on.
- Items have a **name, thumbnail, tags, and date**, with search and a tag filter.
- **Favorites**, **recents**, and **collections** work the same in every library.
- **Drag or tap to apply.** Long press or right click for rename, duplicate, move, delete.
- **Import and export** any library or item as a single `.ptlib` file (a zip with JSON and assets). Sharing a brush pack is one file.
- **Optimistic saving:** the item appears in the library instantly, writes happen in the background.
- **Undo** on delete. Deleted items stay recoverable for 30 days in a Trash view.
- **Backup and restore** all libraries from Settings.
- Storage is local first. Cloud sync is optional and off by default.
- Libraries are versioned, so old files still open after updates.

---

## 18. Built-in Browser (download and import)

An in-app browser for finding reference images, textures, fonts, and assets without leaving the editor.

### Layout
- Opens as a **sheet** (phones) or a **side panel / window** (PC Mode). Never covers the canvas by default.
- Top bar: back, forward, reload, **address and search field** (combobox with history and suggestions), tabs, menu.
- Bottom (touch) or side (PC): **Import tray**, a small strip of images the user collected this session.
- Respect safe areas. Address bar hides on scroll down and returns on scroll up.

### Direct image download and import
- **Long press** (touch) or **right click** (PC) on an image shows: `Import to canvas`, `Import as new layer`, `Save to Assets library`, `Download`, `Copy image`, `Open image only`.
- **Image picker mode:** a toggle highlights every downloadable image on the page. Tap to add to the Import tray, then import many at once.
- **Drag and drop** (PC Mode) from the page straight onto the canvas.
- Always fetch the **highest resolution** available (original, not the thumbnail), and show the resolution and file size before import.
- Supported: JPEG, PNG, WebP, AVIF, GIF (first frame or frames as layers), SVG (rasterize at chosen size).
- **Fonts:** when a page offers a font file, the same menu offers `Add to Font Library`.
- Imported images keep their **source URL and date** in the Assets library.
- Downloads show progress on the tray item, never block the browser, and can be cancelled.
- **Optimistic import:** a placeholder layer appears at once and fills in when the image arrives.

### Safety and privacy
- Only `http` and `https` are allowed. No `file`, `intent`, or custom schemes from web pages.
- The web view is **sandboxed** with no access to project files or app storage.
- Downloads happen only after a user action. No background or silent downloads.
- Show a **license reminder** the first time an image is imported ("Check usage rights before publishing"). Do not assume anything is free to use.
- **Private tabs** option: no history or cookies kept.
- Settings: clear history and cache, block pop-ups, default search engine, desktop site toggle.
- Limit size and type of downloads. Verify file content type, not just extension, before decoding.

### Rust notes
- Use the platform web view through the Android bridge. Do not build a custom engine.
- Decode all imported images on a worker thread, downscale preview first, full resolution on demand.

---

## 19. Updated Screens and Done Checklist

### Added screens
8. **Library** (tabs from section 17)
9. **Font Library Manager**
10. **Keybind Manager**
11. **Browser** (sheet or panel)
12. **PC Mode radial menu** (overlay, not a screen)

### Added to the Definition of Done
- [ ] Every brush exposes the Smooth control and keeps its value
- [ ] Every action reachable by touch is reachable by keyboard
- [ ] Every shortcut shown in its tooltip and remappable
- [ ] PC Mode menu works with mouse, keyboard, and touch
- [ ] Radial menu is interruptible and reduced-motion safe
- [ ] Every component has a library tab and save action
- [ ] Imported fonts and downloaded images are validated before use

---

## 20. Context-Aware Settings Button

### The button
- Icon: Lucide `settings` (gear), 24dp icon in a 48dp target, **far top right corner of every screen, sheet, and panel**. Always the same spot, so muscle memory works.
- Respects the top safe area and the cutout. In RTL layouts it stays top **end**.
- Tooltip and accessibility label always name the target: "Brush settings", "Layers settings", "All settings".
- Shows its shortcut in the tooltip (default `Ctrl+,`, remappable).
- In PC Mode it stays visible even when the rest of the UI is collapsed. Only Focus Mode (`Tab`) hides it.

### What it opens
The app checks **what is currently open** and opens the settings for that.

| Where the user is | Opens |
|---|---|
| Home | **Full settings** (main page) |
| Main editor (canvas) | **Full settings** (main page) |
| Brush options / brush picker | Brush settings (smoothing defaults, pressure curve, cursor style) |
| Layers panel | Layer settings (thumbnail size, default blend, naming, auto-select) |
| Adjustments | Adjustment settings (preview quality, compare behavior) |
| Text tool | Text settings (default font, tracking, leading, hyphenation) |
| Font Library Manager | Font settings (import folder, preview text, license warnings) |
| Library (any tab) | Library settings (sort, thumbnails, trash retention, backup) |
| Keybind Manager | Keyboard and mouse settings |
| Browser | Browser settings (search engine, history, pop-ups, desktop site) |
| Export | Export defaults (format, quality, metadata) |
| PC radial menu open | Radial menu settings (slots, size, triggers) |

### Behavior
- Opens as a **sheet** on phones and a **side panel** in PC Mode, growing from the button (origin-aware, 320ms, interruptible).
- The panel-specific sheet always has a **"All settings"** link at the bottom. It jumps to the matching section of the main page, scrolled into view and briefly highlighted.
- The main settings page also has a link back: "Back to Brush settings".
- Changes apply **instantly** (optimistic) with no Save button. Every setting has undo on the toast.
- Closing the settings returns the user to exactly where they were, with the canvas state and zoom untouched.
- If nothing relevant is open (unknown screen), fall back to full settings. The button never does nothing.
- Nested sheets: the button always targets the **top-most** open thing.

---

## 21. Main Settings Page (everything)

Every configurable thing in the app lives here. If it can be changed, it is in this page. Panel settings (section 20) are shortcuts into these same sections, never separate copies.

### Layout
- **Phone:** one searchable list of sections, each opening a sub page.
- **PC Mode and tablets:** two panes. Sections on the left, content on the right.
- **Search at the top** (combobox style): searches setting names, descriptions, and keywords ("jitter" finds Smooth draw). Results jump to the setting and highlight it.
- Each setting shows its name, a short helper line, the control, and a **reset to default** that appears only when changed.
- A **Modified** filter shows only settings the user changed.
- Settings can be exported, imported, and saved as a **Settings profile** in the library (section 17).
- Sliders show tabular values and support tap-to-type.

### Sections
| Section | Contents |
|---|---|
| **General** | Language, units, startup screen, auto-save interval, recent project count, confirm-on-close |
| **Appearance** | Theme (Dark, Light, System), dynamic color on or off, seed color picker (OKLCH), canvas background, UI scale, text size, density |
| **Motion and Haptics** | Reduced motion, animation intensity, expressive moments on or off, haptic strength, sound |
| **Canvas** | Default size and DPI, color space, grid, rulers, guides, snapping, transparency checkerboard, zoom limits, rotate canvas |
| **Brushes** | Default Smooth mode and amount, pressure curve, tilt, cursor style, stroke prediction, catch-up on lift |
| **Touch and Stylus** | Gestures (pinch, two-finger undo, three-finger menu), palm rejection, stylus buttons, pressure calibration, hand preference |
| **Keyboard and Mouse** | Keybind Manager (full), mouse button mapping, scroll behavior, wheel zoom direction, cursor options, presets, import and export |
| **PC Mode** | Auto, On, Off, radial menu trigger and slots, radial size, Core position, side rails, hover behavior |
| **Layers** | Thumbnail size, default blend mode, naming pattern, auto-select layer, group behavior |
| **Text and Fonts** | Default font, tracking, leading, hyphenation, Font Library Manager, import folder, embed fonts in projects |
| **Libraries** | Storage per library, thumbnail quality, sort, trash retention, backup and restore, sync (optional) |
| **Browser** | Search engine, home page, history, cookies, pop-ups, desktop site, download folder, license reminder |
| **Import and Export** | Default format, quality, metadata, color profile, file naming, max import size, GIF handling |
| **Performance** | Preview quality, undo steps, cache size, GPU acceleration, background processing, battery saver behavior |
| **Storage** | Project folder, cache, clear temp files, storage used per feature |
| **Accessibility** | Font scale, contrast boost, color-blind friendly states, screen reader hints, large touch targets |
| **Privacy** | Private browser tabs, analytics (off by default), crash reports (ask), clear history and data |
| **Backup and Reset** | Backup all settings and libraries, restore, reset section, reset everything (confirmation with undo window) |
| **About** | Version, licenses (including Lucide), changelog, help, send feedback |

### Rules
- **Single source of truth:** one settings store in Rust, read by every screen. Panel settings sheets render a **subset view** of it, so a change in one place appears everywhere at once.
- Every setting has a stable ID, default, type, range, and search keywords defined in one schema file. UI is generated from the schema, so new settings never get forgotten.
- Settings are versioned. Old settings files migrate on update, never reset.
- Dangerous actions (reset all, clear data) are visually separated, use the `--danger` token, and always offer undo or a short grace period.
- Everything in this page is reachable by keyboard and screen reader.

### Added to the Definition of Done
- [ ] Settings button sits in the top end corner on every screen
- [ ] Button opens the settings that match what is currently open
- [ ] Home and main editor open the full settings
- [ ] Every setting exists in the schema and appears in the main page
- [ ] Panel settings and main settings stay in sync
- [ ] Settings search finds every setting by name and keyword
