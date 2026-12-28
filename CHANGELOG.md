# Changelog

## [Unreleased]

## [3.0.0]
- **Font favorites.** Save font files and their weight and style assignments for reuse across projects in the same IDE. Favorites remain available after clearing the download cache.
- **More font sources.** Open Google Fonts, Noonnu, and Font Squirrel, save your own website links, or import TTF, OTF, and ZIP files directly from an HTTP(S) URL.
- **A tool window that adapts to its width.** The Add Fonts menu keeps import options together. Narrow panes use Normal and Italic tabs, while wider panes show both styles side by side. Font fields show file names with full paths available on hover.
- **Clearer generation feedback.** See the output path, missing inputs, and the result of each operation. Font files are written in the background to keep the IDE responsive.
- **More reliable imports and output.** Improved multi-file drops and weight matching, enabled same-named files from different folders, and added a warning before writing conflicting font resources. Generation respects Android namespaces and Compose Multiplatform resource settings.
- **IDE compatibility.** Targets JVM 21 and removes deprecated and experimental ToolWindowFactory references flagged by Plugin Verifier.

## [2.2.0]
- Improved: Generated Kotlin identifiers now preserve readable camel case from the entered class name.
- Improved: Generated font resource names now use `snake_case` for clearer Android and Compose resource references.
- Improved: Main screen UI was split into focused section/support files to keep the tool window flow easier to maintain.
- Improved: ZIP and Google Fonts import branching was moved out of the main screen into import support utilities for more predictable behavior.

## [2.1.3]
- Fixed: Restored Compose desktop runtime packaging for all target platforms to prevent missing Skiko native library errors.

## [2.1.2]
- Improved: Plugin package size reduced significantly by trimming unnecessary bundled runtimes.
- Improved: UI icon consistency restored while keeping a lightweight core icon set.
- Improved: Action icons diversified for better visual hierarchy in import and dialog flows.

## [2.1.1]
- New: Setup/Fonts tab layout to reduce scrolling and improve workflow focus.
- New: Module list reload automatically when Gradle sync/import is finished.
- New: Google Fonts first dialog now includes "Auto update Font Class Name" option (default enabled).
- Improved: Font table responsive layout and compact threshold for narrower tool windows.
- Fixed: Runtime classloader conflicts after Generate by excluding conflicting runtime libs and opening files safely.
