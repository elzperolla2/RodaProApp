@echo off
echo Criando tarefa agendada para tunel Cloudflare...
echo.

powershell -ExecutionPolicy Bypass -Command ^
"$action = New-ScheduledTaskAction -Execute 'powershell.exe' -Argument '-NoProfile -ExecutionPolicy Bypass -File \"C:\Projeto RodaNorte\painel\scripts\tunnel.ps1\"'; ^
$trigger = New-ScheduledTaskTrigger -AtStartup; ^
$settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 5); ^
Register-ScheduledTask -TaskName 'RodaNorteTunnel' -Action $action -Trigger $trigger -Settings $settings -RunLevel Highest -Force"

echo.
echo Tarefa criada. Verifique no Agendador de Tarefas: "RodaNorteTunnel"
pause