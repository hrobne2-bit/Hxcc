# `Pscc_recreation` — Complete Blueprint of PS Touch (`air.com.adobe.pstouchphone` v9.9.9)

> **Source & Scope**: Statically reverse-engineered from `air-com-adobe-pstouchphone-9009009-64424318-594290f62c123faa76c62f99b14268d4.apk` using **REA** (`inspect_artifact`, `project_android_application_graph`, `extract_artifact`, `inspect_elf_dependencies`, `inspect_native_exports`) and direct inspection of extracted SWF/ABC bytecode (`assets/TTPixel.swf`), DEX classes (`classes.dex`, `classes2.dex`), 47 `.fs` / 2 `.vsh` shaders, 25 `.cabmod` UI modules, XML configs, and UTF-16LE string tables (`application.zstrings`). All server, login, internet, and Adobe-service subsystems are intentionally excluded.

---

## 1. Architecture & Runtime Stack

The app is a 3-tier hybrid mobile image editor:

1. **Application & UI Layer (ActionScript 3 / Adobe AIR — `assets/TTPixel.swf`)**
   - SWF v19 (`8,005,262` bytes uncompressed, `6,659,906` bytes `CWS` zlib-compressed; `20,737` ABC strings, `6,879` `com.adobe.ttpixel` / `com.adobe.cab` / `TT*` multinames).
   - Configured in `assets/META-INF/AIR/application.xml` with `<id>com.adobe.pstouchphone</id>`, `<versionNumber>9.9.9</versionNumber>`, `<renderMode>direct</renderMode>`, `<fullScreen>true</fullScreen>`, `<autoOrients>false</autoOrients>` (programmatic rotation via `TTOrientationLock`).
   - Built on an internal declarative UI/MVC framework (`com.adobe.cab.*`) + app modules (`com.adobe.ttpixel.*`), using **Stage3D / Molehill** (`CABCanvas3D`, `TTMolehillHandler`, `AGALMiniAssembler`) for GPU viewport compositing and **25 XML UI modules** (`assets/resource/application/components/*.cabmod`).

2. **Native Extension Bridge (Java / Android — `classes.dex`, `classes2.dex`)**
   - AIR Native Extension (`com.adobe.ttpixel.extension.TTPixelExtension`, `assets/META-INF/AIR/extensions/com.adobe.ttpixel.extension/META-INF/ANE/extension.xml`).
   - Exposes `ExtensionContext` classes to AS3: `TTGL`, `TTQuickSelection`, `TTAM`, `TTSS`, `TTImpExp`, `TTCamera`, `TTCameraUI`, `TTCameraRoll`, `TTBigDataExtension`, `TTNEUtils`, `TTActivityUI`, and `TTPressureProvider*`.

3. **Native Image, CV & GPU Engine (C/C++ ARMv7-A — `lib/armeabi-v7a/libTTPixelExtensionAndroid.so`)**
   - `2,322,840` bytes, `2,845` exported symbols (`122` JNI `Java_com_adobe_ttpixel_extension_*` functions + C/C++ exports).
   - Dynamically linked against `libEGL.so`, `libGLESv2.so`, `libjnigraphics.so`, `libandroid.so`, `libz.so`, `libstdc++.so`, `libm.so`, `liblog.so`, `libc.so`, `libdl.so`.
   - Embeds **OpenGL ES 2.0** offscreen filter pipeline (`ECGL*`), **OpenCV** (`cv*`, `icv*` — `cvRemap`, `cvSolve`, `cvSVD`, `cvKMeans2`, `icvWarpPerspective_32f_C1R_p`, `icvBGR2Lab_8u_C3R_p`, `icvRGB2HLS_32f_C3R_p`, `icvDFTInitAlloc_R_64f_p`), **libjpeg-turbo** (`ttpixel_jpeg_*`, `ttpixel_jsimd_*`), **libpng** (`ttpixel_png_*`), **LZ4** (`LZ4_uncompress*`, `ECLz4*`), **Alpha Matting** (`ECAM*`), **Scribble Segmentation** (`ECSS*`), and **Quick Selection** (`QuickSelectTool`).

