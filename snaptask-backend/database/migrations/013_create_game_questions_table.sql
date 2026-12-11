-- ==============================================================================
-- SnapTask Migration 013: Database-Driven Game Questions & Visual Puzzles
-- ==============================================================================

USE `snaptask_db`;

CREATE TABLE IF NOT EXISTS `game_questions` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `external_key` VARCHAR(64) NOT NULL,
    `game_type` ENUM(
        'picture_puzzles',
        'general_knowledge',
        'logical_reasoning',
        'riddles',
        'pattern_recognition',
        'ai_related',
        'odd_one_out',
        'missing_piece',
        'guess_object',
        'image_identification'
    ) NOT NULL,
    `visual_subtype` VARCHAR(32) NULL,
    `title` VARCHAR(255) NOT NULL,
    `description` TEXT NOT NULL,
    `options_json` JSON NOT NULL,
    `correct_answer` VARCHAR(255) NOT NULL,
    `explanation` TEXT NOT NULL,
    `difficulty` ENUM('easy', 'medium', 'hard') NOT NULL DEFAULT 'medium',
    `image_ref` VARCHAR(255) NULL,
    `visual_config_json` JSON NULL,
    `is_active` TINYINT(1) NOT NULL DEFAULT 1,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_game_questions_external_key` (`external_key`),
    INDEX `idx_gq_type_diff_active` (`game_type`, `difficulty`, `is_active`),
    INDEX `idx_gq_subtype_active` (`visual_subtype`, `is_active`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
