@echo off
cd /d "%~dp0"
set PY=C:\Users\djbho\AppData\Local\Programs\Python\Python312\python.exe
set FFMPEG_OPT=
if exist "D:\stream video clipper\ffmpeg.exe" set FFMPEG_OPT=--add-binary "D:\stream video clipper\ffmpeg.exe;."

"%PY%" -m PyInstaller --noconfirm --windowed --onedir ^
  --name "DBCT_Player" ^
  --icon "dbct_player.ico" ^
  --add-binary "lib\libmpv-2.dll;lib" ^
  --add-data "shaders;shaders" ^
  --add-data "dbct_player.ico;." ^
  %FFMPEG_OPT% ^
  --hidden-import mpv ^
  --hidden-import cv2 ^
  --hidden-import yt_dlp ^
  --exclude-module torch ^
  --exclude-module torchvision ^
  --exclude-module torchaudio ^
  --exclude-module tensorflow ^
  --exclude-module tensorboard ^
  --exclude-module matplotlib ^
  --exclude-module scipy ^
  --exclude-module librosa ^
  --exclude-module numba ^
  --exclude-module transformers ^
  --exclude-module diffusers ^
  --exclude-module spacy ^
  --exclude-module nltk ^
  --exclude-module pygame ^
  --exclude-module PyQt5 ^
  dbct_player.py

echo.
echo Portable EXE ready: D:\DBCT_Player\dist\DBCT_Player\DBCT_Player.exe
set ISCC=C:\Users\djbho\AppData\Local\Programs\Inno Setup 6\ISCC.exe
if exist "%ISCC%" (
  echo Building Windows Setup Installer...
  "%ISCC%" "D:\DBCT_Player\DBCT_Player_Setup.iss"
  echo Installer ready: D:\DBCT_Player\dist\DBCT_Player_Setup_v4.0.exe
)
pause
