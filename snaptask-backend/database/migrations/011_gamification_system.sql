-- ==============================================================================
-- SnapTask Migration 011: Gamification System (Game Zone, Cleanup & Puzzle Challenges, Daily Streak)
-- ==============================================================================

USE `snaptask_db`;

-- 1. Game Sessions (Tracks every play session for Cleanup or Puzzle)
CREATE TABLE IF NOT EXISTS `game_sessions` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT UNSIGNED NOT NULL,
    `game_type` ENUM('CLEANUP', 'PUZZLE') NOT NULL,
    `status` ENUM('IN_PROGRESS', 'COMPLETED', 'ABANDONED') NOT NULL DEFAULT 'IN_PROGRESS',
    `total_items` INT NOT NULL DEFAULT 5,
    `completed_items` INT NOT NULL DEFAULT 0,
    `score` INT NOT NULL DEFAULT 0,
    `started_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `completed_at` TIMESTAMP NULL,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_game_sessions_user_status` (`user_id`, `status`),
    INDEX `idx_game_sessions_game_type` (`game_type`),
    CONSTRAINT `fk_game_sessions_user`
        FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Cleanup Game Decisions (Records KEEP or DELETE decisions for real screenshots)
CREATE TABLE IF NOT EXISTS `cleanup_game_decisions` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `session_id` BIGINT UNSIGNED NOT NULL,
    `screenshot_id` BIGINT UNSIGNED NULL,
    `local_uri` VARCHAR(500) NULL,
    `decision` ENUM('KEEP', 'DELETE') NOT NULL,
    `operation_status` ENUM('SUCCESS', 'FAILED', 'CANCELLED') NOT NULL DEFAULT 'SUCCESS',
    `decided_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_cleanup_decisions_session` (`session_id`),
    CONSTRAINT `fk_cleanup_decisions_session`
        FOREIGN KEY (`session_id`) REFERENCES `game_sessions` (`id`)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Puzzle Game Results (Records puzzle completion metrics)
CREATE TABLE IF NOT EXISTS `puzzle_game_results` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `session_id` BIGINT UNSIGNED NOT NULL,
    `puzzle_type` VARCHAR(64) NOT NULL,
    `difficulty` VARCHAR(32) NOT NULL DEFAULT 'medium',
    `question_count` INT NOT NULL DEFAULT 5,
    `correct_answers` INT NOT NULL DEFAULT 0,
    `incorrect_answers` INT NOT NULL DEFAULT 0,
    `score` INT NOT NULL DEFAULT 0,
    `completed_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_puzzle_results_session` (`session_id`),
    CONSTRAINT `fk_puzzle_results_session`
        FOREIGN KEY (`session_id`) REFERENCES `game_sessions` (`id`)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Game Streaks (Tracks current and all-time longest streak for each user)
CREATE TABLE IF NOT EXISTS `game_streaks` (
    `user_id` BIGINT UNSIGNED NOT NULL,
    `current_streak` INT NOT NULL DEFAULT 0,
    `longest_streak` INT NOT NULL DEFAULT 0,
    `last_completed_date` DATE NULL,
    `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`user_id`),
    CONSTRAINT `fk_game_streaks_user`
        FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Game Streak Days (Calendar log of completed days to prevent duplicate streak increments)
CREATE TABLE IF NOT EXISTS `game_streak_days` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT UNSIGNED NOT NULL,
    `completion_date` DATE NOT NULL,
    `qualifying_game_type` ENUM('CLEANUP', 'PUZZLE') NOT NULL,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_streak_user_date` (`user_id`, `completion_date`),
    INDEX `idx_streak_days_user` (`user_id`),
    CONSTRAINT `fk_streak_days_user`
        FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
