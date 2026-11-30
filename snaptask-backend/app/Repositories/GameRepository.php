<?php
declare(strict_types=1);

namespace App\Repositories;

use App\Core\Database;
use PDO;

class GameRepository
{
    private PDO $pdo;

    public function __construct()
    {
        $this->pdo = Database::getConnection();
    }

    public function createSession(int $userId, string $gameType, int $totalItems = 5): array
    {
        $stmt = $this->pdo->prepare('
            INSERT INTO game_sessions (user_id, game_type, status, total_items, completed_items, score, started_at)
            VALUES (?, ?, "IN_PROGRESS", ?, 0, 0, NOW())
        ');
        $stmt->execute([$userId, $gameType, $totalItems]);
        $id = (int)$this->pdo->lastInsertId();

        return $this->getSessionById($id, $userId) ?? [
            'id' => $id,
            'user_id' => $userId,
            'game_type' => $gameType,
            'status' => 'IN_PROGRESS',
            'total_items' => $totalItems,
            'completed_items' => 0,
            'score' => 0
        ];
    }

    public function getSessionById(int $sessionId, int $userId): ?array
    {
        $stmt = $this->pdo->prepare('
            SELECT * FROM game_sessions
            WHERE id = ? AND user_id = ?
            LIMIT 1
        ');
        $stmt->execute([$sessionId, $userId]);
        $res = $stmt->fetch(PDO::FETCH_ASSOC);
        return $res ?: null;
    }

    public function recordCleanupDecision(
        int $sessionId,
        ?int $screenshotId,
        ?string $localUri,
        string $decision,
        string $operationStatus = 'SUCCESS'
    ): int {
        $stmt = $this->pdo->prepare('
            INSERT INTO cleanup_game_decisions (session_id, screenshot_id, local_uri, decision, operation_status, decided_at)
            VALUES (?, ?, ?, ?, ?, NOW())
        ');
        $stmt->execute([$sessionId, $screenshotId, $localUri, $decision, $operationStatus]);

        // Increment completed items on session
        $updateStmt = $this->pdo->prepare('
            UPDATE game_sessions
            SET completed_items = completed_items + 1, updated_at = NOW()
            WHERE id = ?
        ');
        $updateStmt->execute([$sessionId]);

        return (int)$this->pdo->lastInsertId();
    }

    public function completeCleanupSession(int $sessionId, int $userId): ?array
    {
        $stmt = $this->pdo->prepare('
            UPDATE game_sessions
            SET status = "COMPLETED", completed_at = NOW(), updated_at = NOW()
            WHERE id = ? AND user_id = ?
        ');
        $stmt->execute([$sessionId, $userId]);

        return $this->getSessionById($sessionId, $userId);
    }

    public function recordPuzzleResult(
        int $sessionId,
        int $userId,
        string $puzzleType,
        string $difficulty,
        int $questionCount,
        int $correctAnswers,
        int $incorrectAnswers,
        int $score
    ): array {
        $stmt = $this->pdo->prepare('
            INSERT INTO puzzle_game_results 
            (session_id, puzzle_type, difficulty, question_count, correct_answers, incorrect_answers, score, completed_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, NOW())
        ');
        $stmt->execute([
            $sessionId,
            $puzzleType,
            $difficulty,
            $questionCount,
            $correctAnswers,
            $incorrectAnswers,
            $score
        ]);

        $updateStmt = $this->pdo->prepare('
            UPDATE game_sessions
            SET status = "COMPLETED", completed_items = ?, score = ?, completed_at = NOW(), updated_at = NOW()
            WHERE id = ? AND user_id = ?
        ');
        $updateStmt->execute([$questionCount, $score, $sessionId, $userId]);

        return $this->getSessionById($sessionId, $userId) ?? [];
    }

    public function getStreak(int $userId): array
    {
        $stmt = $this->pdo->prepare('
            SELECT current_streak, longest_streak, last_completed_date
            FROM game_streaks
            WHERE user_id = ?
            LIMIT 1
        ');
        $stmt->execute([$userId]);
        $row = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$row) {
            return [
                'current_streak' => 0,
                'longest_streak' => 0,
                'last_completed_date' => null,
            ];
        }

        return [
            'current_streak' => (int)$row['current_streak'],
            'longest_streak' => (int)$row['longest_streak'],
            'last_completed_date' => $row['last_completed_date'],
        ];
    }

    public function updateStreak(int $userId, string $gameType, ?string $clientDate = null): array
    {
        $today = $clientDate ?: date('Y-m-d');
        $current = $this->getStreak($userId);

        $currentStreak = $current['current_streak'];
        $longestStreak = $current['longest_streak'];
        $lastDate = $current['last_completed_date'];

        if ($lastDate === null) {
            $currentStreak = 1;
            $longestStreak = 1;
        } elseif ($lastDate === $today) {
            // Already completed today: keep current streak
        } else {
            $yesterday = date('Y-m-d', strtotime($today . ' -1 day'));
            if ($lastDate === $yesterday) {
                $currentStreak += 1;
                if ($currentStreak > $longestStreak) {
                    $longestStreak = $currentStreak;
                }
            } else {
                $currentStreak = 1;
            }
        }

        // Upsert into game_streaks
        $stmt = $this->pdo->prepare('
            INSERT INTO game_streaks (user_id, current_streak, longest_streak, last_completed_date, updated_at)
            VALUES (?, ?, ?, ?, NOW())
            ON DUPLICATE KEY UPDATE
                current_streak = VALUES(current_streak),
                longest_streak = VALUES(longest_streak),
                last_completed_date = VALUES(last_completed_date),
                updated_at = NOW()
        ');
        $stmt->execute([$userId, $currentStreak, $longestStreak, $today]);

        // Insert into game_streak_days (UNIQUE user_id + completion_date avoids duplicates)
        $dayStmt = $this->pdo->prepare('
            INSERT IGNORE INTO game_streak_days (user_id, completion_date, qualifying_game_type, created_at)
            VALUES (?, ?, ?, NOW())
        ');
        $dayStmt->execute([$userId, $today, $gameType]);

        return [
            'current_streak' => $currentStreak,
            'longest_streak' => $longestStreak,
            'last_completed_date' => $today,
        ];
    }

    public function getStreakDays(int $userId, int $limit = 60): array
    {
        $stmt = $this->pdo->prepare('
            SELECT id, completion_date, qualifying_game_type, created_at
            FROM game_streak_days
            WHERE user_id = ?
            ORDER BY completion_date DESC
            LIMIT ?
        ');
        $stmt->bindValue(1, $userId, PDO::PARAM_INT);
        $stmt->bindValue(2, $limit, PDO::PARAM_INT);
        $stmt->execute();
        return $stmt->fetchAll(PDO::FETCH_ASSOC);
    }

    public function getHistory(int $userId, int $limit = 20): array
    {
        $stmt = $this->pdo->prepare('
            SELECT s.*, p.puzzle_type, p.correct_answers, p.difficulty
            FROM game_sessions s
            LEFT JOIN puzzle_game_results p ON p.session_id = s.id
            WHERE s.user_id = ?
            ORDER BY s.id DESC
            LIMIT ?
        ');
        $stmt->bindValue(1, $userId, PDO::PARAM_INT);
        $stmt->bindValue(2, $limit, PDO::PARAM_INT);
        $stmt->execute();
        return $stmt->fetchAll(PDO::FETCH_ASSOC);
    }

    public function getRecentPuzzleHistory(int $userId, int $limit = 20): array
    {
        try {
            $stmt = $this->pdo->prepare('
                SELECT puzzle_id FROM user_puzzle_history
                WHERE user_id = ?
                ORDER BY id DESC
                LIMIT ?
            ');
            $stmt->bindValue(1, $userId, PDO::PARAM_INT);
            $stmt->bindValue(2, $limit, PDO::PARAM_INT);
            $stmt->execute();
            return $stmt->fetchAll(PDO::FETCH_COLUMN) ?: [];
        } catch (\Exception $e) {
            return [];
        }
    }

    public function getRecentPuzzleTypes(int $userId, int $limit = 3): array
    {
        try {
            $stmt = $this->pdo->prepare('
                SELECT DISTINCT puzzle_type FROM (
                    SELECT puzzle_type, id FROM user_puzzle_history
                    WHERE user_id = ?
                    ORDER BY id DESC
                    LIMIT ?
                ) t
            ');
            $stmt->bindValue(1, $userId, PDO::PARAM_INT);
            $stmt->bindValue(2, $limit, PDO::PARAM_INT);
            $stmt->execute();
            return $stmt->fetchAll(PDO::FETCH_COLUMN) ?: [];
        } catch (\Exception $e) {
            return [];
        }
    }

    public function recordPuzzleGenerated(int $userId, string $puzzleId, string $puzzleType, string $difficulty = 'medium', ?int $sessionId = null): int
    {
        try {
            $stmt = $this->pdo->prepare('
                INSERT INTO user_puzzle_history (user_id, session_id, puzzle_id, puzzle_type, difficulty, is_completed, created_at)
                VALUES (?, ?, ?, ?, ?, 0, NOW())
            ');
            $stmt->execute([$userId, $sessionId, $puzzleId, $puzzleType, $difficulty]);
            return (int)$this->pdo->lastInsertId();
        } catch (\Exception $e) {
            return 0;
        }
    }

    public function recordPuzzleCompleted(int $userId, string $puzzleId, ?int $sessionId = null): bool
    {
        try {
            $stmt = $this->pdo->prepare('
                UPDATE user_puzzle_history
                SET is_completed = 1, completed_at = NOW(), session_id = COALESCE(?, session_id)
                WHERE user_id = ? AND puzzle_id = ?
                ORDER BY id DESC
                LIMIT 1
            ');
            return $stmt->execute([$sessionId, $userId, $puzzleId]);
        } catch (\Exception $e) {
            return false;
        }
    }
}
