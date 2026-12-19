-- SSMS admin only. Run the whole file in a fresh session.
USE [master];
IF @@TRANCOUNT <> 0 OR (2 & @@OPTIONS) = 2 OR SUSER_ID(N'social_media_app') IS NULL
    THROW 51000, 'Existing application login and autocommit required.', 1;
IF DB_ID(N'SocialMedia_Test') IS NULL
    EXEC(N'CREATE DATABASE [SocialMedia_Test]');
GO

USE [SocialMedia_Test];
IF DB_NAME() <> N'SocialMedia_Test' OR @@TRANCOUNT <> 0 OR (2 & @@OPTIONS) = 2
    THROW 51000, 'Expected SocialMedia_Test and a fresh autocommit session.', 1;
SET XACT_ABORT ON;
IF SUSER_ID(N'social_media_app') IS NULL
    THROW 51000, 'Application login is missing.', 1;

-- Snapshot of DB/02, 03 and 04, excluding their USE and GO directives.
BEGIN TRY
    BEGIN TRANSACTION;
    EXEC [SocialMedia_Test].sys.sp_executesql N'
-- =============================================
-- Users：使用者
-- =============================================
IF OBJECT_ID(N''dbo.Users'', N''U'') IS NULL
BEGIN
    CREATE TABLE dbo.Users (
        user_id BIGINT IDENTITY(1,1) NOT NULL,
        username NVARCHAR(50) NOT NULL,
        phone_number VARCHAR(20) NOT NULL,
        email NVARCHAR(254) NOT NULL,
        password_hash VARCHAR(255) NOT NULL,
        cover_image NVARCHAR(500) NULL,
        biography NVARCHAR(500) NULL,
        created_at DATETIME2 NOT NULL
            DEFAULT SYSUTCDATETIME(),
        updated_at DATETIME2 NOT NULL
            DEFAULT SYSUTCDATETIME(),

        CONSTRAINT PK_Users PRIMARY KEY (user_id),
        CONSTRAINT UQ_Users_PhoneNumber UNIQUE (phone_number),
        CONSTRAINT UQ_Users_Email UNIQUE (email)
    );
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
-- =============================================
-- Posts：文章
-- =============================================
IF OBJECT_ID(N''dbo.Posts'', N''U'') IS NULL
BEGIN
    CREATE TABLE dbo.Posts (
        post_id BIGINT IDENTITY(1,1) NOT NULL,
        user_id BIGINT NOT NULL,
        content NVARCHAR(MAX) NOT NULL,
        image NVARCHAR(500) NULL,
        created_at DATETIME2 NOT NULL
            DEFAULT SYSUTCDATETIME(),
        updated_at DATETIME2 NOT NULL
            DEFAULT SYSUTCDATETIME(),

        CONSTRAINT PK_Posts PRIMARY KEY (post_id),
        CONSTRAINT FK_Posts_Users FOREIGN KEY (user_id)
            REFERENCES dbo.Users(user_id)
    );
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
-- =============================================
-- Comments：留言
-- =============================================
IF OBJECT_ID(N''dbo.Comments'', N''U'') IS NULL
BEGIN
    CREATE TABLE dbo.Comments (
        comment_id BIGINT IDENTITY(1,1) NOT NULL,
        user_id BIGINT NOT NULL,
        post_id BIGINT NOT NULL,
        content NVARCHAR(1000) NOT NULL,
        created_at DATETIME2 NOT NULL
            DEFAULT SYSUTCDATETIME(),

        CONSTRAINT PK_Comments PRIMARY KEY (comment_id),
        CONSTRAINT FK_Comments_Users FOREIGN KEY (user_id)
            REFERENCES dbo.Users(user_id),
        CONSTRAINT FK_Comments_Posts FOREIGN KEY (post_id)
            REFERENCES dbo.Posts(post_id)
    );
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = ''IX_Posts_CreatedAt''
      AND object_id = OBJECT_ID(''dbo.Posts'')
)
BEGIN
    CREATE INDEX IX_Posts_CreatedAt
    ON dbo.Posts (created_at DESC, post_id DESC);
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = ''IX_Posts_UserId''
      AND object_id = OBJECT_ID(''dbo.Posts'')
)
BEGIN
    CREATE INDEX IX_Posts_UserId
    ON dbo.Posts (user_id);
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = ''IX_Comments_PostId_CreatedAt''
      AND object_id = OBJECT_ID(''dbo.Comments'')
)
BEGIN
    CREATE INDEX IX_Comments_PostId_CreatedAt
    ON dbo.Comments (post_id, created_at, comment_id);
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = ''IX_Comments_UserId''
      AND object_id = OBJECT_ID(''dbo.Comments'')
)
BEGIN
    CREATE INDEX IX_Comments_UserId
    ON dbo.Comments (user_id);
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
-- 註冊使用者
CREATE OR ALTER PROCEDURE dbo.USP_User_Register
    @Username NVARCHAR(50),
    @PhoneNumber VARCHAR(20),
    @Email NVARCHAR(254),
    @PasswordHash VARCHAR(255)
