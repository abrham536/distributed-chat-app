# run_server.ps1 - Start the Chat Server
Write-Host "Starting Chat Server on port 5000..." -ForegroundColor Cyan
Write-Host "Press Ctrl+C to stop the server." -ForegroundColor Yellow
Write-Host ""
java -cp bin ChatServer
