# HuggleTube

A local-first YouTube player interface with a Java extraction helper powered by the official [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor).

HuggleTube is an independent project and is not affiliated with or endorsed by TeamNewPipe or YouTube.

## Project layout

- `frontend/` — HTML, CSS and JavaScript interface.
- `backend/` — Java 17+ local web server and NewPipe Extractor integration.
- `scripts/` — Windows launch helper.

## Privacy approach

- No analytics, advertising SDKs, telemetry, accounts, Google Fonts, or hosted extraction service.
- The helper binds to `127.0.0.1` only; it is not exposed to your LAN.
- Extraction happens on your computer. YouTube and its media hosts still receive the network requests required to load and play a video.
- The interface is served by the local Java helper, so the browser does not need cross-origin access to the API.
- The UI uses system fonts and does not fetch third-party styling assets.

## Requirements

- Windows 10/11 (the launch script targets Windows; the Java server itself is portable).
- Java 17 or newer.
- Gradle 8.10 or newer installed and available on PATH.
- An internet connection for YouTube extraction and playback.

## Run on Windows

1. Install a Java 17+ JDK and Gradle 8.10+.
2. Double-click `scripts/start-huggletube.bat`.
3. The script starts the Java helper and opens `http://127.0.0.1:8765` in your browser.
4. Paste a YouTube video URL and press **Play video**.

Or start it manually from the repository root:

```powershell
cd backend
gradle run
```

Then open `http://127.0.0.1:8765`.

The first Gradle build downloads the official NewPipe Extractor dependency from JitPack. No extractor API key or cloud service is used.

## First-version playback scope

This first milestone plays direct progressive video streams that include audio and are compatible with the browser. NewPipe may also return separate DASH video and audio tracks, HLS manifests, or formats that a browser cannot play directly. Those are not silently presented as working playback; the interface reports when a progressive stream is unavailable. Adaptive DASH playback is a planned follow-up.

## License

HuggleTube is licensed under the GNU General Public License version 3 or later, consistent with the NewPipe Extractor dependency. See the [GNU GPL v3](https://www.gnu.org/licenses/gpl-3.0.html) for the license text.
