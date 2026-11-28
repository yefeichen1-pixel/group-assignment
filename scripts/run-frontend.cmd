@echo off
chcp 65001 >nul
rem 开发模式启动前端（端口 5173，接口自动代理到 8080）。请先启动后端。
setlocal
cd /d "%~dp0..\frontend"
where npm >nul 2>nul || (echo [错误] 未找到 npm，请先安装 Node.js 18+ 并加入 PATH & exit /b 1)
if not exist node_modules call npm install
call npm run dev
endlocal
