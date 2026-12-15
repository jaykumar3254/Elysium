
Write-Host "Starting Elysium..." -ForegroundColor Cyan

mvn exec:java "-Dexec.mainClass=com.elysium.server.ElysiumServer"
