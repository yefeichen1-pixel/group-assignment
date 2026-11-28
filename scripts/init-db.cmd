@echo off
chcp 65001 >nul
rem =====================================================================
rem  初始化数据库（Windows）
rem  用法：init-db.cmd [MySQL用户名] [端口]
rem  示例：init-db.cmd root 3306
rem  执行时会提示输入 MySQL 密码；脚本会重建项目库 home_school_platform
rem  （含表结构与演示数据），库中已有数据将被清空。
rem =====================================================================
setlocal
set USER=%~1
if "%USER%"=="" set USER=root
set PORT=%~2
if "%PORT%"=="" set PORT=3306
cd /d "%~dp0.."

where mysql >nul 2>nul || (echo [错误] 未找到 mysql 命令，请先安装 MySQL 客户端并加入 PATH & exit /b 1)

echo 即将使用账号 %USER%@127.0.0.1:%PORT% 重建数据库 home_school_platform ...
echo [1/2] 导入表结构
mysql -h 127.0.0.1 -P %PORT% -u %USER% -p --default-character-set=utf8mb4 < sql\01_schema.sql || exit /b 1
echo [2/2] 导入演示数据
mysql -h 127.0.0.1 -P %PORT% -u %USER% -p --default-character-set=utf8mb4 < sql\02_demo_data.sql || exit /b 1
echo.
echo 数据库初始化完成。演示账号密码均为 123456：admin（管理员）、t001（班主任）、s20260101（学生）、p20260101（家长）
endlocal
