-- Migration: 013_auth_otp_and_email_verification.sql
-- Adds email verification tracking to users and secure hashed OTP storage for
-- account verification and forgot-password workflows.

ALTER TABLE `users`
    ADD COLUMN `email_verified_at` DATETIME NULL AFTER `status`;

-- Preserve access for existing already-registered users created before email OTP verification
UPDATE `users`
SET `email_verified_at` = COALESCE(`created_at`, CURRENT_TIMESTAMP)
WHERE `email_verified_at` IS NULL;

CREATE TABLE IF NOT EXISTS `auth_otps` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT UNSIGNED NULL,
    `email` VARCHAR(255) NOT NULL,
    `purpose` ENUM('email_verification', 'password_reset') NOT NULL,
    `otp_hash` VARCHAR(255) NOT NULL,
    `reset_token_hash` VARCHAR(255) NULL,
    `attempts` TINYINT UNSIGNED NOT NULL DEFAULT 0,
    `max_attempts` TINYINT UNSIGNED NOT NULL DEFAULT 5,
    `expires_at` DATETIME NOT NULL,
    `reset_expires_at` DATETIME NULL,
    `verified_at` DATETIME NULL,
    `used_at` DATETIME NULL,
    `ip_address` VARCHAR(45) NULL,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_auth_otps_email_purpose` (`email`, `purpose`),
    INDEX `idx_auth_otps_expires_at` (`expires_at`),
    CONSTRAINT `fk_auth_otps_user`
        FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
