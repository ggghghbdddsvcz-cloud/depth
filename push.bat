@echo off
setlocal
set REPO_URL=https://github.com/ggghghbdddsvcz-cloud/depth.git

cd /d "%~dp0"

git --version >nul 2>&1
if errorlevel 1 (
    echo Git is not installed or not in PATH.
    pause
    exit /b 1
)

if not exist ".git" (
    git init -b main
)

git config user.email "ggghghbdddsvcz@gmail.com"
git config user.name "ggghghbdddsvcz-cloud"

git remote get-url origin >nul 2>&1
if errorlevel 1 (
    git remote add origin %REPO_URL%
) else (
    git remote set-url origin %REPO_URL%
)

set MSG=%*
if "%MSG%"=="" set MSG=Update Depth

git add -A
git commit -m "%MSG%"
git branch -M main
git push -u origin main --force

echo.
echo Done. Check the Actions tab on GitHub for the APK build.
pause