---

## 2. Document, Layer, Selection & Tiled "BigData" Engine

### 2.1 Core Document & Layer Classes (`com.adobe.ttpixel.editor.app`)
- **`TTModel` / `TTModelImpex` / `TTPackage`**: Top-level document state (`iWidth`, `iHeight`, `iWorkingRect`, `iBigMode`, `iBigPreviewMode`, `iBigPreviewScale`, `iDirty`, `iUndoManager`, `iUseUndoFileCache`, `undoGroup`).
- **`TTLayerManager`**: Manages ordered layer stack, active layer, quick mask mode (`Enter/Exit Quick Mask Mode`), creation, duplication, deletion, reordering, and merging (`Merge Down`, `Merge Visible`, `Flatten`).
- **`TTLayer`**:
  - Fields: `cLayerID`, `iName`, `iVisible`, `iAlpha` (opacity), `iBlendMode`, `iQuickMask`, `iThumbnailBitmapData`, `iDisBitmapData` (display cache), `iBigData` (`TTLayerBigData`), `iCacheFile`, `isBigMode`.
  - **9 Blend Modes**: `Normal`, `Darken`, `Multiply`, `Lighten`, `Screen`, `Linear Dodge (Add)`, `Overlay`, `Difference`, `Subtract`.
- **`TTSelection`**:
  - Fields: `iSelectionData`, `iRect`, `iPreviewBitmapData`, `iEmpty`, `iSelectionState`, `cInvertAlphaArray`.
  - Marching-ants boundary rendering via `TTCheckerDisplayHandler` (`iAlphaArray`, `iEdgeFilter`, `iEdgeMap`, `cCheckerBitmap`).

### 2.2 Tiled & Disk-Backed Pixel Storage (`TTBigData` / `TTLayerBigData` / `TiledImageGraph`)
Designed to edit multi-megapixel images (up to 12 MP `4000 x 3000` in `TTPrefSettins`) within mobile RAM limits:
- **Dirty-Rect & Tile Tracking**: `TTLayerBigData` tracks `iDirty`, `iLockCount`, `iSwapRect`, `updateFromBitmapData`; `TTBigData` tracks `iDirtyRect`, `iTempFile`, `iCompressedTempFile`. Native side uses `ImageGraph` and `TiledImageGraph`.
- **Native Offload & Compression**:
  - `ECUtils` (`bitmapFileCreateEmpty`, `bitmapFileCreateFromBitmapData`, `bitmapFileRead`, `bitmapFileWrite`, `bitmapFileResample`, `moveBitmapDataEx`, `getScaledPixelsEx`, `uncompressBitmapDataEx`).
  - **LZ4 / RLE / ZLib**: `ECLz4Compress`, `ECLz4Uncompress`, `ECCompressBitmapRLE`, `ECAsyncLz4Exporter`, `ECAsyncZLibExporter` compress inactive tiles/temp files to disk and decompress on demand.
  - **Premultiplied Alpha**: `ECPreMultiplyAlpha`, `ECUnPreMultiplyAlpha`, `ECTablePreMultiply`, `ECTableUnPreMultiply`, `ECAlphaBlend`.
  - **Memory Preflight & Auto-Recovery**: `ECBitmapPreflight` (`FnGetMemoryStatsEx`, `SystemMemoryInfo`) checks available memory before large operations; `TTAutoRecovery` / `TTAutoRecoveryInfo` persists crash-recovery state locally.

---

## 3. Native GPU & Computer Vision Engines (`libTTPixelExtensionAndroid.so`)

