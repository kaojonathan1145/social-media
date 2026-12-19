# 日和 Windows 11 本機部署

從專案根目錄的 PowerShell 執行。使用 Java 21、Node.js / npm、Maven Wrapper 和本機 SQL Server。所有服務只供同一台電腦使用，請勿將 HTTP 連接埠公開至網路。先依[根目錄 README](../README.md#database)初始化資料庫或執行既有庫遷移。

## 首次準備

1. 從 [Nginx 官方網站](https://nginx.org/en/download.html) 下載 Windows Mainline ZIP，依[官方說明](https://nginx.org/en/docs/windows.html)解壓縮。將 NGINX_HOME 設為直接包含 nginx.exe 的目錄。無須註冊 Windows Service 或變更 PATH。
2. 在 SQL Server Configuration Manager 的 SQL Server Network Configuration → Protocols for MSSQLSERVER → TCP/IP 將 Listen All 設為 No。在 IP Addresses 僅啟用 127.0.0.1，清空 TCP Dynamic Ports，TCP Port 填 1433，停用其他 TCP 位址。確認沒有其他服務依賴外部連線後，安排重啟該執行個體。這會中斷現有連線。參閱 [Microsoft TCP/IP 設定](https://learn.microsoft.com/en-us/sql/tools/configuration-manager/tcp-ip-properties-ip-addresses-tab?view=sql-server-ver17)。
3. 將 JAVA_HOME 設為 JDK 21 根目錄。部署直接執行 JAVA_HOME 下的 bin\java.exe，避免 Oracle javapath 啟動器與 JVM 的 PID 不一致。在原本的終端機或 IDE 停止既有 8080 開發程序。部署不使用 Vite dev server。
4. 在部署用 PowerShell 工作階段透過環境變數提供 DB_USERNAME、DB_PASSWORD 及 JWT_SECRET。JWT_SECRET 需為至少 32 個隨機位元組的 Base64。DB_NAME 留空或指定 SocialMedia。不可使用 SQL Server 管理員帳號，請沿用現有應用程式帳號。避免將密碼貼在命令中、存進專案或提交至 Git。
5. 腳本需符合本機 PowerShell 執行原則。先審查程式碼，在組織允許的情況下才使用工作階段的 RemoteSigned。腳本不會自行修改原則。

## 執行順序

```powershell
.\deploy\build.ps1
.\deploy\start.ps1 -CheckOnly
.\deploy\start.ps1
.\deploy\status.ps1
```

請在同一個專案目錄管理服務。建置會以 npm ci 重建相依套件。啟動固定採用 local profile，沿用既有的本機 JDBC 加密與信任本機伺服器憑證設定。只有 Nginx 服務 frontend/dist，入口為 http://127.0.0.1/ 。執行檔所在目錄的預設 nginx.conf 不會被覆寫。

## 驗證與關閉

使用已存在的日和會員帳號，需至少有一篇可讀文章。前兩行會提示輸入手機及會員密碼，請勿輸入 SQL Server 密碼。驗證只透過 Nginx 發出請求，對受保護的新增 API 使用缺少必要內容的空物件，驗證匿名 401 和登入後 400，不新增文章。若剛做過限流測試，請先等候 45 秒。

```powershell
$env:VERIFY_PHONE = Read-Host 'Phone'
$env:VERIFY_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Password' -AsSecureString)).Password
try { .\deploy\verify.ps1 } finally { Remove-Item Env:VERIFY_PHONE,Env:VERIFY_PASSWORD -ErrorAction SilentlyContinue }
```

在瀏覽器直接開啟 /login 與 /register 並重新整理，再登入、展開留言，確認文章及留言均可閱讀。

```powershell
.\deploy\stop.ps1
```

只停止本次管理的 Nginx 和 Java 程序。請在沒有進行中的寫入操作時執行。SQL Server 持續運作。日誌及程序狀態位於 deploy/run，請勿公開。
