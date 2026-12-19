-- 僅供本機開發。Alice、Bob 為示範帳號，請勿在正式環境使用。
-- 在 SSMS 選取 SocialMedia 後執行整份腳本。執行者需有 SELECT 與 EXECUTE 權限。
IF DB_NAME() <> N'SocialMedia'
    THROW 51100, 'Select SocialMedia before running the local demo seed.', 1;
IF @@TRANCOUNT <> 0 OR (2 & @@OPTIONS) = 2
    THROW 51101, 'Run in a fresh autocommit session.', 1;

SET NOCOUNT ON;
SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;

    -- 只沿用姓名、電話與信箱皆相符的帳號。既有密碼及個人資料一律保留。
    DECLARE @Alice BIGINT, @Bob BIGINT;

    IF NOT EXISTS (SELECT 1 FROM dbo.Users WITH (UPDLOCK, HOLDLOCK)
                   WHERE phone_number = '0900000001' OR email = N'alice@example.com')
        EXEC dbo.USP_User_Register
            @Username = N'Alice', @PhoneNumber = '0900000001', @Email = N'alice@example.com',
            @PasswordHash = '$2a$12$GKKv2w/UT6oUR.zJj9xjW.pDiSuK5w9XCf4RkBGWzm5gccXMU7eFe';

    SELECT @Alice = user_id FROM dbo.Users
    WHERE phone_number = '0900000001' AND email = N'alice@example.com' AND username = N'Alice';

    IF @Alice IS NULL
        THROW 51102, 'Alice demo identity conflicts with an existing account.', 1;

    IF NOT EXISTS (SELECT 1 FROM dbo.Users WITH (UPDLOCK, HOLDLOCK)
                   WHERE phone_number = '0900000002' OR email = N'bob@example.com')
        EXEC dbo.USP_User_Register
            @Username = N'Bob', @PhoneNumber = '0900000002', @Email = N'bob@example.com',
            @PasswordHash = '$2a$12$CAz.EL1x/SH/M2FRsS9f/uS51IYwzPDvh9E3Vve2/P6CSm7q.y5YC';

    SELECT @Bob = user_id FROM dbo.Users
    WHERE phone_number = '0900000002' AND email = N'bob@example.com' AND username = N'Bob';

    IF @Bob IS NULL
        THROW 51103, 'Bob demo identity conflicts with an existing account.', 1;

    -- 每篇文章搭配另一位使用者的一則留言。
    DECLARE @Demo TABLE (
        seq INT PRIMARY KEY,
        author_id BIGINT,
        post_text NVARCHAR(1000),
        commenter_id BIGINT,
        reply NVARCHAR(1000)
    );
    INSERT INTO @Demo VALUES
        (1, @Alice, N'今天沿著淡水河騎到關渡，剛好看到夕陽把河面染成金色。下次想再往八里騎！',
            @Bob, N'算我一份！回程可以搭渡輪，順便去老街吃雙胞胎。'),
        (2, @Bob, N'第一次用手沖壺泡咖啡，喝起來有點苦。大家都用幾度的水？',
            @Alice, N'我習慣用九十度左右的水。也可以試著把豆子磨粗一點。'),
        (3, @Alice, N'陽台的九層塔終於長出新葉了！今晚想做青醬義大利麵，有人試過用腰果代替松子嗎？',
            @Bob, N'我試過，先把腰果稍微烤香再打成醬，口感很滑順。');

    DECLARE @Seq INT = 1, @Author BIGINT, @Commenter BIGINT, @PostId BIGINT,
            @Text NVARCHAR(1000), @Reply NVARCHAR(1000);
    WHILE EXISTS (SELECT 1 FROM @Demo WHERE seq = @Seq)
    BEGIN
        SELECT @Author = author_id, @Text = post_text, @Commenter = commenter_id, @Reply = reply
        FROM @Demo WHERE seq = @Seq;

        SELECT @PostId = MIN(post_id)
        FROM dbo.Posts WITH (UPDLOCK, HOLDLOCK)
        WHERE user_id = @Author AND content = @Text;

        IF @PostId IS NULL
        BEGIN
            EXEC dbo.USP_Post_Create @UserId = @Author, @Content = @Text, @Image = NULL;
            SELECT @PostId = MIN(post_id) FROM dbo.Posts
            WHERE user_id = @Author AND content = @Text;
            IF @PostId IS NULL
                THROW 51104, 'Could not resolve the demo post.', 1;
        END;

        IF NOT EXISTS (SELECT 1 FROM dbo.Comments WITH (UPDLOCK, HOLDLOCK)
                       WHERE post_id = @PostId AND user_id = @Commenter AND content = @Reply)
            EXEC dbo.USP_Comment_Create @UserId = @Commenter, @PostId = @PostId, @Content = @Reply;

        SET @Seq += 1;
    END;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