### 3.1 OpenGL ES 2.0 Offscreen Filter Pipeline (`ECGL`)
- **Context & Surfaces**: Creates offscreen `EGLContext` + `EGLSurface` (`eglCreatePbufferSurface`) via `ECGLCreateContext` / `ECGLDestroyContext`.
- **Command Sequence Execution**: `TTGLCommandSequence` serializes draw/filter commands into a `ByteArray` and executes them asynchronously in native code (`ECGLAsyncExecuteSequence`, `ECGLAsyncJoin`, `ECGLAsyncInterrupt`, `ECGLAsyncReadPixels`, `ECGLExecuteSequence`).
- **Shaders & Uniforms**: `ECGLShaderCreateEx`, `ECGLProgramCreate`, `ECGLTexturePrepare`, `ECGLTextureUploadData`, `ECGLApplyFilter`, `ECGLSetParamInt/Multi`, `ECGLSetParamFloat/Multi/Matrix`, `ECGLSetVertexAttribDataFloat/Range`.

### 3.2 Native Selection & Matting Algorithms
1. **Quick Selection (`QuickSelectTool`)**:
   - Graph-cut segmentation using `atg::mincut_adjlist_graph<float>`, `IndexedTiles`, and worker `Thread`.
   - Exposed via `TTPixelExtensionContextQuickSelection`: `createQuickSelectTool`, `disposeQuickSelectTool`, `brushHit`, `brushHits`, `qsBrushHits`, `mouseUp`, `setMask`, `setMaskWithARGB`, `getMask`, `switchMode`, `reset`.
   - `TTQuickSelectionTool` runs on a resampled working buffer (`iResampleFactor`, `iResampleImageSize`) and maps the resulting mask back to full resolution (`convert2RealImage`).
2. **Scribble Selection / Extract (`ECScribbleSegment` / `geoSeg`)**:
   - Geodesic segmentation using `geoSeg::GeodesicSegmenter`, `geoSeg::GaussianMixtureModel`, `geoSeg::CKMeanCluster`, `geoSeg::UntidyPQ`, and `CDistanceTransform2D`.
   - Async worker (`ECSSWorker`): `ECSSInit`, `ECSSRun`, `ECSSGetProgress`, `ECSSGetResult`, `ECSSRelease`.
3. **Refine Edge / Alpha Matting (`ECAlphaMatting` / `TTRefineEdgeProcessor`)**:
   - Multi-scale alpha matting via `MultiScaleMatting`, `CMatteSolver`, `implicitMatrix`, `fastSegment`.
   - Async worker (`ECAMWorker`): `ECAMInit`, `ECAMRun`, `ECAMGetProgress`, `ECAMGetResult`, `ECAMRelease`.

---

## 4. Front-End User Journey & UI/UX Mechanics

### 4.1 Project Gallery & Settings (`TTGallery`)
1. **Gallery Grid**: Folder-based local project browser (`CABLocalFileSystem`) with `New Folder`, `Duplicate`, `Move`, `Rename`, `Delete` (`ttgalleryfileactionviewcontroller`).
2. **New Project From (`ttgallerynewprojectpanelmodule`)**:
   - **Blank Document** (`ttgallerynewdocumentpanelmodule`): Custom `Width` & `Height`.
   - **Photo Library**: Device gallery (`TTCameraRoll` or native Android photo browser).
   - **Camera**: Live camera (`cameramodule.cabmod` with zoom slider, capture, retake, keep).
   - **Clipboard**: Creates document from `TTClipboardAndroid`.
3. **Settings (`ttgallerysettingslistpanelmodule` / `ttgallerysettingsdetailpanelmodule`)**:
   - **Image Import**: `Maximum Import Resolution` (3 MP `2048x1536` through 12 MP `4000x3000`), `Always use native photo browser`.
   - **General**: `Auto Recovery` (Enable), `Reset Screen Tips` (coachmarks), `Presentation Mode` (touch feedback on external display).
   - **Stylus**: `Third Party Pressure Sensitive Stylus` (Jaja, Pogo, JotTouch), `Pressure Strength`, `Drawing Smoothness`.