AS
BEGIN
    SET NOCOUNT ON;

    INSERT INTO dbo.Users (
        username,
        phone_number,
        email,
        password_hash
    )
    OUTPUT INSERTED.user_id
    VALUES (
        @Username,
        @PhoneNumber,
        @Email,
        @PasswordHash
    );
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
-- 透過手機號碼取得登入資訊
CREATE OR ALTER PROCEDURE dbo.USP_User_GetByPhone
    @PhoneNumber VARCHAR(20)
AS
BEGIN
    SET NOCOUNT ON;

    SELECT
        user_id,
        username,
        phone_number,
        password_hash
    FROM dbo.Users
    WHERE phone_number = @PhoneNumber;
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
-- 查詢使用者公開資訊
CREATE OR ALTER PROCEDURE dbo.USP_User_GetById
    @UserId BIGINT
AS
BEGIN
    SET NOCOUNT ON;

    SELECT
        user_id,
        username,
        cover_image,
        biography,
        created_at
    FROM dbo.Users
    WHERE user_id = @UserId;
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
-- 新增文章
CREATE OR ALTER PROCEDURE dbo.USP_Post_Create
    @UserId BIGINT,
    @Content NVARCHAR(MAX),
    @Image NVARCHAR(500) = NULL
AS
BEGIN
    SET NOCOUNT ON;

    -- NVARCHAR uses two bytes per UTF-16 code unit, including trailing spaces.
    IF DATALENGTH(@Content) > 20000
        THROW 50002, ''Post content exceeds 10000 UTF-16 code units.'', 1;

    INSERT INTO dbo.Posts (
        user_id,
        content,
        image
    )
    OUTPUT INSERTED.post_id
    VALUES (
        @UserId,
        @Content,
        @Image
    );
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
-- 查詢所有文章
CREATE OR ALTER PROCEDURE dbo.USP_Post_GetAll
AS
BEGIN
    SET NOCOUNT ON;

    SELECT
        P.post_id,
        P.user_id,
        U.username,
        U.cover_image,
        P.content,
        P.image,
        P.created_at,
        P.updated_at
    FROM dbo.Posts P
    INNER JOIN dbo.Users U
        ON P.user_id = U.user_id
    ORDER BY P.created_at DESC, P.post_id DESC;
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
-- 查詢單篇文章
CREATE OR ALTER PROCEDURE dbo.USP_Post_GetById
    @PostId BIGINT
AS
BEGIN
    SET NOCOUNT ON;

    SELECT
        P.post_id,
        P.user_id,
        U.username,
        U.cover_image,
        P.content,
        P.image,
        P.created_at,
        P.updated_at
    FROM dbo.Posts P
    INNER JOIN dbo.Users U
        ON P.user_id = U.user_id
    WHERE P.post_id = @PostId;
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
-- 修改文章
CREATE OR ALTER PROCEDURE dbo.USP_Post_Update
    @PostId BIGINT,
    @UserId BIGINT,
    @Content NVARCHAR(MAX),
    @Image NVARCHAR(500) = NULL
