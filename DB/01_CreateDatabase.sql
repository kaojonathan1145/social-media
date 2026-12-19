USE master;
GO

IF DB_ID(N'SocialMedia') IS NULL
BEGIN
    CREATE DATABASE SocialMedia;
END;
GO

USE SocialMedia;
GO

SELECT DB_NAME() AS DatabaseName;