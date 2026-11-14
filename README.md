# HuggleTube

A local-first, de-Googled YouTube player interface with a Java extraction helper powered by the official [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor).

> HuggleTube is an independent project and is not affiliated with or endorsed by TeamNewPipe or YouTube.

## Project layout

- `frontend/` — HTML, CSS and JavaScript interface.
- `backend/` — Java 17+ local API and NewPipe Extractor integration.
- `scripts/` — Windows launch helpers.

## Privacy approach

- No analytics, advertising SDKs, telemetry, accounts, or hosted extraction service.
- The helper binds to `127.0.0.1` only; it is not exposed to your LAN.
- Extraction happens on your computer. YouTube and its media hosts still receive the network requests required to load and play a video.
- The browser talks only to the local helper for extraction. Stream playback is performed by the browser's media element.

## Requirements

- Windows 10/11 (the scripts target Windows; the Java server itself is portable).
- Java 17 or newer.
- Gradle 8.10+ (or use an installed compatible Gradle).
- An internet connection for YouTube extraction and playback.

## Run

1. Install a Java 17+ JDK and Gradle.
2. Open a terminal in `backend` and run `gradle run`.
3. Open `frontend/index.html` in a modern browser, or run `scripts/start-huggletube.bat` to start the helper and open the interface.

The first Gradle build downloads the NewPipe Extractor dependency from JitPack. No extractor API key or cloud service is used.

## Current playback limitations

The first version offers browser-playable progressive streams. YouTube may provide separate DASH video and audio tracks, SABR-only delivery, or formats that a browser cannot play directly. Those are reported as unsupported rather than silently pretending playback works. Adaptive DASH/HLS playback can be added in a later milestone.

## License

HuggleTube is distributed under the GNU General Public License version 3 or later, consistent with the NewPipe Extractor dependency. See https://www.gnu.org/licenses/gpl-3.0.html for the license text.