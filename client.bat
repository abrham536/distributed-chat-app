@echo off
cd /d "C:\Users\Exam\Desktop\chat"
set /p username=Enter your username: 
echo Starting Chat Client as %username%...
"C:\Program Files\Android\Android Studio\jbr\bin\java.exe" -cp bin ChatClient localhost 5000 %username%
pause