### 4.2 Editor Workspace Layout (`TTModel`, `TTEditorView`, `tutorialidmap.xml`)
- **Top Bar (`toolbarView`)**:
  - **Left**: `Organizer/Back` (`galleryButton` — prompts `Save` / `Save a Copy` / `Don't Save`), `Undo` (`undoButton`), `Redo` (`redoButton`), **Edit Menu** (`actionListPanel`: Cut, Copy, Copy Merged, Paste, Clear), **Selection Menu** (`editSelectionListPanel`: Select All, Deselect, Select Pixels, Invert, Feather, Transform/Resize Selection, Refine Edge).
  - **Center**: **Adjustments Menu** (`adjustmentListPanel`), **Effects Menu** (`fxListPanel`), **Wrench / More Menu** (`otherListPanel`).
  - **Right**: `Export / Share` (`exportButton` — local save to Gallery JPEG/PNG, Print, etc.).
- **Left Bar (`leftBar`)**:
  - **Tool Wheel (`toolWheel`)**: Active tool icon; **tap or hold/drag** opens the tool picker grouping related tools.
  - **Contextual Tool Settings (`toolSettingsView`)**: Dynamically displays the active tool's buttons/sliders/checkboxes.
  - **Touch Cursor Toggle (`touchCursorButton` / `CABTouchCursor`)**: Toggles an on-screen offset precision reticle (`cTouchCursorOffset`, `cTouchCursorRadius`) so the user's finger doesn't block the stroke point.
- **Right Bar (`rightBar`)**:
  - **Layer Drawer (`layerView` / `TTLayerView`)**: Vertical layer thumbnails with visibility toggles. **Tap** selects active layer; **long-press & drag** (`TRACK_MOVE` / `TRACK_SORT`) reorders layers; **swipe** (`TTSwipeView` / `TTTableControlSelectorSwipeLeft`) reveals quick row actions.
  - **Add Layer (`+`) (`addLayerPanel`)**: `Empty Layer`, `Duplicate Layer`, `Layer from Selection`, `Photo Layer`.
  - **Layer Properties (`modifyLayerPanel` / `ttlayerinfopanelmodule`)**: `Opacity` slider, `Blend Mode` popup (9 modes), `Merge Down`, `Merge Visible`, `Flatten`, `Delete Layer`, `Match Color`.
  - **3D Z-Layer View (`accelerometerButton` / `iZLayerMode`)**: Explodes the layer stack into 3D (`drawZLayers`), rotatable via **pinch/drag** (`TRACK_MODE_ZLAYER`, `TRACK_MODE_ZLAYERPINCH`) or **device tilt** (`iZLayerAccelerometer`, `iZLayerAngleX/Y`), with `closeZLayerButton`.
- **Panel Collapse & Full-Screen**: Individual bars collapse/expand (`hideToolbarButton`, `hideLeftBarButton`, `hideRightBarButton`), or `hideAllPanels` / `showAllPanels` toggles pure full-screen canvas.

### 4.3 Canvas Gestures & Inputs
- **Two-finger pinch**: Zoom (`MIN_ZOOM`–`MAX_ZOOM`, `TRACK_MODE_PANZOOM`) and pan; `TRACK_MODE_RESETZOOM` snaps to fit-screen.
- **One-finger drag**: Executes active tool (`TRACK_MODE_TOOL`) or active processor (`TRACK_MODE_PROCESSOR`).
- **Numeric Keypad (`numberkeyboardmodule.cabmod`)**: Tapping any numeric field opens a custom floating keypad (`0–9`, `.`, `-`, `DEL`, `C`, `Close`).
- **Color Picker (`colordialog.cabmod`)**: HSB/RGB color wheel (`colorPickView`), gradient view, RGB/HSB/Alpha sliders, and 12 swatches (`colorswatches.xml`).
- **Localization**: 10 languages in `CABConfig.xml` (`en`, `de`, `es`, `fr`, `it`, `ja`, `pt`, `ru`, `zh`, `zh-TW`) via UTF-16LE `application.zstrings`.

