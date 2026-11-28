@echo off
chcp 65001 >nul
rem 开发模式启动后端（端口 8080）。数据库默认 root/root@localhost:3306，
rem 可通过环境变量 DB_PORT / DB_USER / DB_PASSWORD 覆盖，例如：
rem   set DB_PASSWORD=你的密码 && run-backend.cmd
setlocal
cd /d "%~dp0..\backend"
where mvn >nul 2>nul || (echo [错误] 未找到 mvn，请先安装 Maven 并加入 PATH & exit /b 1)
call mvn -s settings.xml spring-boot:run
endlocal
