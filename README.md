# Font Helper Plugin

<!-- Plugin description -->
**Compose FontFamily generator for Android Studio and IntelliJ.**

Font Helper generates Kotlin `FontFamily` code and automatically copies font files into the correct module paths for Android Compose and Compose Multiplatform projects.

**Key features:**

- Drag & drop font import (`.ttf`, `.otf`)
- ZIP import with automatic weight/style matching and conflict resolution
- Google Fonts import flow (Beta)
- Save favorite font configurations and reuse them across projects
- Open free font sites and manage custom website links
- Import TTF, OTF, and ZIP fonts directly from HTTP(S) URLs
- Package name auto-detection with one-click generation
- Setup/Fonts tab layout to reduce long scrolling in the tool window
- Automatic module list refresh after Gradle sync completion

**Resources:**

- [GitHub Repository](https://github.com/jmseb3/Android_Font_Helper_Plugin) – Source code & documentation
<!-- Plugin description end -->

## Install

Search **Font Helper** in JetBrains Marketplace, or install from:
- [Plugin page](https://plugins.jetbrains.com/plugin/21596)

## Open Tool Window

Open **FontHelper (FF)** from the IDE tool window bar. Use **Setup** to choose a module and preview the Kotlin output path. Switch to **Fonts** to import and assign font files.

![FontHelper 3.0.0 Setup showing the selected module, class name, package, and output path](./screenshot/01_1_tool_main_setup.png)

Wide tool windows show Normal and Italic side by side. Narrow tool windows show each style in a separate tab. **Generate** stays in the bottom action bar.

![FontHelper 3.0.0 Fonts in a wide tool window with Normal and Italic columns](./screenshot/01_2_tool_main_fonts.png)

![FontHelper 3.0.0 Fonts in a narrow tool window with Normal and Italic tabs](./screenshot/01_3_tool_main_fonts_narrow.png)

## Quick Start

1. Select **Module**.
2. Enter **Font Class Name**.
3. Confirm/adjust **Package Name**.
  Package name is auto-detected from module sources/manifest and can be refreshed with **Auto Detect** next to the package field.
4. Add font files.
5. Click **Generate** in the fixed bottom action bar. The bar explains missing or invalid input and reports generation success or failure.

## Add Font Files

- Drag & drop into the dashed drop area.
- Drag & drop directly into each field.
- Use the folder button in each field.
- Select **Add Fonts** to import a ZIP, use Google Fonts (**Beta**), download a direct URL, or browse font websites.
- Font fields show file names; hover to see the entire source path. Narrow tool windows show Normal and Italic tabs with registered file counts.

![Add Fonts menu with ZIP, Google Fonts, direct download, and website options](./screenshot/04_add_fonts_menu.png)

### Keyword-Based Matching

When importing multiple files, Font Helper maps files to weight/style by filename keywords (case-insensitive).

Customize matching rules in:
- `Settings > Tools > Font Helper Settings`

![settings](./screenshot/03_setting.png)

| Font Weight | Normal Keyword  | Italic Keyword       |
|---|---|---|
| Thin | `-thin` | `-thinitalic` |
| ExtraLight | `-extralight` | `-extralightitalic` |
| Light | `-light` | `-lightitalic` |
| Regular | `-regular` | `-italic` |
| Medium | `-medium` | `-mediumitalic` |
| SemiBold | `-semibold` | `-semibolditalic` |
| Bold | `-bold` | `-bolditalic` |
| ExtraBold | `-extrabold` | `-extrabolditalic` |
| Black | `-black` | `-blackitalic` |

If multiple files match the same slot, use **Prev** and **Next** in the conflict dialog to choose one file per slot.

## Google Fonts

Select **Add Fonts > Google Fonts (Beta)** and choose a family. Font Helper loads the available variants, then downloads the selected files. Metadata is cached temporarily and downloaded font files are reused until you select **Clear Download Cache**.

## Favorite Fonts

After importing fonts and entering a Font Class Name, select **Save Favorite** in the Fonts tab’s more-actions menu. Font Helper saves a copy of the assigned font files and their weight/style configuration for Google Fonts, ZIP archives, local files, and direct URL imports.

Open **Favorites** in any project and select **Apply** to restore the saved class name and font assignments. If the current class name or assignments are populated, confirm **Replace** first. The current module and package settings are used when generating files. Favorites remain available after clearing the download cache or deleting the original font files. Use **Delete** in the Favorites dialog to remove a saved configuration.

## Font Websites

Select **Add Fonts > Browse Font Websites** in the Fonts tab to open Google Fonts, Noonnu, or Font Squirrel in your browser. Use **Add Website** to save a custom website name and HTTP or HTTPS URL. Custom links are shared across projects and can be edited or deleted from the dialog.

### Download from a URL

Select **Add Fonts > Download from URL**, paste a direct HTTP(S) link to a TTF, OTF, or ZIP file, and select **Download**. The same download field is available in the websites dialog.

![Download Font from URL dialog with a field for a direct TTF, OTF, or ZIP link](./screenshot/04_download_from_url.png)

Font Helper checks the file signature and uses the same filename matching and conflict resolution as ZIP import. A single font without a matching filename keyword is mapped to Regular. Direct downloads are limited to 100 MB, and extracted font data from downloaded ZIP archives is limited to 256 MB.

## Shared Font Storage

Font Helper uses `<IDE config directory>/fonthelper-cache` across projects in the same IDE configuration. On macOS, the config directory is normally under `~/Library/Application Support/Google/AndroidStudio<version>` for Android Studio.

- `favorites/`: persistent font copies grouped by favorite ID. Favorite metadata remains in `FontMatchSettings.xml`.
- `downloads/`: Google Fonts downloads, ZIP extracts, direct URL imports, and working copies of applied favorites. **Clear Download Cache**, in the more-actions menu, asks for confirmation and shows the number of affected assignments in the current project. It removes these files and clears corresponding active font assignments; other projects using the shared files may need to re-import them.

Saved favorites and custom website links persist after IDE restart and cache clearing. Existing favorites stored in `fonthelper-favorites/` are moved to the new favorites directory when applied. Local source files are left in their original locations.

## Output Paths

| Output | Android | Compose Multiplatform |
|---|---|---|
| Class File | ./&lt;module&gt;/src/main/&lt;java\|kotlin&gt;/&lt;packageName&gt; | ./&lt;module&gt;/src/commonMain/kotlin/&lt;packageName&gt; |
| Font Files | ./&lt;module&gt;/src/main/res/font | ./&lt;module&gt;/src/commonMain/composeResources/font |
## Generated Naming

- Font file: `(className)_(weight)[_italic].ttf`
- Class file: `[ClassName].kt`

After generation, the plugin refreshes project files so new files appear immediately. Import, cache, favorite, and generation operations show their progress and report errors in the tool window.
