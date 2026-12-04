@echo off
rem Opens My Music in its own window
set "P=%~dp0MyMusic.html"
set "P=%P:\=/%"
start "" msedge --app="file:///%P%" --window-size=1200,800
