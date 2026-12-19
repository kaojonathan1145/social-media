USE SocialMedia;
GO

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
GO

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
GO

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
GO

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
        THROW 50002, 'Post content exceeds 10000 UTF-16 code units.', 1;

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
GO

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
GO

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
GO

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
        THROW 50002, 'Post content exceeds 10000 UTF-16 code units.', 1;

    UPDATE dbo.Posts
    SET
        content = @Content,
        image = @Image,
        updated_at = SYSUTCDATETIME()
    WHERE post_id = @PostId
      AND user_id = @UserId;

    IF @@ROWCOUNT = 0
        THROW 50001, 'Post not found or access denied.', 1;
END;
GO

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
            THROW 50001, 'Post not found or access denied.', 1;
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
GO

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
GO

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
GO
