@echo off
setlocal
cd /d "%~dp0.."
echo.
echo   HUGGLETUBE - your cozy video corner
echo   Starting the local Java helper...
echo.
where java >nul 2>nul
if errorlevel 1 (
  echo Java 17 or newer was not found. Install a JDK and try again.
  pause
  exit /b 1
)
where gradle >nul 2>nul
if errorlevel 1 (
  echo Gradle was not found. Install Gradle 8.10 or newer and try again.
  pause
  exit /b 1
)
start "HuggleTube Java helper" cmd /k "cd /d ""%CD%\backend"" && gradle run"
echo Waiting for HuggleTube to start...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ready=$false; for($i=0;$i -lt 45;$i++){ try { Invoke-RestMethod 'http://127.0.0.1:8765/api/health' -TimeoutSec 1 | Out-Null; $ready=$true; break } catch { Start-Sleep -Seconds 1 } }; if($ready){ Start-Process 'http://127.0.0.1:8765' } else { Write-Host 'The helper did not start in time. Check the Java helper window.'; exit 1 }"
if errorlevel 1 pause
endlocal