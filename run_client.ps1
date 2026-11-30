# run_client.ps1 - Start a Chat Client
# Usage: .\run_client.ps1 [host] [port] [username]
param(
    [string]$Host     = "localhost",
    [string]$Port     = "5000",
    [string]$Username = ""
)

Write-Host "Starting Chat Client -> $Host`:$Port" -ForegroundColor Cyan
Write-Host ""
java -cp bin ChatClient $Host $Port $Username
Read-Host "Press Enter to close"