AS
BEGIN
    SET NOCOUNT ON;

    -- NVARCHAR uses two bytes per UTF-16 code unit, including trailing spaces.
    IF DATALENGTH(@Content) > 20000
        THROW 50002, ''Post content exceeds 10000 UTF-16 code units.'', 1;

    UPDATE dbo.Posts
    SET
        content = @Content,
        image = @Image,
        updated_at = SYSUTCDATETIME()
    WHERE post_id = @PostId
      AND user_id = @UserId;

    IF @@ROWCOUNT = 0
        THROW 50001, ''Post not found or access denied.'', 1;
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
CREATE OR ALTER PROCEDURE dbo.USP_Post_Delete
    @PostId BIGINT,
    @UserId BIGINT
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    BEGIN TRY
        BEGIN TRANSACTION;

        IF NOT EXISTS (
            SELECT 1
            FROM dbo.Posts WITH (XLOCK, HOLDLOCK)
            WHERE post_id = @PostId
              AND user_id = @UserId
        )
        BEGIN
            THROW 50001, ''Post not found or access denied.'', 1;
        END;

        DELETE FROM dbo.Comments
        WHERE post_id = @PostId;

        DELETE FROM dbo.Posts
        WHERE post_id = @PostId
          AND user_id = @UserId;

        COMMIT TRANSACTION;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0
            ROLLBACK TRANSACTION;

        THROW;
    END CATCH;
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
-- 新增留言
CREATE OR ALTER PROCEDURE dbo.USP_Comment_Create
    @UserId BIGINT,
    @PostId BIGINT,
    @Content NVARCHAR(1000)
AS
BEGIN
    SET NOCOUNT ON;

    INSERT INTO dbo.Comments (
        user_id,
        post_id,
        content
    )
    OUTPUT INSERTED.comment_id
    VALUES (
        @UserId,
        @PostId,
        @Content
    );
END;
';

    EXEC [SocialMedia_Test].sys.sp_executesql N'
-- 查詢指定文章的留言
CREATE OR ALTER PROCEDURE dbo.USP_Comment_GetByPostId
    @PostId BIGINT
AS
BEGIN
    SET NOCOUNT ON;

    SELECT
        C.comment_id,
        C.user_id,
        C.post_id,
        U.username,
        U.cover_image,
        C.content,
        C.created_at
    FROM dbo.Comments C
    INNER JOIN dbo.Users U
        ON C.user_id = U.user_id
    WHERE C.post_id = @PostId
    ORDER BY C.created_at ASC, C.comment_id ASC;
END;
';

    IF DATABASE_PRINCIPAL_ID(N'social_media_app') IS NULL
        CREATE USER [social_media_app] FOR LOGIN [social_media_app];
    IF NOT EXISTS (SELECT 1 FROM sys.database_principals
                   WHERE name = N'social_media_app' AND sid = SUSER_SID(N'social_media_app'))
        THROW 51000, 'Unexpected application user mapping.', 1;

    EXEC [SocialMedia_Test].sys.sp_executesql N'
    GRANT EXECUTE ON OBJECT::dbo.USP_User_Register TO [social_media_app];
    GRANT EXECUTE ON OBJECT::dbo.USP_User_GetByPhone TO [social_media_app];
    GRANT EXECUTE ON OBJECT::dbo.USP_User_GetById TO [social_media_app];
    GRANT EXECUTE ON OBJECT::dbo.USP_Post_Create TO [social_media_app];
    GRANT EXECUTE ON OBJECT::dbo.USP_Post_GetAll TO [social_media_app];
    GRANT EXECUTE ON OBJECT::dbo.USP_Post_GetById TO [social_media_app];
    GRANT EXECUTE ON OBJECT::dbo.USP_Post_Update TO [social_media_app];
    GRANT EXECUTE ON OBJECT::dbo.USP_Post_Delete TO [social_media_app];
    GRANT EXECUTE ON OBJECT::dbo.USP_Comment_Create TO [social_media_app];
    GRANT EXECUTE ON OBJECT::dbo.USP_Comment_GetByPostId TO [social_media_app];';
    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
