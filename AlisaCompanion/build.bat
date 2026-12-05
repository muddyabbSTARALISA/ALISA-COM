@echo off
chcp 65001 >nul
setlocal
where java >nul 2>nul
if errorlevel 1 (
  echo Java не найден. Для Minecraft 1.20.1 нужен JDK 17.
  pause
  exit /b 1
)
where gradle >nul 2>nul
if errorlevel 1 (
  echo Gradle не найден в PATH.
  echo Самый простой вариант сборки — GitHub Actions.
  echo Открой Actions ^> Build Forge mod ^> Run workflow.
  pause
  exit /b 1
)
echo Проверка геометрии Алисы...
python tools\validate_mesh_assets.py
if errorlevel 1 (
  echo Проверка JSON завершилась ошибкой. Сборка остановлена.
  pause
  exit /b 1
)
echo Сборка Forge...
gradle build --no-daemon --stacktrace
if errorlevel 1 (
  echo Сборка завершилась с ошибкой. Пришли полный лог.
) else (
  echo.
  echo Сборка завершена. JAR-файлы находятся в build\libs\
  dir build\libs\*.jar
)
pause
