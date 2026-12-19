-- SSMS admin only. Safe to repeat.
USE [SocialMedia_Test];
IF DB_NAME() <> N'SocialMedia_Test' OR @@TRANCOUNT <> 0 OR (2 & @@OPTIONS) = 2
    THROW 51000, 'Expected SocialMedia_Test and a fresh autocommit session.', 1;
SET XACT_ABORT ON;
DROP TRIGGER IF EXISTS dbo.TR_IT_PostDeleteRollback;
GO
