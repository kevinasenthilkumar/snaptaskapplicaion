-- ==============================================================================
-- SnapTask Migration 010: Advanced AI Screenshot Intelligence
-- ==============================================================================

USE `snaptask_db`;

-- 1. Modify category column to support flexible canonical categories
ALTER TABLE `screenshots`
    MODIFY COLUMN `category` VARCHAR(64) NOT NULL DEFAULT 'Other';

-- 2. Add AI Intelligence Fields to screenshots table
ALTER TABLE `screenshots`
    ADD COLUMN `confidence` DECIMAL(5, 4) NOT NULL DEFAULT 0.0000 AFTER `classification_confidence`,
    ADD COLUMN `alternatives_json` JSON NULL AFTER `confidence`,
    ADD COLUMN `extracted_metadata_json` JSON NULL AFTER `extracted_location`,
    ADD COLUMN `summary` TEXT NULL AFTER `extracted_metadata_json`,
    ADD COLUMN `is_sensitive` TINYINT(1) NOT NULL DEFAULT 0 AFTER `summary`,
    ADD COLUMN `sensitive_types_json` JSON NULL AFTER `is_sensitive`,
    ADD COLUMN `duplicate_group_id` VARCHAR(64) NULL AFTER `perceptual_hash`,
    ADD COLUMN `user_corrected_category` VARCHAR(64) NULL AFTER `category`,
    ADD COLUMN `user_corrected_at` DATETIME NULL AFTER `user_corrected_category`;

-- 3. Create screenshot_embeddings table for semantic vector search
CREATE TABLE IF NOT EXISTS `screenshot_embeddings` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT UNSIGNED NOT NULL,
    `screenshot_id` BIGINT UNSIGNED NOT NULL,
    `vector_json` MEDIUMTEXT NOT NULL,
    `token_count` INT UNSIGNED NOT NULL DEFAULT 0,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_screenshot_embeddings_screenshot` (`screenshot_id`),
    INDEX `idx_screenshot_embeddings_user` (`user_id`),
    CONSTRAINT `fk_screenshot_embeddings_user`
        FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
        ON DELETE CASCADE,
    CONSTRAINT `fk_screenshot_embeddings_screenshot`
        FOREIGN KEY (`screenshot_id`) REFERENCES `screenshots` (`id`)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Create user_corrections table for training feedback loop
CREATE TABLE IF NOT EXISTS `user_corrections` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT UNSIGNED NOT NULL,
    `screenshot_id` BIGINT UNSIGNED NOT NULL,
    `original_prediction` VARCHAR(64) NOT NULL,
    `original_confidence` DECIMAL(5, 4) NOT NULL,
    `corrected_category` VARCHAR(64) NOT NULL,
    `ocr_text_snippet` TEXT NULL,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_user_corrections_user` (`user_id`),
    INDEX `idx_user_corrections_screenshot` (`screenshot_id`),
    CONSTRAINT `fk_user_corrections_user`
        FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
        ON DELETE CASCADE,
    CONSTRAINT `fk_user_corrections_screenshot`
        FOREIGN KEY (`screenshot_id`) REFERENCES `screenshots` (`id`)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