---

## 5. Every Tool in Detail (`com.adobe.ttpixel.editor.tool`)

### 5.1 Selection Tools
All selection tools share **Mode** (`Replace` / `+ Add` / `- Subtract`) and a **Modify** shortcut (`Feather`, `Invert`, `Refine Edge`, etc.).

1. **Marquee Selection (`TTMarqueeSelectionTool`)**: Drag rectangular selection. Settings: `Type` (`Rectangle` / `Circle`), `Radius` (corner rounding), `+`/`-` Mode, `Modify`.
2. **Circle / Elliptical Selection (`TTShapeSelectionTool`)**: Drag elliptical selection. Settings: `Anti-alias`, `Feather`, `+`/`-` Mode, `Modify`.
3. **Lasso Selection (`TTLassoSelectionTool`)**: Freehand drag boundary (`iPoints`), auto-closes on release. Settings: `Type` (`Lasso` / `Polygon`), `+`/`-` Mode, `Modify`.
4. **Polygon Selection (`TTPolyLassoSelectionTool`)**: Tap to place straight-line vertices (`iPoints`, `iLastClick`); tap start or double-tap to close.
5. **Magic Wand (`TTMagicWandTool`)**: Tap pixel to select similar colors. Settings: `Tolerance` (`0–MAX_TOLERANCE`), `Contiguous` checkbox, `Anti-alias`, `+`/`-` Mode, `Modify`.
6. **Brush Selection (`TTBrushSelectionTool`)**: Paint directly onto selection mask. Settings: `Brush` (Size, Hardness), `All Layers`, `Edge Aware` (snaps to `iEdgeBitmap`), `+`/`-` Mode, `Modify`.
7. **Quick Selection (`TTQuickSelectionTool`)**: Paint strokes over an object; native **Graph-Cut** (`QuickSelectTool`) auto-expands to object boundaries. Settings: `Brush` (Size), `All Layers`, `+`/`-` Mode, `Modify`.
8. **Scribble Selection / Extract (`TTScribbleSelectionTool`)**: Dedicated extraction mode with **Keep** (`TYPE_LIKE`) and **Remove** (`TYPE_DONTLIKE`) brushes; runs native **Geodesic Segmentation** (`ECScribbleSegment`) asynchronously for iterative refinement.

### 5.2 Paint, Retouch & Effect Tools
- **Brush Engine (`TTBrush`, `TTBrushPanelModule`, `TTBrushFlowView`, `brushshapes.xml`)**:
  - **Parameters**: `Size`, `Hardness`, `Opacity`, `Flow`, **26 parametric vector brush shapes** (`<nhpath pathPoints="..." minSteps="..." jitter="..."/>`).
  - **Stylus Pressure (`TTPressureProviderManager`)**: Supports **Jaja**, **Pogo**, and **JotTouch** styluses, mapping pressure to `Controls Size` and `Controls Opacity`.
9. **Paint (`TTPaintTool`)**: Freehand brush painting. Settings: `Brush`, `Color` (`paintColorField`), `Edge Aware` (`TTEdgeBrushTool`).
10. **Effects Paint (`TTEffectPaintTool`)**: Paints a chosen filter/effect locally (`iEffectSourceBitmap`). Settings: `Brush`, `Effect Chooser`, `Effect Settings`, `Edge Aware`.
11. **Spray (`TTTool`)**: Scatters particles/stamps along stroke. Settings: `Brush`, `Color`.
12. **Eraser (`TTBrushTool`)**: Erases pixels to transparency. Settings: `Brush`.
13. **Clone Stamp (`TTCloneTool`)**: Copies pixels from a sampled source reticle (`iOffset`, `iOffsetSetMode`). Settings: `Brush`, `Source` button.
14. **Healing Brush (`TTHealingTool`)**: Blends sampled texture seamlessly with destination lighting/color. Settings: `Brush`, `Source` button.
15. **Blur (`TTBlurTool`)**: Softens pixels under stroke (`iBlur`, `MAX_BLUR`). Settings: `Brush`, `Blur` strength.
16. **Smudge (`TTSmudgeTool`)**: Pushes/smears pixels along drag vector (`iTrackVector`, `iDisplaceMap`). Settings: `Brush`, `Strength`.

