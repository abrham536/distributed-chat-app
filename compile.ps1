# compile.ps1 - Compile the Distributed Chat App
Write-Host "============================================" -ForegroundColor Cyan
Write-Host "   Compiling Distributed Chat App...       " -ForegroundColor Cyan
Write-Host "============================================" -ForegroundColor Cyan

if (-not (Test-Path "bin")) { New-Item -ItemType Directory -Path "bin" | Out-Null }

javac -d bin src\ChatServer.java src\ChatClient.java

if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Write-Host "[FAILED] Compilation error!" -ForegroundColor Red
    Write-Host "Make sure JDK is installed and 'javac' is in your PATH." -ForegroundColor Yellow
    Read-Host "Press Enter to exit"
    exit 1
}

Write-Host ""
Write-Host "[SUCCESS] Compilation complete! Files are in bin\" -ForegroundColor Green
Read-Host "Press Enter to close"
