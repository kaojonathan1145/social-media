USE SocialMedia;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'IX_Posts_CreatedAt'
      AND object_id = OBJECT_ID('dbo.Posts')
)
BEGIN
    CREATE INDEX IX_Posts_CreatedAt
    ON dbo.Posts (created_at DESC, post_id DESC);
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'IX_Posts_UserId'
      AND object_id = OBJECT_ID('dbo.Posts')
)
BEGIN
    CREATE INDEX IX_Posts_UserId
    ON dbo.Posts (user_id);
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'IX_Comments_PostId_CreatedAt'
      AND object_id = OBJECT_ID('dbo.Comments')
)
BEGIN
    CREATE INDEX IX_Comments_PostId_CreatedAt
    ON dbo.Comments (post_id, created_at, comment_id);
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'IX_Comments_UserId'
      AND object_id = OBJECT_ID('dbo.Comments')
)
BEGIN
    CREATE INDEX IX_Comments_UserId
    ON dbo.Comments (user_id);
END;
GO