---

## 6. Adjustments, Effects & Wrench Menu Operations

### 6.1 Filter UI (`controlbarfiltermodule.cabmod`)
- Replaces toolbars with a **Live GPU Preview** (`ttimagepreviewview`) + **Bottom Control Bar** (`ttcontrolbarview`) + `Apply` (checkmark) / `Cancel` (X).
- Sliders with `snapToZero="true"` snap to `0`. Filters with spatial coordinates (`Lighting`, `Lens Flare`, `Gradient`, `Transform`, `Crop`, `Warp`, `Straighten`) show draggable on-canvas handles.

### 6.2 Adjustments (`adjustmentListPanel` — 12 Items)
1. **Black & White** (`TTBasicColorProcessor`): Luminance grayscale.
2. **Brightness / Contrast** (`contrastbrightness.fs`): `Brightness` (`-100..100`, def `0`), `Contrast` (`-100..100`, def `0`).
3. **Shadows / Highlights** (`tonecurve.fs`): `Darks`, `Shadows`, `Lights`, `Highlights` (each `-100..100`, def `0`).
4. **Invert** (`TTBasicColorProcessor`): Inverts RGB (`1.0 - rgb`).
5. **Saturation** (`saturation.fs`): `Saturation` (`-100..100`, def `0`).
6. **Temperature** (`temperature.fs`): `Temperature` (`-100..100`, def `0`).
7. **Color Balance** (`colorbalance.fs`): `Red`, `Green`, `Blue` (each `-100..100`, def `0`).
8. **Levels** (`levelsmodule.cabmod` / `TTLevelsProcessor`): Interactive histogram (`ttlevelview`), Input/Output Black/Mid/White handles, RGB/R/G/B channel buttons, `Reset`.
9. **Auto Fix** (`autofix.fs` + `aquire.fs` / `TTAutoFixProcessor`): Acquires histogram stats and auto-stretches luminance/saturation (`Amount`, `MinLum`, `CenterLum`, `MaxLum`, `MaxSat`).
10. **Replace Color** (`replacecolor.fs`): `Sample` color, `Replace` color+alpha, `Threshold` (`1..100`, def `25`), `Amount` (`0..100`, def `100`).
11. **Reduce Noise** (`median.fs`): `Intensity` (`0..100`, def `100`).
12. **Curves** (`curvesmodule.cabmod` / `TTCurvesProcessor`): Interactive spline (`ttcolorgradationsview`, `NHCurve`), RGB/R/G/B channel buttons, `Delete Knob`, `Reset`.

### 6.3 Effects (`fxListPanel` — 4 Tabs + Additional Shaders)
- **Basic**:
  - **Gaussian Blur** (`TTImageProcessor`): Isotropic blur.
  - **Drop Shadow** (`dropshadowmodule` / `TTDropShadowGlowBevelProcessor`): `Angle`, `Distance`, `Blur`, `Intensity`, `Color`.
  - **Directional Blur** (`directblur.fs`): `Angle` (`0..360°`), `Size` (`0..100`).
  - **Glow** (`glowmodule` / `TTDropShadowGlowBevelProcessor`): `Blur`, `Intensity`, `Color`.
  - **Tint** (`tint.fs` / `colorize.fs`): `Intensity` (`0..100`, def `100`), `Color`, `Luminosity` (`0..100`, def `100`).
  - **Sharpen** (`sharpen.fs`): `Sharpen` (`0..100`, def `70`).
  - **Bevel** (`TTDropShadowGlowBevelProcessor`): 3D beveled edge.
  - **Edges** (`edgesmodule` / `TTEdgeProcessor`): `Threshold`, `Width`, `Edge Color`, `Back Color`.
  - **Dodge/Burn** (`dodgeBurn.fs`): `Intensity` (`-100..100`, def `25`).
  - **Soft Light** (`softlight.fs`): `Intensity` (`0..100`, def `75`).
  - **Soft Skin** (`softskin.fs`): `Threshold` (`0..100`, def `40`), `Intensity` (`0..100`, def `75`).
