@echo off
chcp 65001 >nul
rem =====================================================================
rem  一键构建脚本（Windows）
rem  前提：已安装 Node.js 18+（含 npm）与 JDK 17+、Maven 3.6+，并已加入 PATH
rem  步骤：1) 安装前端依赖  2) 打包前端  3) 把前端产物拷入后端 static
rem        4) 后端执行单元测试并打包为单个 jar
rem  产物：backend\target\hsp-backend.jar（内置前端页面与 Tomcat，可直接运行）
rem =====================================================================
setlocal
cd /d "%~dp0.."

where npm >nul 2>nul || (echo [错误] 未找到 npm，请先安装 Node.js 18+ 并加入 PATH & exit /b 1)
where mvn >nul 2>nul || (echo [错误] 未找到 mvn，请先安装 Maven 3.6+ 并加入 PATH & exit /b 1)

echo [1/4] 安装前端依赖...
pushd frontend
call npm install --no-audit --no-fund || (popd & exit /b 1)

echo [2/4] 打包前端...
call npm run build || (popd & exit /b 1)
popd

echo [3/4] 拷贝前端产物到后端 static 目录...
if not exist backend\src\main\resources\static mkdir backend\src\main\resources\static
xcopy /e /y /q frontend\dist\* backend\src\main\resources\static\ >nul || exit /b 1

echo [4/4] 后端单元测试并打包...
pushd backend
call mvn -s settings.xml clean package || (popd & exit /b 1)
popd

echo.
echo 构建完成：backend\target\hsp-backend.jar
echo 运行方式：java -jar backend\target\hsp-backend.jar   然后访问 http://localhost:8080
endlocal
