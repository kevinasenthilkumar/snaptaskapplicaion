-- ==============================================================================
-- SnapTask Migration 012: User Puzzle History (Tracks served & completed puzzles to prevent repeats)
-- ==============================================================================

USE `snaptask_db`;

CREATE TABLE IF NOT EXISTS `user_puzzle_history` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT UNSIGNED NOT NULL,
    `session_id` BIGINT UNSIGNED NULL,
    `puzzle_id` VARCHAR(128) NOT NULL,
    `puzzle_type` VARCHAR(64) NOT NULL,
    `difficulty` VARCHAR(32) NOT NULL DEFAULT 'medium',
    `is_completed` TINYINT(1) NOT NULL DEFAULT 0,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `completed_at` TIMESTAMP NULL,
    PRIMARY KEY (`id`),
    INDEX `idx_user_puzzle_history_user` (`user_id`, `created_at`),
    INDEX `idx_user_puzzle_history_puzzle` (`user_id`, `puzzle_id`),
    CONSTRAINT `fk_user_puzzle_history_user`
        FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