- **Stylize**:
  - **Multi Gradient Map** (`multigradientmap.fs`): `Gamma` (`-100..100`, def `0`), `Color 1–4`.
  - **Glass** (`glass.fs`): `Amount` (`0..300`, def `20`), `Scale` (`0.25..4.0`, def `1.0`) using procedural noise.
  - **Halftone Pattern** (`halftone.fs`): `Color 1`, `Color 2`, `Size` (`5..50`, def `15`), `Angle` (`0..360°`, def `20°`).
  - **Posterize Color** (`posterize.fs`): `Colors` (`1..32`, def `6`).
  - **Threshold** (`threshold.fs` / `thresholdAGAL.fs`): `Threshold` (`0..100`, def `50`), `Smoothness` (`0..100`, def `0`), `Fore Color`, `Back Color`.
  - **Old Photocopy** (`oldphotocopy.fs`): `Threshold` (`0..100`, def `50`), `Fore Color`, `Back Color` + `scratchesMap`.
  - **Ripple** (`ripple.fs`): `Amplitude` (`1..100`, def `45`), `Frequency` (`1..100`, def `12`).
  - **Stamp Pattern** (`stamp.fs`): `Scale` (`25..400`, def `200`), `Angle` (`0..360°`, def `20°`), `Fore Color`, `Back Color`.
  - **Scratches** (`scratches.fs`): `Intensity` (`0..100`, def `50`), `Softness` (`0..100`, def `60`), `Angle` (`0..360°`), `Scale` (`25..150`, def `100`), `Color`.
  - **Acrylic Paint** (`TTOilPaintProcessor` / `acrylicmodule`): `Density`, `Jitter`, `Length`, `Scale`, `Size`.
  - **Water Color** (`aquarell.fs`): `Water` (`0..100`, def `50`) + `aquarellMap`.
- **Artistic**:
  - **Graphic Pen** (`graphicpen.fs`): `Angle` (`0..360°`, def `45°`), `Size` (`1..20`, def `15`), `Stroke`, `Back`.
  - **Chalk & Charcoal** (`charcoal.fs`): `Chalk` (`0..100`, def `90`), `Charcoal` (`0..100`, def `90`), `Dark Color`, `Light Color` + `charcoalMap`.
  - **Pencil** (`pencil.fs`): `Threshold` (`0..100`, def `50`), `Scale` (`0.5..1.5`, def `1.0`), `Stroke`, `Back` + `blur` + `charcoalMap`.
  - **Comic** (`comic.fs`): `Colors` (`1..30`, def `5`), `Intensity` (`1..20`, def `12`), `Edges` (`0..100`, def `40`).
- **Photo**:
  - **Old Sepia** (`oldsepia.fs`): `Intensity` (`0..100`, def `100`), `Saturation` (`0..100`, def `50`) + `dirtMap` vignette.
  - **TV Monitor** (`monitor.fs`): `Intensity` (`0..100`, def `70`) + scanlines + `blur`.
  - **Sleepy Hollow** (`sleepyhollow.fs`): `Intensity` (`0..100`, def `100`) — YIQ shift + `blur` + vignette.
  - **Grainy Night** (`grainynight.fs`): `Intensity` (`0..100`, def `50`), `Brightness` (`0..100`, def `50`) + `dirtMap`.
  - **Sunny Afternoon** (`sunnyAfternoon.fs`): `Intensity` (`0..100`, def `75`) — warm matrix + `blur` + vignette.
  - **Moonlight** (`moonlight.fs`): `Intensity` (`0..100`, def `76`) — cool YIQ shift + `blur`.
  - **HDR Look** (`hdrlook.fs`): `Intensity` (`0..100`, def `75`) — local contrast boost via `blur` diff.
  - **Lighting** (`lighting.fs`): 3D normal-map spotlight (`Intensity` `0..200` def `100`, `Specularity` `1..100` def `10`, `Color`, `Bump` `-100..100` def `50`, draggable light/target handles).

