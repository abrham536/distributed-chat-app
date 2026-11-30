# start_all.ps1 - Step-by-step launcher for Distributed Chat App
# Right-click this file -> "Run with PowerShell"

$dir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $dir

Write-Host "============================================" -ForegroundColor Cyan
Write-Host "   Distributed Chat App - Step by Step     " -ForegroundColor Cyan
Write-Host "============================================" -ForegroundColor Cyan
Write-Host ""

# ── Step 1: Compile ──────────────────────────────────────
Write-Host "[Step 1] Compile the source files?" -ForegroundColor Yellow
Read-Host  "         Press Enter to compile"

if (-not (Test-Path "bin")) { New-Item -ItemType Directory -Path "bin" | Out-Null }
javac -d bin src\ChatServer.java src\ChatClient.java

if ($LASTEXITCODE -ne 0) {
    Write-Host "[FAILED] Compilation error! Make sure JDK is installed." -ForegroundColor Red
    Read-Host "Press Enter to exit"
    exit 1
}
Write-Host "[OK] Compiled successfully!" -ForegroundColor Green
Write-Host ""

# ── Step 2: Start Server ─────────────────────────────────
Write-Host "[Step 2] Start the Chat Server?" -ForegroundColor Yellow
Read-Host  "         Press Enter to open server window"

Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$dir'; Write-Host 'Chat Server' -ForegroundColor Cyan; java -cp bin ChatServer"
Write-Host "[OK] Server window opened!" -ForegroundColor Green
Write-Host ""

# ── Step 3: Wait a moment for server to start ────────────
Write-Host "Waiting 2 seconds for server to be ready..." -ForegroundColor Gray
Start-Sleep -Seconds 2

# ── Step 4: Start Client 1 (Alice) ───────────────────────
Write-Host "[Step 3] Open Client 1 (Alice)?" -ForegroundColor Yellow
Read-Host  "         Press Enter to open Alice's window"

Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$dir'; Write-Host 'Alice - Chat Client' -ForegroundColor Green; java -cp bin ChatClient localhost 5000 Alice"
Write-Host "[OK] Alice's window opened!" -ForegroundColor Green
Write-Host ""

# ── Step 5: Start Client 2 (Bob) ─────────────────────────
Write-Host "[Step 4] Open Client 2 (Bob)?" -ForegroundColor Yellow
Read-Host  "         Press Enter to open Bob's window"

Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$dir'; Write-Host 'Bob - Chat Client' -ForegroundColor Magenta; java -cp bin ChatClient localhost 5000 Bob"
Write-Host "[OK] Bob's window opened!" -ForegroundColor Green
Write-Host ""

Write-Host "============================================" -ForegroundColor Cyan
Write-Host "   All done! Type messages in any window.  " -ForegroundColor Cyan
Write-Host "   Type /quit to disconnect a client.      " -ForegroundColor Cyan
Write-Host "============================================" -ForegroundColor Cyan
Read-Host "Press Enter to close this launcher"
  