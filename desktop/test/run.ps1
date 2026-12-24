# Ставит собранный EXE и переписывается двумя копиями приложения
$ErrorActionPreference = 'Continue'
New-Item -ItemType Directory -Force out | Out-Null
Start-Process desktop\dist\Svoi-Setup.exe -ArgumentList '/S' -PassThru | ForEach-Object { $_.WaitForExit(120000) | Out-Null }
Start-Sleep 5
Get-Process Svoi -ErrorAction SilentlyContinue | Stop-Process -Force
$exe = Get-ChildItem "$env:LOCALAPPDATA\Programs" -Recurse -Filter Svoi.exe | Select-Object -First 1 -ExpandProperty FullName
"exe: $exe" | Tee-Object out\test.log
(Get-ChildItem "$env:APPDATA\Microsoft\Windows\Start Menu\Programs" -Recurse -Filter *.lnk).Name | Out-File -Append -Encoding utf8 out\test.log
Start-Process $exe -ArgumentList "--remote-debugging-port=9301","--user-data-dir=$env:TEMP\a","--use-fake-device-for-media-stream"
Start-Process $exe -ArgumentList "--remote-debugging-port=9302","--user-data-dir=$env:TEMP\b"
Start-Sleep 12
npm i --silent --no-save ws --prefix desktop/test
$n = Start-Process node -ArgumentList 'desktop/test/t.mjs' -RedirectStandardOutput out\node.log -RedirectStandardError out\err.log -PassThru -NoNewWindow
if (-not $n.WaitForExit(200000)) { $n.Kill() }
Get-Process Svoi -ErrorAction SilentlyContinue | Stop-Process -Force
exit 0

