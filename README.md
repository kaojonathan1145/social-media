# 日和 Hiyori｜社群分享平台

日和讓訪客閱讀文章與留言，會員可用手機號碼註冊、登入、發文及留言。文章作者可編輯或刪除自己的文章。刪文時，該文章的留言會在同一筆交易中移除。介面支援手機、桌面、鍵盤操作、刪除確認及送出失敗後的草稿保留。

評審可先執行[離線測試與建置](#offline)，不需要 SQL Server 或任何密鑰。要操作完整系統，請依序完成[資料庫](#database)、[環境變數](#environment)及[部署](#deployment)。所有 PowerShell 範例均從專案根目錄開始，除非另有註明。

## 系統畫面

| 瀏覽、註冊與撰寫留言 | 發文、登入與留言結果 |
| --- | --- |
| ![首頁文章列表](docs/screenshots/home.png)<br>**首頁**　訪客可瀏覽公開文章。 | ![會員發文與文章管理](docs/screenshots/post.png)<br>**發文**　會員可發表文章，作者可編輯或刪除。 |
| ![會員註冊表單](docs/screenshots/register.png)<br>**註冊**　填寫名稱、手機號碼、電子郵件及密碼。 | ![手機號碼登入表單](docs/screenshots/login.png)<br>**登入**　使用手機號碼及密碼登入。 |
| ![輸入留言與字數提示](docs/screenshots/comment-create.png)<br>**撰寫留言**　輸入時可查看字數。 | ![留言成功提示與更新後的列表](docs/screenshots/comment-success.png)<br>**送出成功**　列表顯示新留言，輸入框清空。 |

## 需求驗證

依既有 Maven Surefire 報告，離線測試 **33/33 PASS**，SQL Server 整合測試 **7/7 PASS**，合計 **40/40 PASS**。失敗、錯誤、略過均為 0。瀏覽器與 Nginx 檢查另計。

### 業務需求

| 需求 | 驗證結果 |
| --- | --- |
| 手機註冊與登入 | 註冊回 201，登入回 200 並取得 JWT。重複手機或信箱回 409，錯誤憑證回 401。 |
| 文章管理與授權 | 公開列表與單篇可讀取。作者可新增、更新、刪除，匿名寫入回 401，非作者修改或刪除回 403 且原文不變。 |
| 留言 | 兩位會員可對同一篇文章留言，公開列表顯示正確作者與內容。刪文後讀取該文或其留言回 404。 |

### 技術需求

| 項目 | 驗證方式與結果 |
| --- | --- |
| 密碼與身分驗證 | 整合測試確認加鹽 BCrypt 雜湊可比對原密碼，回應未洩漏密碼或雜湊。JWT 測試涵蓋簽章、簽發者與有效期。 |
| SQL Injection | 透過參數化 JDBC 呼叫 Stored Procedure，整合測試確認含 SQL 語法的文章內容可原樣讀回。 |
| XSS | 整合測試確認標記原樣保存，瀏覽器驗證 Vue 將其顯示為文字，未執行事件處理程式。 |
| Transaction Rollback | 在 SocialMedia_Test 以觸發器強制刪文失敗，未使用外層測試交易。失敗後重新查詢，原文與兩筆留言均保留。 |
| HTTP 413 / 429 | Nginx 日誌確認超過 256 KiB 的發文請求遭拒，登入請求觸發限流。前端以模擬回應驗證兩種錯誤提示。實際狀態碼可依下方驗收指令複查。 |

## 技術與環境

下表列出實際建置及驗證的版本。首次建置需連線下載 Maven 與 npm 套件。

| 項目 | 版本或用途 |
| --- | --- |
| 作業系統 | Windows 11、PowerShell |
| Java / Maven | JDK 21.0.13.1、Maven 3.9.11、Maven Wrapper 3.3.4 |
| Backend | Spring Boot 3.5.16、Spring Security 6.5.11、Spring JDBC、Jakarta Validation、內嵌 Tomcat 10.1.55 |
| DB | SQL Server 2025（17.0.1000.7）、Microsoft JDBC Driver 12.10.2.jre11 |
| Frontend | Vue 3.5.48、JavaScript、Composition API、Vue Router 4.6.5、Pinia 4.1.1、Axios 1.22.0 |
| 建置工具 | Node.js 24.24.0、npm 11.21.3、Vite 7.3.8、@vitejs/plugin-vue 6.1.2 |
| Web Server | Nginx for Windows 1.31.11 |

需備妥 JDK、Node.js、SQL Server 與 SSMS。使用內附 Maven Wrapper，無須全域 Maven。Frontend 依 `package-lock.json` 安裝，Rollup 使用 `@rollup/wasm-node` 以支援限制原生模組的 Windows 環境。

## 三層架構

```mermaid
flowchart LR
    B[瀏覽器] -->|HTTP 127.0.0.1:80| N[Nginx]
    N -->|SPA 與靜態檔案| V[Vue production dist]
    N -->|保留 /api/ 與 Bearer| T[Spring Boot JAR / Tomcat 127.0.0.1:8080]
    T -->|JDBC 參數化 Stored Procedure| S[(SQL Server 127.0.0.1:1433)]
```

- `frontend/` 提供 Vue SPA。`src/api/index.js` 統一解開 `ApiResponse.data` 並處理 204、Bearer 和 401。
- `backend/src/main/java/com/socialmedia/` 包含下列分層。呼叫順序為 Controller → Service → Repository → Stored Procedure。
- `DB/` 包含 DDL、索引、Stored Procedures、選用的本機示範資料與權限。`DB/test/` 僅供隔離測試。
- `deploy/` 包含 Nginx 與 PowerShell 管理腳本。

| Java package | 責任 |
| --- | --- |
| `presentation.controller`、`presentation.dto` | 路由、輸入驗證、JWT principal、HTTP 狀態及輸出欄位 |
| `business.service` | 註冊登入、文章與留言規則、並行寫入失敗分類 |
| `data.repository`、`data.model` | JdbcTemplate 綁定參數、結果映射、SQL Server 錯誤辨識 |
| `common.config`、`common.security`、`common.exception` | SecurityFilterChain、JWT、BCrypt、統一錯誤回應 |

## 資料模型

```mermaid
erDiagram
    Users ||--o{ Posts : authors
    Users ||--o{ Comments : writes
    Posts ||--o{ Comments : contains
    Users {
        bigint user_id PK
        nvarchar username
        varchar phone_number UK
        nvarchar email UK
        varchar password_hash
        nvarchar cover_image
        nvarchar biography
        datetime2 created_at
        datetime2 updated_at
    }
    Posts {
        bigint post_id PK
        bigint user_id FK
        nvarchar content
        nvarchar image
        datetime2 created_at
        datetime2 updated_at
    }
    Comments {
        bigint comment_id PK
        bigint user_id FK
        bigint post_id FK
        nvarchar content
        datetime2 created_at
    }
```

`phone_number` 與 `email` 各自唯一。文章依 `created_at DESC, post_id DESC` 排列。留言依文章篩選，再按 `created_at ASC, comment_id ASC` 排列。時間由 SQL Server 以 UTC 記錄，API 以 UTC 傳輸，瀏覽器依使用者時區顯示。

### Stored Procedure 清單

所有程序均位於 `dbo`。應用程式帳號只需執行下列 10 個程序。

| 程序 | 輸入參數（依序） | 結果 |
| --- | --- | --- |
| `USP_User_Register` | Username, PhoneNumber, Email, PasswordHash | user_id |
| `USP_User_GetByPhone` | PhoneNumber | 登入比對資料，含內部使用的密碼雜湊 |
| `USP_User_GetById` | UserId | 公開個人資料 |
| `USP_Post_Create` | UserId, Content, Image | post_id |
| `USP_Post_GetAll` | 無 | 文章與作者列表 |
| `USP_Post_GetById` | PostId | 單篇文章與作者 |
| `USP_Post_Update` | PostId, UserId, Content, Image | 驗證作者並更新 |
| `USP_Post_Delete` | PostId, UserId | 交易刪除留言和文章 |
| `USP_Comment_Create` | UserId, PostId, Content | comment_id |
| `USP_Comment_GetByPostId` | PostId | 留言與作者列表 |

### 刪文交易與並行

`USP_Post_Delete` 啟用 `XACT_ABORT` 後開始交易，以 `XLOCK, HOLDLOCK` 鎖定目標並檢查作者，先刪 Comments 再刪 Posts，兩步完成才 COMMIT。發生錯誤時依 `XACT_STATE()` 回滾並重新 THROW。Service 不再包一層交易。

更新與刪除皆在 SQL 中使用文章 ID 和作者 ID 限制寫入。錯誤 50001 後重查，文章不存在回 404，其他作者回 403，狀態矛盾回 409。新增留言碰到 FK 錯誤 547 時重查文章，依結果回 404 或 409。

## REST API

請求使用 `application/json`，受保護的操作需提供 `Authorization: Bearer <accessToken>`。成功回應格式為 `{"code":"OK","message":"OK","data":...}`，204 沒有 body。錯誤回應提供 `code`、`message`，`data` 為 null。

| Method | URI | 權限 | JSON 欄位 | 成功 |
| --- | --- | --- | --- | --- |
| POST | `/api/auth/register` | 公開 | username, phoneNumber, email, password | 201 userId |
| POST | `/api/auth/login` | 公開 | phoneNumber, password | 200 accessToken, tokenType, expiresIn, user |
| GET | `/api/posts` | 公開 | — | 200 文章陣列 |
| GET | `/api/posts/{id}` | 公開 | — | 200 單篇文章 |
| POST | `/api/posts` | 會員 | content, image | 201 postId |
| PUT | `/api/posts/{id}` | 作者 | content, image | 200 postId |
| DELETE | `/api/posts/{id}` | 作者 | — | 204 |
| GET | `/api/posts/{postId}/comments` | 公開 | — | 200 留言陣列 |
| POST | `/api/posts/{postId}/comments` | 會員 | content | 201 commentId |

- ID 須為正整數。名稱最多 50、電話最多 20（數字，可有前導 +）、電子郵件最多 254。密碼不可空白，最多 72 個 UTF-8 bytes。
- 文章與留言不可空白，分別最多 10,000 與 1,000 個 UTF-16 code units。一般中文字占 1，許多 emoji 占 2。文章保留 `NVARCHAR(MAX)`，前端以 JavaScript `length` 計數，後端採 `@Size`，兩個寫入 SP 都以 `DATALENGTH(@Content) > 20000` 拒絕超長內容，包含尾端空白。`image` 可為 null，最多 500，沒有檔案上傳。
- 400 輸入錯誤、401 登入失敗或 token 無效、403 非作者、404 文章不存在、409 唯一鍵衝突或資料狀態改變、413 請求過大、429 超出限流、500 伺服器錯誤。空列表回 200 和空陣列。

## 安全設計

- BCrypt strength 12 自動產生每筆獨立 salt。登入以 `matches` 比對，帳號不存在也執行一次雜湊比對。密碼錯誤與未知手機均回相同 401。
- JWT 使用 HS256，檢查簽章、issuer、過期時間與正整數 subject。有效期 15 分鐘。Pinia 僅在記憶體保存 token，重新整理後須登入。401 或逾時會清除對應 session。
- API 使用 stateless Bearer，停用表單與 Basic 認證，只有 `/api/**` 豁免 CSRF。userId 由 JWT principal 提供。前端只對作者顯示編輯刪除操作，真正權限由後端與 SP 判定。
- SQL Injection 防護採固定程序名稱及參數化 JdbcTemplate。回應不附 SQL、Stack Trace 或 password_hash。
- 文章與留言視為純文字，Vue 插值自動跳脫，`white-space: pre-wrap` 保留換行。禁止將使用者內容交給 HTML 解析。Nginx 設定 CSP、nosniff、禁止嵌入頁框及隱藏檔案存取。
- Nginx 限制整個 request body 為 **256 KiB**，超過回 413。登入和註冊各自以來源 IP 計數，每個端點 **12 次／分鐘**，`burst=8 nodelay`，空桶可立即通過 9 次，超額回 429，約每 5 秒恢復一個名額。驗證失敗也計入。其他 API 不消耗此額度。
- 共用 NAT、同機瀏覽器和反向代理可能共用 IP。多 IP 不共用額度。此設定未提供帳號層限流，且只在經過 Nginx 時生效。不要直接信任用戶送來的 X-Forwarded-For。參閱 [Nginx limit_req](https://nginx.org/en/docs/http/ngx_http_limit_req_module.html)。

<a id="database"></a>

## 資料庫初始化與遷移

使用 SSMS，以管理員連線至正確的本機執行個體（`tcp:127.0.0.1,1433`）。腳本含 `GO`，請以全新自動提交視窗執行完整檔案，逐步確認成功。不要把部署 SQL 放進應用程式啟動流程。

### 全新環境

1. 確認 SQL Server 已支援 SQL Server Authentication。依序執行 `DB/01_CreateDatabase.sql`、`DB/02_CreateTables.sql`、`DB/03_CreateIndexes.sql`、`DB/04_CreateProcedures.sql`，建立 `SocialMedia`、三張表、索引及十個 SP。
2. 由管理員透過 SSMS 的 Security → Logins → New Login 建立 **social_media_app**，選 SQL Server authentication，使用密碼管理器生成專用強密碼，保留密碼原則，設定預設資料庫為 `SocialMedia`。請依組織政策管理服務帳號輪替，避免需要互動的首次改密碼。不要勾選其他 Server Roles，不要授予 db_owner、db_datareader、db_datawriter 或自行新增資料表權限。已有專用 Login 時先檢查，不需要重建或改密碼。[Microsoft 建立 Login 說明](https://learn.microsoft.com/en-us/sql/relational-databases/security/authentication-access/create-a-login)
3. 執行 `DB/06_Permissions.sql`，映射同名資料庫使用者、建立專用 `app_executor` 角色並逐一授予十個 SP 的 EXECUTE。缺少或停用 Login、帳號映射錯誤、角色共用等情況會停止，請先查明原因。
4. **僅本機示範可選**。確認 SSMS 目前資料庫是 `SocialMedia`，以管理員執行 `DB/05_SeedData.sql`。請勿在真實營運環境載入示範帳號。空白庫會新增 2 位使用者、3 篇文章和 3 則留言。重跑依既有身分及內容比對，不覆寫帳號或密碼。若手動改動示範文章內容，再次執行可能補建原始文章。遇到帳號識別衝突會回滾。

### 已有 SocialMedia 的遷移

1. 先備份，確認目前十個 SP、`social_media_app` 的 SID、角色成員、既有授權和資料庫擁有者。確認 `app_executor` 為本專案獨用。若舊密碼曾出現在原始碼或歷史紀錄，請由管理員安排輪替並同步更新部署環境。
2. 在維護時段先執行 `DB/04_CreateProcedures.sql`，再執行 `DB/06_Permissions.sql`。不需 ALTER TABLE，不需重跑 Seed。已有超長文章仍可讀取，下次編輯須縮短後才能儲存。
3. `06` 在同一交易內撤銷舊的 `dbo` schema 一般 EXECUTE 授權，改授十個物件權限，重跑不新增重複會員。錯誤會回滾，不使用 CASCADE，不自動修改 Login。若檢查失敗，請管理員先確認其他權限用途，勿直接刪除共用角色或擴權。
4. 管理員可在獨立查詢視窗檢查有效權限。預期十個業務 SP 均可執行、無 schema 級 EXECUTE，三張業務表均無直接讀寫權限。另檢查 public 與伺服器角色，避免繼承額外權限。

```sql
USE [SocialMedia];
EXECUTE AS LOGIN = 'social_media_app';
SELECT HAS_PERMS_BY_NAME(N'dbo', N'SCHEMA', N'EXECUTE') AS schema_execute;
SELECT name, HAS_PERMS_BY_NAME(N'dbo.' + name, N'OBJECT', N'EXECUTE') AS can_execute
FROM sys.procedures WHERE schema_id = SCHEMA_ID(N'dbo') ORDER BY name;
SELECT t.name, p.permission_name
FROM (VALUES (N'dbo.Users'), (N'dbo.Posts'), (N'dbo.Comments')) AS t(name)
CROSS JOIN (VALUES (N'SELECT'), (N'INSERT'), (N'UPDATE'), (N'DELETE')) AS p(permission_name)
WHERE HAS_PERMS_BY_NAME(t.name, N'OBJECT', p.permission_name) = 1;
REVERT;
```

### 本機示範帳號

| 名稱 | 手機 | Email |
| --- | --- | --- |
| Alice | 0900000001 | alice@example.com |
| Bob | 0900000002 | bob@example.com |

這兩個帳號只用於日和網頁登入。`05` 僅含 BCrypt 雜湊，示範密碼請由交付者另行提供。沒有示範密碼時，可透過註冊頁建立兩個本機測試帳號，交叉驗證文章權限。**不得將示範密碼用作 SQL Server 密碼或 JWT 金鑰。**

<a id="environment"></a>

## 環境變數

| 名稱 | 必要性與說明 |
| --- | --- |
| `JAVA_HOME` | JDK 21 根目錄，部署直接啟動 bin/java.exe |
| `NGINX_HOME` | 部署用，指向包含 nginx.exe 的目錄，亦可使用 PATH |
| `DB_USERNAME` | 應用程式 SQL Login，`social_media_app` |
| `DB_PASSWORD` | 專用 SQL Login 密碼，從管理員或安全的秘密儲存取得 |
| `DB_NAME` | 預設 SocialMedia。部署只接受 SocialMedia。Live IT 強制 SocialMedia_Test |
| `JWT_SECRET` | 至少 32 個安全隨機 bytes 的 Base64，所有驗證同一批 token 的實例需共用 |
| `JWT_ISSUER` | 選填，預設 social-media |
| `SPRING_PROFILES_ACTIVE` | 本機開發使用 local。部署及 Live IT 已指定 local |
| `VERIFY_PHONE`、`VERIFY_PASSWORD` | 只供 verify.ps1 驗證既有網頁會員登入，與 DB 憑證分開 |

在 Backend 專用 PowerShell 工作階段執行以下範例。密碼透過隱藏輸入取得，臨時 JWT 金鑰只供本機使用，重新產生後舊 token 會失效。固定部署應透過安全管道注入持久的隨機金鑰。不要把任何密鑰放入 Git、命令歷史、Frontend 或 `VITE_*`。

```powershell
$env:DB_USERNAME = 'social_media_app'
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'SQL password' -AsSecureString)).Password
$env:DB_NAME = 'SocialMedia'
$key = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
try { $rng.GetBytes($key); $env:JWT_SECRET = [Convert]::ToBase64String($key) }
finally { $rng.Dispose(); [Array]::Clear($key, 0, $key.Length) }
```

## 開發模式

先初始化資料庫並設定環境變數。請在未啟動正式部署的工作副本執行。後端僅綁定 loopback。

```powershell
Set-Location backend
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:SERVER_ADDRESS = '127.0.0.1'
.\mvnw.cmd spring-boot:run
```

另開不含 DB 或 JWT 憑證的終端機，執行以下命令並使用 Vite 顯示的本機網址。`/api` 會代理至 `http://127.0.0.1:8080`。

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run dev
```

<a id="offline"></a>

## 離線測試與建置

請在獨立副本或已停止部署的目錄執行，以免覆蓋使用中的 JAR 或 dist。首次執行須能下載依賴，已快取時可分別加上 `-o`、`--offline`。一般 Maven 測試不會執行 `*IT`。

```powershell
Push-Location backend
try { .\mvnw.cmd -B -ntp clean package } finally { Pop-Location }
Push-Location frontend
try { npm.cmd ci; if ($LASTEXITCODE -eq 0) { npm.cmd run build } } finally { Pop-Location }
```

產物在 `backend/target/backend-0.0.1-SNAPSHOT.jar` 與 `frontend/dist/`。單元測試涵蓋 BCrypt、JWT、權限、Auth、文章、留言、錯誤映射及 UTF-16 邊界。可用 5,000 個補充平面字元檢查文章計數，再多一個空白應顯示超限並阻止送出。

## SQL Server 整合測試

**只使用 SocialMedia_Test。** 測試會建立真實資料，`02_ResetTestDatabase.sql` 將刪除此測試庫的全部業務資料。先確認這是專用測試庫，且沒有其他人正在使用。測試程式沒有管理員權限。

1. 先完成 Login 建立。管理員在 SSMS 依序執行 `DB/test/01_SetupTestDatabase.sql`、`DB/test/02_ResetTestDatabase.sql`、`DB/test/03_EnableDeleteFailure.sql`。只在可清空的專用測試庫使用 reset。測試版 DDL 與 SP 應和正式腳本同步維護。
2. 在獨立 PowerShell 設定上列 DB 帳密與 JWT 金鑰，清除自訂 datasource 覆寫後執行下列命令。

```powershell
$env:DB_NAME = 'SocialMedia_Test'
Push-Location backend
try { .\mvnw.cmd -B -ntp "-Dtest=DatabaseConnectionIT,AuthIntegrationIT,PostCommentIntegrationIT" test }
finally { Pop-Location; Remove-Item Env:DB_NAME -ErrorAction SilentlyContinue }
```

3. `AuthIntegrationIT` 驗證雜湊及測試交易回滾。`PostCommentIntegrationIT` 不包外層交易，測試兩位會員的寫入與權限；另以標記文章在刪除留言後觸發 51042，驗證文章與留言全部保留。
4. 無論成功或失敗，管理員均須先執行 `DB/test/04_DisableDeleteFailure.sql`，再執行 `DB/test/02_ResetTestDatabase.sql` 清理該測試庫。不要對正式庫安裝測試 Trigger。

<a id="deployment"></a>

## Windows 本機正式建置部署

1. 依 [Nginx Windows 官方說明](https://nginx.org/en/docs/windows.html) 解壓 Nginx，設定 `NGINX_HOME` 及 `JAVA_HOME`。SQL Server 應只監聽 `127.0.0.1:1433`（可另有 `::1`）。確認 80、8080 未被占用。部署僅供本機使用。
2. 先完成資料庫初始化或遷移。使用已設定環境變數且允許執行本機腳本的 PowerShell。既有部署需先取得停機許可並安排維護時段，勿覆蓋使用中的產物。`build.ps1` 會執行 npm ci、Vite build 和 Maven clean package。
3. 依序執行，任一步失敗即停止。`-CheckOnly` 執行 nginx -t，不會啟動服務。

```powershell
.\deploy\build.ps1
.\deploy\start.ps1 -CheckOnly
.\deploy\start.ps1
.\deploy\status.ps1
```

入口為 `http://127.0.0.1/`。Nginx 使用 `frontend/dist`，透過 SPA fallback 支援直接重新整理 `/login` 與 `/register`。index.html 不快取，帶 hash 的靜態檔案可快取一年。部署不使用 Vite dev server。`deploy/run` 的日誌與 PID 狀態不應上傳。

### 驗證與維護

請使用有文章的本機環境。`verify.ps1` 會檢查路由、快取、敏感檔案防護、讀取文章與留言、會員登入及 Bearer 轉發。它使用無效文章請求驗證 401 和 400，避免新增資料。

```powershell
$env:VERIFY_PHONE = Read-Host 'Member phone'
$env:VERIFY_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Member password' -AsSecureString)).Password
try { .\deploy\verify.ps1 } finally { Remove-Item Env:VERIFY_PHONE,Env:VERIFY_PASSWORD -ErrorAction SilentlyContinue }
```

**選用的 413／429 檢查**：僅在獨立驗收部署執行，不要對共用服務執行。使用 Node.js 24，傳送空白或缺少欄位的請求，不使用真實帳密。先讓額度恢復至少 45 秒。預期超過 256 KiB 回 413，兩個端點各自快速送出 11 次時，預期先回 400，超額後回 429。測試後待額度恢復再登入。

```powershell
@'
const post = (path, body) => fetch("http://127.0.0.1/api/" + path, {
  method: "POST", headers: { "Content-Type": "application/json" }, body
})
const large = await post("posts", " ".repeat(262145))
console.log("oversize", large.status)
if (large.status !== 413) process.exitCode = 1
for (const path of ["auth/login", "auth/register"]) {
  const codes = []
  for (let i = 0; i < 11; i++) codes.push((await post(path, "{}")).status)
  console.log(path, codes)
  if (codes[0] !== 400 || !codes.includes(429)) process.exitCode = 1
}
'@ | node --input-type=module
```

只有取得停機許可時才執行 `.\deploy\stop.ps1`。此腳本依本專案的程序狀態關閉 Nginx 和 JVM，SQL Server 繼續運作。其他細節見 [部署操作手冊](deploy/README.md)。

## 已知限制與後續改善

- 此部署使用本機 HTTP、SQL Server 加密連線及本機信任伺服器憑證設定。對外開放前需配置 HTTPS、可信 SQL 憑證、秘密管理與完整的存取控制。
- 文章和留言目前一次讀取全部，資料量增加時可加入游標分頁。圖片欄位為預留用途。
- JWT 無 refresh token，登出清除用戶端狀態，已發出的 token 仍有原有效期。後續可評估撤銷機制和帳號層限流。
- 可逐步降低 Business 對 Presentation DTO 的依賴，並補上自動化瀏覽器回歸測試。

## AI 協作說明

開發者訂定需求與架構限制、管理本機環境及資料庫、執行實機驗收並提供截圖。ChatGPT／Codex 協助設計與撰寫前後端程式、SQL、測試、部署腳本及文件，也參與除錯與程式碼審查。測試統計以實際報告為準。
