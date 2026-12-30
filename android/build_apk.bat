@echo off
set "JAVA_HOME=C:\Users\djbho\.gemini\antigravity\scratch\jdk17\jdk-17.0.21.1+2"
set "ANDROID_HOME=C:\Users\djbho\.gemini\antigravity\scratch\android-sdk"
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
set "GRADLE_USER_HOME=C:\Users\djbho\.gemini\antigravity\scratch\.gradle_cache"
set "PATH=%JAVA_HOME%\bin;C:\Users\djbho\.gemini\antigravity\scratch\gradle8\gradle-8.5\bin;%PATH%"
cd /d "D:\MyNewApp\DBCT_Player\android"
gradle assembleDebug --no-daemon
