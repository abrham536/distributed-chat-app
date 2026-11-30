@echo off
echo Compiling Chat App...
if not exist bin mkdir bin
"C:\Program Files\Android\Android Studio\jbr\bin\javac.exe" -d bin src\ChatServer.java src\ChatClient.java
if %errorlevel% neq 0 (
    echo FAILED! Compilation error.
    pause
    exit /b 1
)
echo SUCCESS! Compiled.
pause