### 6.4 Wrench / `&` Menu (`otherListPanel` + `Others Menu:`)
- **Crop** (`cropmodule.cabmod` / `TTCropProcessor`): Interactive frame + `X`/`Y`/`W`/`H`, `Lock Aspect Ratio`, `Snap`, `Extended View`, `Undo`/`Redo`.
- **Transform** (`transformmodule.cabmod` / `TTTransformProcessor`): Move, Scale, Rotate, Skew, `Flip-X`, `Flip-Y`, `Lock Aspect Ratio`, `Snap`, **Pixel Nudge** (`toggleNudging` N/S/E/W 1-px arrows), `X`/`Y`/`W`/`H`, `Straighten`.
- **Warp** (`ttwarpmodule.cabmod` / `TTWarpProcessor`): Freeform mesh distortion + `Undo`/`Redo`.
- **Rotate / Image Size** (`ttrotateimagepanelmodule`, `ttresizedocumentpanelmodule`): `90° CW`, `90° CCW`, `180°`, Flip H/V; Resize `Width` & `Height`.
- **Fill & Stroke** (`fillscreenpanelmodule.cabmod`): Solid color fill or selection stroke.
- **Add Text** (`TTTextProcessor`): Text input, Font (`BansheeStd`, `MyriadPro` variants), Bold/Italic, Color, drag/scale on canvas.
- **Add Gradient / Add Fade** (`gradientmodule.cabmod` / `TTGradientProcessor`): Interactive color/opacity gradient editor with swatches, stops, and on-canvas angle/endpoint handles.
- **Camera Fill** (`cameramodule.cabmod` / `TTCameraProcessor`): Live camera feed directly into layer/selection with zoom slider.
- **Lens Flare** (`lensflaremodule` / `TTLensFlareProcessor`): `Intensity`, `Scale`, `Type`, draggable flare position.
- **Render** (`rendermodule.cabmod` / `TTRenderProcessor`): Procedural renders (`Color Drops` / `TTDropsProcessor`, `Collage` / `TTCollageProcessor`).

---

## 7. Text Engine & Local File Formats

- **Text Engine (`com.adobe.ttpixel.editor.text`)**: Custom **CFF / OpenType / Type2 Charstring VM** (`TTCFFCharstringVM`, `TTCFFUtils`, `TTFontManager`, `TTPath`, `TTCurve`) supporting Type2 operators (`rmoveto`, `rlineto`, `rrcurveto`, `hhcurveto`, `hvcurveto`, `vhcurveto`, `vvcurveto`, `hflex`, `flex`, `callsubr`, `callgsubr`, `hintmask`), rendering bundled `.funswf` fonts (`BansheeStd`, `MyriadPro`, `MyriadProBld`, `MyriadProObl`, `MyriadProBldObl`).
- **Converters (`com.adobe.ttpixel.convert`)**:
  - **PSD (`TTConverterPSD`)**: Layered `.psd` read/write with RLE/PackBits row compression (`compressPixelRow`, `writeLayer`, `writeLayerData`, `writeMergedData`, `writeResourceBlock`).
  - **Packed Project (`TTConverterPackedModel`)**: Internal project format (`iDocXML` + compressed layer pixel blocks + thumbnails).
  - **JPEG / PNG (`TTConverterJPEG`, `TTConverterPNG`, `TTImpExp`, `TTExif`)**: Async native encoding via `libjpeg-turbo` (`startEncodeJPEG`) and `libpng` (`startEncodePNG`) with EXIF preservation (`ECExifWriter`).
