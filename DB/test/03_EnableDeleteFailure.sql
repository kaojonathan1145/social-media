-- SSMS admin only. Remove with 04 even if the test fails.
USE [SocialMedia_Test];
IF DB_NAME() <> N'SocialMedia_Test' OR @@TRANCOUNT <> 0 OR (2 & @@OPTIONS) = 2
    THROW 51000, 'Expected SocialMedia_Test and a fresh autocommit session.', 1;
SET XACT_ABORT ON;

EXEC [SocialMedia_Test].sys.sp_executesql N'
CREATE OR ALTER TRIGGER dbo.TR_IT_PostDeleteRollback ON dbo.Posts
AFTER DELETE
AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS (SELECT 1 FROM deleted WHERE content LIKE N''IT-ROLLBACK:%'')
    BEGIN
        IF EXISTS (SELECT 1 FROM dbo.Comments c JOIN deleted d ON d.post_id = c.post_id)
            THROW 51041, ''Comments were not deleted first.'', 1;
        THROW 51042, ''Injected post delete failure.'', 1;
    END;
END;';
GO
