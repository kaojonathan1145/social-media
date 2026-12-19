USE SocialMedia;
GO

-- =============================================
-- Users：使用者
-- =============================================
IF OBJECT_ID(N'dbo.Users', N'U') IS NULL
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
GO

-- =============================================
-- Posts：文章
-- =============================================
IF OBJECT_ID(N'dbo.Posts', N'U') IS NULL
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
GO

-- =============================================
-- Comments：留言
-- =============================================
IF OBJECT_ID(N'dbo.Comments', N'U') IS NULL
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
GO