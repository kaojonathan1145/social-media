-- Run as a database administrator, after 01-04. This script never provisions a login.
USE [SocialMedia];
IF DB_NAME() <> N'SocialMedia' OR @@TRANCOUNT <> 0 OR (2 & @@OPTIONS) = 2
    THROW 51200, 'Use a fresh autocommit session in SocialMedia.', 1;

IF NOT EXISTS (SELECT 1 FROM sys.sql_logins WHERE name = N'social_media_app' AND is_disabled = 0)
    THROW 51201, 'Ask an administrator to provision an enabled SQL login social_media_app separately. See README.md.', 1;
IF IS_SRVROLEMEMBER(N'sysadmin', N'social_media_app') <> 0
    OR SUSER_SID(N'social_media_app') = (SELECT owner_sid FROM sys.databases WHERE database_id = DB_ID())
    THROW 51202, 'The application login must not be sysadmin or the database owner.', 1;

SET XACT_ABORT ON;
BEGIN TRY
    BEGIN TRANSACTION;

    IF DATABASE_PRINCIPAL_ID(N'social_media_app') IS NULL
        CREATE USER [social_media_app] FOR LOGIN [social_media_app];
    IF NOT EXISTS (SELECT 1 FROM sys.database_principals
                   WHERE name = N'social_media_app' AND type = 'S' AND sid = SUSER_SID(N'social_media_app'))
        THROW 51203, 'Unexpected user mapping. Review the database principal before continuing.', 1;

    IF DATABASE_PRINCIPAL_ID(N'app_executor') IS NULL
        CREATE ROLE [app_executor] AUTHORIZATION [dbo];
    DECLARE @role INT = DATABASE_PRINCIPAL_ID(N'app_executor');
    DECLARE @app INT = DATABASE_PRINCIPAL_ID(N'social_media_app');
    IF NOT EXISTS (SELECT 1 FROM sys.database_principals WHERE principal_id = @role AND type = 'R')
        THROW 51204, 'app_executor must be a dedicated database role.', 1;
    IF EXISTS (SELECT 1 FROM sys.database_role_members
               WHERE (role_principal_id = @role AND member_principal_id <> @app)
                  OR (member_principal_id IN (@app, @role) AND role_principal_id <> @role))
        THROW 51205, 'Unexpected role memberships. Review them before migrating this dedicated role.', 1;

    -- Only revoke the legacy ordinary grant. Never cascade or remove an explicit DENY.
    IF EXISTS (SELECT 1 FROM sys.database_permissions
               WHERE grantee_principal_id IN (@role, @app)
                 AND permission_name = N'EXECUTE' AND state IN ('D', 'W'))
        THROW 51207, 'Review explicit EXECUTE denials or delegation rights before migration.', 1;
    IF EXISTS (SELECT 1 FROM sys.database_permissions
               WHERE class = 3 AND major_id = SCHEMA_ID(N'dbo') AND grantee_principal_id = @role
                 AND permission_name = N'EXECUTE' AND state = 'G')
        REVOKE EXECUTE ON SCHEMA::dbo FROM [app_executor];

    GRANT EXECUTE ON OBJECT::dbo.USP_User_Register TO [app_executor];
    GRANT EXECUTE ON OBJECT::dbo.USP_User_GetByPhone TO [app_executor];
    GRANT EXECUTE ON OBJECT::dbo.USP_User_GetById TO [app_executor];
    GRANT EXECUTE ON OBJECT::dbo.USP_Post_Create TO [app_executor];
    GRANT EXECUTE ON OBJECT::dbo.USP_Post_GetAll TO [app_executor];
    GRANT EXECUTE ON OBJECT::dbo.USP_Post_GetById TO [app_executor];
    GRANT EXECUTE ON OBJECT::dbo.USP_Post_Update TO [app_executor];
    GRANT EXECUTE ON OBJECT::dbo.USP_Post_Delete TO [app_executor];
    GRANT EXECUTE ON OBJECT::dbo.USP_Comment_Create TO [app_executor];
    GRANT EXECUTE ON OBJECT::dbo.USP_Comment_GetByPostId TO [app_executor];

    IF NOT EXISTS (SELECT 1 FROM sys.database_role_members
                   WHERE role_principal_id = @role AND member_principal_id = @app)
        ALTER ROLE [app_executor] ADD MEMBER [social_media_app];

    -- Fail closed on unexpected grants instead of silently changing unrelated permissions.
    IF EXISTS (
        SELECT 1 FROM sys.database_permissions
        WHERE grantee_principal_id IN (@role, @app) AND state IN ('G', 'W')
          AND NOT (class = 0 AND permission_name = N'CONNECT' AND state = 'G')
          AND NOT (class = 1 AND permission_name = N'EXECUTE' AND state = 'G'
                   AND OBJECT_SCHEMA_NAME(major_id) = N'dbo'
                   AND OBJECT_NAME(major_id) IN (
                       N'USP_User_Register',
                       N'USP_User_GetByPhone',
                       N'USP_User_GetById',
                       N'USP_Post_Create',
                       N'USP_Post_GetAll',
                       N'USP_Post_GetById',
                       N'USP_Post_Update',
                       N'USP_Post_Delete',
                       N'USP_Comment_Create',
                       N'USP_Comment_GetByPostId'))
    )
        THROW 51206, 'Unexpected application grants. Review effective permissions before deploying.', 1;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
