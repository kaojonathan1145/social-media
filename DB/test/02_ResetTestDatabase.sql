-- SSMS admin only. Clears ALL fixture rows, including users. Stop tests first.
USE [SocialMedia_Test];
IF DB_NAME() <> N'SocialMedia_Test' OR @@TRANCOUNT <> 0 OR (2 & @@OPTIONS) = 2
    THROW 51000, 'Expected SocialMedia_Test and a fresh autocommit session.', 1;
SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;
    DROP TRIGGER IF EXISTS dbo.TR_IT_PostDeleteRollback;
    DELETE FROM [SocialMedia_Test].dbo.Comments;
    DELETE FROM [SocialMedia_Test].dbo.Posts;
    DELETE FROM [SocialMedia_Test].dbo.Users;
    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
